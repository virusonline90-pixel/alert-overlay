package gg.alertoverlay.app.alerts

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * Estado compartilhado de alertas: historico, fila e presenter.
 *
 * A fila e' consumida pelo [AlertPresenter] do servico de overlay. A UI apenas
 * observa (StateFlow) e pode limpar a fila a qualquer momento.
 */
object AlertCenter {

    private const val HISTORY_FILE = "alert_history.json"

    private val _history = MutableStateFlow<List<AlertEvent>>(emptyList())
    val history: StateFlow<List<AlertEvent>> = _history.asStateFlow()

    private val _queue = MutableStateFlow<List<AlertEvent>>(emptyList())
    val queue: StateFlow<List<AlertEvent>> = _queue.asStateFlow()

    private val _last = MutableStateFlow<AlertEvent?>(null)
    val last: StateFlow<AlertEvent?> = _last.asStateFlow()

    private val _dropped = MutableStateFlow(0)
    val dropped: StateFlow<Int> = _dropped.asStateFlow()

    private val pending = ArrayDeque<AlertEvent>()
    private var historyLimit = 100
    private var queueLimit = 15
    private var presenter: ((AlertEvent) -> Unit)? = null
    private var appContext: Context? = null

    private val io = Executors.newSingleThreadExecutor { r ->
        Thread(r, "alert-center-io").apply { isDaemon = true }
    }
    private val persistTicket = AtomicInteger(0)

    @Synchronized
    fun init(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
        val loaded = runCatching { readHistory(context) }.getOrDefault(emptyList())
        if (loaded.isNotEmpty()) {
            _history.value = loaded.take(historyLimit)
            _last.value = loaded.firstOrNull()
        }
    }

    @Synchronized
    fun setLimits(history: Int, queue: Int) {
        historyLimit = history.coerceIn(1, 500)
        queueLimit = queue.coerceIn(1, 100)
        if (_history.value.size > historyLimit) {
            _history.value = _history.value.take(historyLimit)
        }
    }

    /** Registrado pelo OverlayService enquanto ele estiver vivo. */
    @Synchronized
    fun setPresenter(presenter: ((AlertEvent) -> Unit)?) {
        this.presenter = presenter
    }

    /**
     * Registra um alerta. Retorna true se ele entrou na fila para exibicao.
     * O historico e' sempre registrado (ate o limite configurado).
     */
    @Synchronized
    fun submit(event: AlertEvent, present: Boolean = true): Boolean {
        if (!event.isValid()) return false
        _history.value = (listOf(event) + _history.value).take(historyLimit)
        _last.value = event

        var enqueued = false
        if (present) {
            if (pending.size >= queueLimit) {
                pending.removeFirst()
                _dropped.value += 1
            }
            pending.addLast(event)
            publishQueue()
            enqueued = true
            presenter?.invoke(event)
        }
        persistAsync()
        return enqueued
    }

    @Synchronized
    fun takeNext(): AlertEvent? {
        val next = pending.removeFirstOrNull() ?: return null
        publishQueue()
        return next
    }

    @Synchronized
    fun clearQueue() {
        pending.clear()
        publishQueue()
    }

    @Synchronized
    fun clearHistory() {
        _history.value = emptyList()
        _last.value = null
        persistAsync()
    }

    @Synchronized
    fun clearDropped() {
        _dropped.value = 0
    }

    @Synchronized
    fun pendingCount(): Int = pending.size

    private fun publishQueue() {
        _queue.value = pending.toList()
    }

    private fun persistAsync() {
        val ctx = appContext ?: return
        val snapshot = _history.value
        val ticket = persistTicket.incrementAndGet()
        io.execute {
            // Evita writes fora de ordem em rajadas de alertas.
            if (ticket != persistTicket.get()) return@execute
            runCatching { writeHistory(ctx, snapshot) }
        }
    }

    private fun readHistory(context: Context): List<AlertEvent> {
        val f = File(context.filesDir, HISTORY_FILE)
        if (!f.exists()) return emptyList()
        val arr = JSONArray(f.readText())
        val out = ArrayList<AlertEvent>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                AlertEvent(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    amount = o.optString("amount"),
                    message = o.optString("message"),
                    receivedAt = o.optLong("receivedAt"),
                    source = runCatching {
                        AlertEvent.Source.valueOf(o.optString("source", "WIDGET"))
                    }.getOrDefault(AlertEvent.Source.WIDGET),
                    raw = ""
                )
            )
        }
        return out
    }

    private fun writeHistory(context: Context, events: List<AlertEvent>) {
        val arr = JSONArray()
        events.forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.id)
                put("name", e.name)
                put("amount", e.amount)
                put("message", e.message)
                put("receivedAt", e.receivedAt)
                put("source", e.source.name)
            })
        }
        File(context.filesDir, HISTORY_FILE).writeText(arr.toString())
    }
}
