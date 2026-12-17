package gg.alertoverlay.app.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.FrameLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.ChipGroup
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.slider.Slider
import gg.alertoverlay.app.R
import gg.alertoverlay.app.alerts.AlertCardFactory
import gg.alertoverlay.app.alerts.AlertEvent
import gg.alertoverlay.app.alerts.AlertScaleLayout
import gg.alertoverlay.app.overlay.OverlayCommands
import gg.alertoverlay.app.storage.AlertAnim
import gg.alertoverlay.app.storage.AlertSettings
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

class AlertSettingsFragment : Fragment() {

    private val vm: MainViewModel by activityViewModels<MainViewModel>()
    private val adapter = AlertHistoryAdapter()
    private var syncing = false
    private var previewHost: FrameLayout? = null

    private val animEntries by lazy {
        listOf(
            AlertAnim.NONE to getString(R.string.alert_anim_none),
            AlertAnim.FADE to getString(R.string.alert_anim_fade),
            AlertAnim.SLIDE_UP to getString(R.string.alert_anim_slide_up),
            AlertAnim.SLIDE_SIDE to getString(R.string.alert_anim_slide_side),
            AlertAnim.SCALE to getString(R.string.alert_anim_scale)
        )
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_alerts, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        previewHost = view.findViewById(R.id.previewHost)
        val sliderFont = view.findViewById<Slider>(R.id.sliderFont)
        val sliderAlertScale = view.findViewById<Slider>(R.id.sliderAlertScale)
        val sliderMessageScale = view.findViewById<Slider>(R.id.sliderMessageScale)
        val sliderPadding = view.findViewById<Slider>(R.id.sliderPadding)
        val sliderSpacing = view.findViewById<Slider>(R.id.sliderSpacing)
        val sliderAlertRadius = view.findViewById<Slider>(R.id.sliderAlertRadius)
        val sliderDuration = view.findViewById<Slider>(R.id.sliderDuration)
        val sliderVolume = view.findViewById<Slider>(R.id.sliderVolume)
        val lblFont = view.findViewById<TextView>(R.id.lblFont)
        val lblAlertScale = view.findViewById<TextView>(R.id.lblAlertScale)
        val lblMessageScale = view.findViewById<TextView>(R.id.lblMessageScale)
        val lblPadding = view.findViewById<TextView>(R.id.lblPadding)
        val lblSpacing = view.findViewById<TextView>(R.id.lblSpacing)
        val lblAlertRadius = view.findViewById<TextView>(R.id.lblAlertRadius)
        val lblDuration = view.findViewById<TextView>(R.id.lblDuration)
        val lblVolume = view.findViewById<TextView>(R.id.lblVolume)

        val switchShowName = view.findViewById<MaterialSwitch>(R.id.switchShowName)
        val switchShowAmount = view.findViewById<MaterialSwitch>(R.id.switchShowAmount)
        val switchShowMessage = view.findViewById<MaterialSwitch>(R.id.switchShowMessage)
        val switchSound = view.findViewById<MaterialSwitch>(R.id.switchSound)
        val spinnerEnter = view.findViewById<Spinner>(R.id.spinnerEnter)
        val spinnerExit = view.findViewById<Spinner>(R.id.spinnerExit)

        val animLabels = animEntries.map { it.second }
        val animAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, animLabels)
        animAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerEnter.adapter = animAdapter
        spinnerExit.adapter = animAdapter

        spinnerEnter.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                if (!syncing) editAlerts { it.copy(enterAnim = animEntries[pos].first) }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
        spinnerExit.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                if (!syncing) editAlerts { it.copy(exitAnim = animEntries[pos].first) }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        sliderFont.addOnChangeListener { _, v, fromUser ->
            if (fromUser) editAlerts { it.copy(fontScale = (v / 100f * 20).roundToInt() / 20f) }
        }
        sliderAlertScale.addOnChangeListener { _, v, fromUser ->
            // Escala o cartao inteiro do alerta (10% a 200%); a janela nao muda.
            if (fromUser) editAlerts { it.copy(alertScale = (v / 100f * 20).roundToInt() / 20f) }
        }
        sliderMessageScale.addOnChangeListener { _, v, fromUser ->
            // Altera somente o texto da mensagem; janela, nome e valor nao mudam.
            if (fromUser) editAlerts { it.copy(messageScale = (v / 100f * 20).roundToInt() / 20f) }
        }
        sliderPadding.addOnChangeListener { _, v, fromUser ->
            if (fromUser) editAlerts { it.copy(paddingDp = v.roundToInt()) }
        }
        sliderSpacing.addOnChangeListener { _, v, fromUser ->
            if (fromUser) editAlerts { it.copy(spacingDp = v.roundToInt()) }
        }
        sliderAlertRadius.addOnChangeListener { _, v, fromUser ->
            if (fromUser) editAlerts { it.copy(cornerRadiusDp = v.roundToInt()) }
        }
        sliderDuration.addOnChangeListener { _, v, fromUser ->
            if (fromUser) editAlerts { it.copy(durationMs = v.roundToInt()) }
        }
        sliderVolume.addOnChangeListener { _, v, fromUser ->
            if (fromUser) editAlerts { it.copy(volume = (v / 100f * 20).roundToInt() / 20f) }
        }

        switchShowName.setOnCheckedChangeListener { _, c ->
            if (!syncing) editAlerts { it.copy(showName = c) }
        }
        switchShowAmount.setOnCheckedChangeListener { _, c ->
            if (!syncing) editAlerts { it.copy(showAmount = c) }
        }
        switchShowMessage.setOnCheckedChangeListener { _, c ->
            if (!syncing) editAlerts { it.copy(showMessage = c) }
        }
        switchSound.setOnCheckedChangeListener { _, c ->
            if (!syncing) editAlerts { it.copy(sound = c) }
        }

        // Cores (paletas pre-definidas)
        bindColorGroup(
            view.findViewById(R.id.colorTextGroup),
            mapOf(
                R.id.colorTextWhite to 0xFFF5F3FF.toInt(),
                R.id.colorTextYellow to 0xFFFDE68A.toInt(),
                R.id.colorTextCyan to 0xFF67E8F9.toInt(),
                R.id.colorTextPink to 0xFFF9A8D4.toInt()
            ),
            AlertSettings::textColor
        ) { color -> editAlerts { it.copy(textColor = color) } }

        bindColorGroup(
            view.findViewById(R.id.colorAccentGroup),
            mapOf(
                R.id.colorAccentBlue to 0xFF38BDF8.toInt(),
                R.id.colorAccentPurple to 0xFFA78BFA.toInt(),
                R.id.colorAccentGreen to 0xFF34D399.toInt(),
                R.id.colorAccentPink to 0xFFF472B6.toInt()
            ),
            AlertSettings::accentColor
        ) { color -> editAlerts { it.copy(accentColor = color) } }

        bindColorGroup(
            view.findViewById(R.id.colorBgGroup),
            mapOf(
                R.id.colorBgDark to 0xF21B1430.toInt(),
                R.id.colorBgBlack to 0xF2000000.toInt(),
                R.id.colorBgBlue to 0xF2102A43.toInt(),
                R.id.colorBgTransparent to 0x990B0912.toInt()
            ),
            AlertSettings::backgroundColor
        ) { color -> editAlerts { it.copy(backgroundColor = color) } }

        view.findViewById<MaterialButton>(R.id.btnPreview).setOnClickListener {
            renderPreview(currentAlerts())
            if (vm.overlayState.value.serviceRunning) {
                OverlayCommands.testAlert(requireContext(), vm.selectedWindowId.value)
            } else {
                toast(getString(R.string.toast_preview_local))
            }
        }

        view.findViewById<MaterialButton>(R.id.btnClearQueue).setOnClickListener {
            vm.clearQueue()
            toast(getString(R.string.toast_queue_cleared))
        }
        view.findViewById<MaterialButton>(R.id.btnClearHistory).setOnClickListener {
            vm.clearHistory()
            toast(getString(R.string.toast_history_cleared))
        }

        val recycler = view.findViewById<RecyclerView>(R.id.historyList)
        recycler.layoutManager = LinearLayoutManager(requireContext())
        recycler.adapter = adapter
        val emptyHistory = view.findViewById<TextView>(R.id.txtEmptyHistory)
        val txtQueue = view.findViewById<TextView>(R.id.txtQueue)

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    combine(vm.settings, vm.selectedWindowId) { s, id -> s to id }
                        .collect { (s, id) ->
                        val a = (s.windows.firstOrNull { it.id == id } ?: s.windows.firstOrNull())?.alerts
                            ?: AlertSettings()
                        syncing = true
                        setSlider(sliderFont, a.fontScale * 100f)
                        setSlider(sliderAlertScale, a.alertScale * 100f)
                        setSlider(sliderMessageScale, a.messageScale * 100f)
                        setSlider(sliderPadding, a.paddingDp.toFloat())
                        setSlider(sliderSpacing, a.spacingDp.toFloat())
                        setSlider(sliderAlertRadius, a.cornerRadiusDp.toFloat())
                        setSlider(sliderDuration, a.durationMs.toFloat())
                        setSlider(sliderVolume, a.volume * 100f)
                        switchShowName.isChecked = a.showName
                        switchShowAmount.isChecked = a.showAmount
                        switchShowMessage.isChecked = a.showMessage
                        switchSound.isChecked = a.sound
                        spinnerEnter.setSelection(animEntries.indexOfFirst { it.first == a.enterAnim }.coerceAtLeast(0), false)
                        spinnerExit.setSelection(animEntries.indexOfFirst { it.first == a.exitAnim }.coerceAtLeast(0), false)
                        syncColorGroup(view.findViewById(R.id.colorTextGroup), a.textColor)
                        syncColorGroup(view.findViewById(R.id.colorAccentGroup), a.accentColor)
                        syncColorGroup(view.findViewById(R.id.colorBgGroup), a.backgroundColor)
                        syncing = false

                        lblFont.text = getString(R.string.alert_font_scale_fmt, (a.fontScale * 100).roundToInt())
                        lblAlertScale.text = getString(R.string.alert_alert_scale_fmt, (a.alertScale * 100).roundToInt())
                        lblMessageScale.text = getString(R.string.alert_message_scale_fmt, (a.messageScale * 100).roundToInt())
                        lblPadding.text = getString(R.string.alert_padding_fmt, a.paddingDp)
                        lblSpacing.text = getString(R.string.alert_spacing_fmt, a.spacingDp)
                        lblAlertRadius.text = getString(R.string.alert_card_radius_fmt, a.cornerRadiusDp)
                        lblDuration.text = getString(R.string.alert_duration_fmt, "%.1f".format(a.durationMs / 1000f))
                        lblVolume.text = getString(R.string.alert_volume_fmt, (a.volume * 100).roundToInt())
                        renderPreview(a)
                    }
                }
                launch {
                    vm.alertHistory.collect { hist ->
                        adapter.submit(hist)
                        emptyHistory.visibility = if (hist.isEmpty()) View.VISIBLE else View.GONE
                        txtQueue.text = getString(R.string.alert_queue_fmt, vm.alertQueue.value.size, hist.size)
                    }
                }
                launch {
                    vm.alertQueue.collect { q ->
                        txtQueue.text = getString(R.string.alert_queue_fmt, q.size, vm.alertHistory.value.size)
                    }
                }
            }
        }
    }

    private var colorGroups: MutableList<Pair<ChipGroup, Map<Int, Int>>> = mutableListOf()

    private fun bindColorGroup(
        group: ChipGroup,
        options: Map<Int, Int>,
        getter: (AlertSettings) -> Int,
        onPick: (Int) -> Unit
    ) {
        colorGroups.add(group to options)
        group.setOnCheckedStateChangeListener { g, ids ->
            if (syncing) return@setOnCheckedStateChangeListener
            val id = ids.firstOrNull() ?: return@setOnCheckedStateChangeListener
            options[id]?.let(onPick)
        }
    }

    private fun syncColorGroup(group: ChipGroup, color: Int) {
        val entry = colorGroups.firstOrNull { it.first == group } ?: return
        val id = entry.second.entries.firstOrNull { it.value == color }?.key
        if (id != null) {
            group.clearCheck()
            group.check(id)
        }
    }

    private fun currentAlerts(): AlertSettings {
        val s = vm.settings.value
        val id = vm.selectedWindowId.value
        return (s.windows.firstOrNull { it.id == id } ?: s.windows.firstOrNull())?.alerts
            ?: AlertSettings()
    }

    private fun editAlerts(block: (AlertSettings) -> AlertSettings) {
        vm.updateWindowAlerts(vm.selectedWindowId.value, block)
    }

    private fun renderPreview(a: AlertSettings) {
        val host = previewHost ?: return
        host.removeAllViews()
        val sample = AlertEvent(
            name = getString(R.string.sample_player_name),
            amount = "R$ 10,00",
            message = getString(R.string.sample_message),
            source = AlertEvent.Source.TEST
        )
        val card = AlertCardFactory.create(requireContext(), sample, a)
        val wrap = AlertScaleLayout(requireContext()).apply {
            widthFraction = a.alertScale.coerceIn(0.1f, 1f)
        }
        wrap.addView(
            card,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )
        host.addView(
            wrap,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )
    }

    private fun setSlider(slider: Slider, value: Float) {
        val from = slider.valueFrom
        val to = slider.valueTo
        val step = slider.stepSize
        val target = if (step > 0f) {
            val maxIndex = ((to - from) / step + 0.0001f).toInt().coerceAtLeast(0)
            val index = ((value - from) / step).roundToInt().coerceIn(0, maxIndex)
            from + index * step
        } else {
            value.coerceIn(from, to)
        }
        if (abs(slider.value - target) > 0.0005f) slider.value = target
    }

    private fun toast(msg: String) {
        if (isAdded) Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
    }
}
