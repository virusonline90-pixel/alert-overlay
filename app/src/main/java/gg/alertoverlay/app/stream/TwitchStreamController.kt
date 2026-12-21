package gg.alertoverlay.app.stream

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class TwitchStreamStatus { IDLE, PREPARING, LIVE, ERROR }

data class TwitchStreamState(
    val status: TwitchStreamStatus = TwitchStreamStatus.IDLE,
    val message: String? = null,
    /** elapsedRealtime() de quando a live ficou LIVE; sobrevive a recriacao da tela. */
    val liveStartedAtElapsed: Long? = null,
    /** Ultimo bitrate informado pelo encoder (kbps). */
    val bitrateKbps: Int = 0
) {
    val active: Boolean get() = status == TwitchStreamStatus.PREPARING ||
        status == TwitchStreamStatus.LIVE
}

/** Estado em processo compartilhado entre o servico e a tela. */
object TwitchStreamController {
    private val _state = MutableStateFlow(TwitchStreamState())
    val state: StateFlow<TwitchStreamState> = _state.asStateFlow()

    fun update(status: TwitchStreamStatus, message: String? = null) {
        val cur = _state.value
        _state.value = TwitchStreamState(
            status = status,
            message = message,
            liveStartedAtElapsed = if (status == TwitchStreamStatus.LIVE) {
                cur.liveStartedAtElapsed ?: SystemClock.elapsedRealtime()
            } else {
                null
            },
            bitrateKbps = if (status == TwitchStreamStatus.LIVE) cur.bitrateKbps else 0
        )
    }

    fun updateBitrate(kbps: Int) {
        val cur = _state.value
        if (cur.status != TwitchStreamStatus.LIVE) return
        if (cur.bitrateKbps != kbps) _state.value = cur.copy(bitrateKbps = kbps)
    }

    fun reset() {
        _state.value = TwitchStreamState()
    }
}
