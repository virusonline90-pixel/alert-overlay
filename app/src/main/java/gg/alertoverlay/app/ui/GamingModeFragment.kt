package gg.alertoverlay.app.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.slider.Slider
import gg.alertoverlay.app.R
import gg.alertoverlay.app.storage.GamingCorner
import gg.alertoverlay.app.storage.GamingSettings
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Modo Jogo global e generico: nao depende de nenhum jogo especifico.
 * O usuario escolhe canto preferido, areas de controles a evitar, modo
 * passivo, reducao de animacoes e duracao dos alertas durante o jogo.
 */
class GamingModeFragment : Fragment() {

    private val vm: MainViewModel by activityViewModels<MainViewModel>()
    private var syncing = false
    private val areaSwitches = LinkedHashMap<String, MaterialSwitch>()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_gaming, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val switchSafe = view.findViewById<MaterialSwitch>(R.id.switchSafePlacement)
        val switchOnly = view.findViewById<MaterialSwitch>(R.id.switchOnlyOnAlert)
        val switchPassive = view.findViewById<MaterialSwitch>(R.id.switchGamingPassive)
        val switchMotion = view.findViewById<MaterialSwitch>(R.id.switchReduceMotion)
        val switchHideControls = view.findViewById<MaterialSwitch>(R.id.switchHideControls)
        val switchMinDuration = view.findViewById<MaterialSwitch>(R.id.switchMinDuration)
        val cornerGroup = view.findViewById<MaterialButtonToggleGroup>(R.id.cornerGroup)
        val sliderDuration = view.findViewById<Slider>(R.id.sliderGamingDuration)
        val lblDuration = view.findViewById<TextView>(R.id.lblGamingDuration)
        val container = view.findViewById<LinearLayout>(R.id.forbiddenContainer)

        switchSafe.setOnCheckedChangeListener { _, c ->
            if (!syncing) vm.updateGamingMode { it.copy(safePlacement = c) }
        }
        switchOnly.setOnCheckedChangeListener { _, c ->
            if (!syncing) vm.updateGamingMode { it.copy(showOnlyOnAlert = c) }
        }
        switchPassive.setOnCheckedChangeListener { _, c ->
            if (!syncing) vm.updateGamingMode { it.copy(passive = c) }
        }
        switchMotion.setOnCheckedChangeListener { _, c ->
            if (!syncing) vm.updateGamingMode { it.copy(reduceMotion = c) }
        }
        switchHideControls.setOnCheckedChangeListener { _, c ->
            if (!syncing) vm.updateGamingMode { it.copy(hideControls = c) }
        }
        switchMinDuration.setOnCheckedChangeListener { _, c ->
            if (!syncing) vm.updateGamingMode { it.copy(minDurationEnabled = c) }
        }

        cornerGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked || syncing) return@addOnButtonCheckedListener
            val corner = when (checkedId) {
                R.id.btnCornerTopStart -> GamingCorner.TOP_START
                R.id.btnCornerTopEnd -> GamingCorner.TOP_END
                R.id.btnCornerBottomStart -> GamingCorner.BOTTOM_START
                R.id.btnCornerBottomEnd -> GamingCorner.BOTTOM_END
                else -> return@addOnButtonCheckedListener
            }
            vm.updateGamingMode { it.copy(corner = corner) }
        }

        sliderDuration.addOnChangeListener { _, v, fromUser ->
            if (fromUser) vm.updateGamingMode { it.copy(alertDurationMs = v.roundToInt()) }
        }

        // Regioes genericas de layout de jogo + eventuais areas extras salvas.
        val defaults = GamingSettings.defaultForbidden()
        val catalog = (defaults + vm.settings.value.gamingSettings.forbidden)
            .distinctBy { it.id }
        catalog.forEach { area ->
            val ctx = requireContext()
            val areaLabel = when (area.id) {
                "minimap" -> ctx.getString(R.string.gaming_area_minimap)
                "skills" -> ctx.getString(R.string.gaming_area_skills)
                "joystick" -> ctx.getString(R.string.gaming_area_joystick)
                "top_hud" -> ctx.getString(R.string.gaming_area_hud)
                else -> area.label
            }
            val sw = MaterialSwitch(ctx).apply {
                text = ctx.getString(
                    R.string.gaming_area_label_fmt,
                    areaLabel,
                    (area.left * 100).roundToInt(),
                    (area.right * 100).roundToInt(),
                    (area.top * 100).roundToInt(),
                    (area.bottom * 100).roundToInt()
                )
                setOnCheckedChangeListener { _, checked ->
                    if (syncing) return@setOnCheckedChangeListener
                    vm.updateGamingMode { g ->
                        val others = g.forbidden.filter { it.id != area.id }
                        g.copy(forbidden = if (checked) others + area else others)
                    }
                }
            }
            areaSwitches[area.id] = sw
            container.addView(sw)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    vm.settings.collect { s ->
                        val g = s.gamingSettings
                        syncing = true
                        switchSafe.isChecked = g.safePlacement
                        switchOnly.isChecked = g.showOnlyOnAlert
                        switchPassive.isChecked = g.passive
                        switchMotion.isChecked = g.reduceMotion
                        switchHideControls.isChecked = g.hideControls
                        switchMinDuration.isChecked = g.minDurationEnabled
                        cornerGroup.isEnabled = g.safePlacement
                        cornerGroup.alpha = if (g.safePlacement) 1f else 0.45f
                        sliderDuration.isEnabled = g.minDurationEnabled
                        sliderDuration.alpha = if (g.minDurationEnabled) 1f else 0.45f
                        lblDuration.alpha = if (g.minDurationEnabled) 1f else 0.45f
                        val cornerButton = when (g.corner) {
                            GamingCorner.TOP_START -> R.id.btnCornerTopStart
                            GamingCorner.TOP_END -> R.id.btnCornerTopEnd
                            GamingCorner.BOTTOM_START -> R.id.btnCornerBottomStart
                            GamingCorner.BOTTOM_END -> R.id.btnCornerBottomEnd
                        }
                        if (cornerGroup.checkedButtonId != cornerButton) {
                            cornerGroup.check(cornerButton)
                        }
                        setSlider(sliderDuration, g.alertDurationMs.toFloat())
                        val active = g.forbidden.map { it.id }.toSet()
                        for ((id, sw) in areaSwitches) {
                            sw.isChecked = id in active
                            sw.isEnabled = g.safePlacement
                            sw.alpha = if (g.safePlacement) 1f else 0.45f
                        }
                        syncing = false
                        lblDuration.text = getString(R.string.gaming_duration_fmt, "%.1f".format(g.alertDurationMs / 1000f))
                    }
                }
            }
        }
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
}
