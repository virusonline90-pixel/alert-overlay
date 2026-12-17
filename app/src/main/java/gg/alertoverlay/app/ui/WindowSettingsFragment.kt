package gg.alertoverlay.app.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.slider.Slider
import com.google.android.material.textfield.TextInputEditText
import gg.alertoverlay.app.R
import gg.alertoverlay.app.storage.AppSettings
import gg.alertoverlay.app.storage.MAX_WINDOWS
import gg.alertoverlay.app.storage.OverlayConfig
import gg.alertoverlay.app.storage.normalizeUrl
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Configuracoes de janela. Permite adicionar/remover ate MAX_WINDOWS janelas,
 * escolher a janela ativa e editar a URL e o estilo dela (cada janela tem
 * configuracao propria).
 */
class WindowSettingsFragment : Fragment() {

    private val vm: MainViewModel by activityViewModels<MainViewModel>()
    private var syncing = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_window, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val chipWindows = view.findViewById<ChipGroup>(R.id.chipGroupWindows)
        val txtWindowHint = view.findViewById<TextView>(R.id.txtWindowHint)
        val editUrl = view.findViewById<TextInputEditText>(R.id.editUrl)
        val btnSaveUrl = view.findViewById<MaterialButton>(R.id.btnSaveUrl)
        val btnAddWindow = view.findViewById<MaterialButton>(R.id.btnAddWindow)
        val btnRemoveWindow = view.findViewById<MaterialButton>(R.id.btnRemoveWindow)

        val sliderWidth = view.findViewById<Slider>(R.id.sliderWidth)
        val sliderHeight = view.findViewById<Slider>(R.id.sliderHeight)
        val sliderScale = view.findViewById<Slider>(R.id.sliderScale)
        val sliderOpacity = view.findViewById<Slider>(R.id.sliderOpacity)
        val sliderRadius = view.findViewById<Slider>(R.id.sliderRadius)
        val sliderBorder = view.findViewById<Slider>(R.id.sliderBorder)
        val sliderMargin = view.findViewById<Slider>(R.id.sliderMargin)
        val lblWidth = view.findViewById<TextView>(R.id.lblWidth)
        val lblHeight = view.findViewById<TextView>(R.id.lblHeight)
        val lblScale = view.findViewById<TextView>(R.id.lblScale)
        val lblOpacity = view.findViewById<TextView>(R.id.lblOpacity)
        val lblRadius = view.findViewById<TextView>(R.id.lblRadius)
        val lblBorder = view.findViewById<TextView>(R.id.lblBorder)
        val lblMargin = view.findViewById<TextView>(R.id.lblMargin)
        val switchLocked = view.findViewById<MaterialSwitch>(R.id.switchLocked)
        val switchControls = view.findViewById<MaterialSwitch>(R.id.switchControls)
        val switchCompact = view.findViewById<MaterialSwitch>(R.id.switchCompact)
        val switchPassive = view.findViewById<MaterialSwitch>(R.id.switchPassive)
        val editX = view.findViewById<TextInputEditText>(R.id.editX)
        val editY = view.findViewById<TextInputEditText>(R.id.editY)
        val txtGeometry = view.findViewById<TextView>(R.id.txtGeometry)

        sliderWidth.addOnChangeListener { _, v, fromUser ->
            if (fromUser) edit { it.copy(widthDp = v.roundToInt()) }
        }
        sliderHeight.addOnChangeListener { _, v, fromUser ->
            if (fromUser) edit { it.copy(heightDp = v.roundToInt()) }
        }
        sliderScale.addOnChangeListener { _, v, fromUser ->
            if (fromUser) edit { it.copy(scale = (v * 20).roundToInt() / 20f) }
        }
        sliderOpacity.addOnChangeListener { _, v, fromUser ->
            if (fromUser) edit { it.copy(opacity = (v * 20).roundToInt() / 20f) }
        }
        sliderRadius.addOnChangeListener { _, v, fromUser ->
            if (fromUser) edit { it.copy(cornerRadiusDp = v.roundToInt()) }
        }
        sliderBorder.addOnChangeListener { _, v, fromUser ->
            if (fromUser) edit { it.copy(borderWidthDp = v.roundToInt()) }
        }
        sliderMargin.addOnChangeListener { _, v, fromUser ->
            if (fromUser) edit { it.copy(marginDp = v.roundToInt()) }
        }

        switchLocked.setOnCheckedChangeListener { _, checked ->
            if (!syncing) edit { it.copy(locked = checked) }
        }
        switchControls.setOnCheckedChangeListener { _, checked ->
            if (!syncing) edit { it.copy(showControls = checked) }
        }
        switchCompact.setOnCheckedChangeListener { _, checked ->
            if (!syncing) edit { it.copy(compact = checked) }
        }
        switchPassive.setOnCheckedChangeListener { _, checked ->
            if (!syncing) edit { it.copy(passive = checked) }
        }

        btnAddWindow.setOnClickListener {
            if (vm.settings.value.windows.size >= MAX_WINDOWS) {
                toast("Limite de $MAX_WINDOWS janelas simultâneas atingido.")
            } else {
                val w = vm.addWindow()
                if (w != null) toast("${w.name} adicionada. Configure a URL dela abaixo.")
                else toast("Limite de $MAX_WINDOWS janelas simultâneas atingido.")
            }
        }
        btnRemoveWindow.setOnClickListener {
            val s = vm.settings.value
            if (s.windows.size <= 1) {
                toast("É necessário manter pelo menos uma janela.")
                return@setOnClickListener
            }
            val id = vm.selectedWindowId.value
            val name = s.windows.firstOrNull { it.id == id }?.name ?: "Janela"
            vm.removeWindow(id)
            toast("$name removida.")
        }
        btnSaveUrl.setOnClickListener {
            val id = vm.selectedWindowId.value
            val raw = editUrl.text?.toString().orEmpty()
            val url = normalizeUrl(raw)
            if (url == null) {
                toast("URL inválida. Use um endereço http:// ou https:// completo.")
                return@setOnClickListener
            }
            vm.updateWindow(id) { it.copy(url = url) }
            editUrl.clearFocus()
            toast("URL aplicada. A janela será recarregada.")
        }

        fun presetChip(id: Int, w: Int, h: Int) {
            view.findViewById<Chip>(id).setOnClickListener {
                edit { it.copy(widthDp = w, heightDp = h) }
                toast("Preset aplicado: ${w}×${h} dp")
            }
        }
        presetChip(R.id.chipSmall, 600, 172)
        presetChip(R.id.chipMedium, 480, 190)
        presetChip(R.id.chipLarge, 720, 260)
        presetChip(R.id.chipWide, 800, 200)

        view.findViewById<MaterialButton>(R.id.btnApplyCoords).setOnClickListener {
            val xs = editX.text?.toString()?.trim().orEmpty()
            val ys = editY.text?.toString()?.trim().orEmpty()
            if (xs.isEmpty() && ys.isEmpty()) {
                edit { it.copy(x = -1, y = -1) }
                toast("Posição padrão restaurada.")
                return@setOnClickListener
            }
            val x = xs.toIntOrNull()
            val y = ys.toIntOrNull()
            if (x == null || y == null) {
                toast("Informe X e Y numéricos (ou deixe ambos em branco).")
            } else {
                edit { it.copy(x = x, y = y) }
                toast("Coordenadas aplicadas.")
            }
        }
        view.findViewById<MaterialButton>(R.id.btnResetPos).setOnClickListener {
            edit { it.copy(x = -1, y = -1) }
            editX.setText("")
            editY.setText("")
            toast("Posição restaurada para o padrão.")
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    var lastChipSignature = ""
                    var lastUrlWindowId = ""
                    combine(vm.settings, vm.selectedWindowId) { s, id -> s to id }
                        .collect { (s, selectedId) ->
                            val window = s.windows.firstOrNull { it.id == selectedId }
                                ?: s.windows.firstOrNull()
                            if (window == null) return@collect
                            val c = window.config

                            // Chips das janelas
                            val sig = s.windows.joinToString("|") { it.id + ":" + it.name } + "#" + window.id
                            if (sig != lastChipSignature) {
                                lastChipSignature = sig
                                syncing = true
                                chipWindows.removeAllViews()
                                s.windows.forEach { w ->
                                    val chip = Chip(requireContext()).apply {
                                        text = w.name
                                        isCheckable = true
                                        isChecked = w.id == window.id
                                        setOnClickListener { vm.selectWindow(w.id) }
                                    }
                                    chipWindows.addView(chip)
                                }
                                syncing = false
                            }

                            syncing = true
                            txtWindowHint.text =
                                "Janela selecionada: ${window.name} (${s.windows.indexOfFirst { it.id == window.id } + 1} de ${s.windows.size})"
                            btnRemoveWindow.isEnabled = s.windows.size > 1
                            btnAddWindow.isEnabled = s.windows.size < MAX_WINDOWS
                            if (lastUrlWindowId != window.id) {
                                lastUrlWindowId = window.id
                                editUrl.clearFocus()
                                editUrl.setText(window.url)
                            } else if (!editUrl.hasFocus() && editUrl.text?.toString() != window.url) {
                                editUrl.setText(window.url)
                            }
                            setSlider(sliderWidth, c.widthDp.toFloat())
                            setSlider(sliderHeight, c.heightDp.toFloat())
                            setSlider(sliderScale, c.scale)
                            setSlider(sliderOpacity, c.opacity)
                            setSlider(sliderRadius, c.cornerRadiusDp.toFloat())
                            setSlider(sliderBorder, c.borderWidthDp.toFloat())
                            setSlider(sliderMargin, c.marginDp.toFloat())
                            switchLocked.isChecked = c.locked
                            switchControls.isChecked = c.showControls
                            switchCompact.isChecked = c.compact
                            switchPassive.isChecked = c.passive
                            if (!editX.hasFocus()) editX.setText(if (c.x >= 0) c.x.toString() else "")
                            if (!editY.hasFocus()) editY.setText(if (c.y >= 0) c.y.toString() else "")
                            syncing = false

                            lblWidth.text = "Largura: ${c.widthDp} dp (efetiva ${c.effectiveWidthDp()} dp)"
                            lblHeight.text = "Altura: ${c.heightDp} dp (efetiva ${c.effectiveHeightDp()} dp)"
                            lblScale.text = "Escala: ${(c.scale * 100).roundToInt()}%"
                            lblOpacity.text = "Opacidade: ${(c.opacity * 100).roundToInt()}%"
                            lblRadius.text = "Cantos arredondados: ${c.cornerRadiusDp} dp"
                            lblBorder.text = "Borda: ${c.borderWidthDp} dp"
                            lblMargin.text = "Margem da tela: ${c.marginDp} dp"
                        }
                }
                launch {
                    combine(vm.overlayState, vm.selectedWindowId) { st, id -> st to id }
                        .collect { (st, selectedId) ->
                            val ws = st.windowStates[selectedId]
                                ?: st.windowStates.values.firstOrNull()
                            val r = ws?.rect
                            txtGeometry.text = if (r == null) {
                                "Posição atual: janela oculta ou minimizada"
                            } else {
                                "Janela: x=${r.left}, y=${r.top}, ${r.width()}×${r.height()} px · tela ${ws.screenWidth}×${ws.screenHeight} px"
                            }
                        }
                }
            }
        }
    }

    private fun edit(block: (OverlayConfig) -> OverlayConfig) {
        vm.updateWindowConfig(vm.selectedWindowId.value, block)
    }

    private fun setSlider(slider: Slider, value: Float) {
        val from = slider.valueFrom
        val step = slider.stepSize
        val snapped = if (step > 0f) from + ((value - from) / step).roundToInt() * step else value
        val clamped = snapped.coerceIn(slider.valueFrom, slider.valueTo)
        if (abs(slider.value - clamped) > 0.0005f) slider.value = clamped
    }

    private fun toast(msg: String) {
        if (isAdded) Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
    }
}
