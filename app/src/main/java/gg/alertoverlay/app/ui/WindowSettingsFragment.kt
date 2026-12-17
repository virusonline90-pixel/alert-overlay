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
import gg.alertoverlay.app.util.displayName
import gg.alertoverlay.app.util.isLikelyStaticImage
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
        val sliderOpacity = view.findViewById<Slider>(R.id.sliderOpacity)
        val sliderRadius = view.findViewById<Slider>(R.id.sliderRadius)
        val sliderBorder = view.findViewById<Slider>(R.id.sliderBorder)
        val sliderMargin = view.findViewById<Slider>(R.id.sliderMargin)
        val lblWidth = view.findViewById<TextView>(R.id.lblWidth)
        val lblHeight = view.findViewById<TextView>(R.id.lblHeight)
        val lblOpacity = view.findViewById<TextView>(R.id.lblOpacity)
        val lblRadius = view.findViewById<TextView>(R.id.lblRadius)
        val lblBorder = view.findViewById<TextView>(R.id.lblBorder)
        val lblMargin = view.findViewById<TextView>(R.id.lblMargin)
        val switchLocked = view.findViewById<MaterialSwitch>(R.id.switchLocked)
        val switchControls = view.findViewById<MaterialSwitch>(R.id.switchControls)
        val switchKeepVisibleGame = view.findViewById<MaterialSwitch>(R.id.switchKeepVisibleGame)
        val editX = view.findViewById<TextInputEditText>(R.id.editX)
        val editY = view.findViewById<TextInputEditText>(R.id.editY)
        val txtGeometry = view.findViewById<TextView>(R.id.txtGeometry)

        sliderWidth.addOnChangeListener { _, v, fromUser ->
            if (fromUser) edit { it.copy(widthDp = v.roundToInt()) }
        }
        sliderHeight.addOnChangeListener { _, v, fromUser ->
            if (fromUser) edit { it.copy(heightDp = v.roundToInt()) }
        }
        sliderOpacity.addOnChangeListener { _, v, fromUser ->
            if (fromUser) edit { it.copy(opacity = (v / 100f * 20).roundToInt() / 20f) }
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
        switchKeepVisibleGame.setOnCheckedChangeListener { _, checked ->
            if (!syncing) edit { it.copy(keepVisibleInGame = checked) }
        }

        btnAddWindow.setOnClickListener {
            if (vm.settings.value.windows.size >= MAX_WINDOWS) {
                toast(getString(R.string.toast_window_limit_fmt, MAX_WINDOWS))
            } else {
                val w = vm.addWindow()
                if (w != null) toast(getString(R.string.toast_window_added_fmt, w.displayName(requireContext())))
                else toast(getString(R.string.toast_window_limit_fmt, MAX_WINDOWS))
            }
        }
        btnRemoveWindow.setOnClickListener {
            val s = vm.settings.value
            if (s.windows.size <= 1) {
                toast(getString(R.string.toast_keep_one_window))
                return@setOnClickListener
            }
            val id = vm.selectedWindowId.value
            val name = s.windows.firstOrNull { it.id == id }?.displayName(requireContext()) ?: getString(R.string.window_default_name)
            vm.removeWindow(id)
            toast(getString(R.string.toast_window_removed_fmt, name))
        }
        btnSaveUrl.setOnClickListener {
            val id = vm.selectedWindowId.value
            val raw = editUrl.text?.toString().orEmpty()
            val url = normalizeUrl(raw)
            if (url == null) {
                toast(getString(R.string.toast_invalid_url))
                return@setOnClickListener
            }
            vm.updateWindow(id) { w ->
                // Imagem/QR code e' conteudo estatico: ativa sozinho o "manter
                // visivel no Modo Jogo". Se a janela anterior nao era imagem e
                // o usuario tinha ligado a opcao manualmente, preserva.
                val auto = isLikelyStaticImage(url)
                val manual = w.config.keepVisibleInGame && !isLikelyStaticImage(w.url)
                w.copy(
                    url = url,
                    config = w.config.copy(keepVisibleInGame = auto || manual)
                )
            }
            editUrl.clearFocus()
            toast(getString(R.string.toast_url_applied))
        }

        view.findViewById<MaterialButton>(R.id.btnApplyCoords).setOnClickListener {
            val xs = editX.text?.toString()?.trim().orEmpty()
            val ys = editY.text?.toString()?.trim().orEmpty()
            if (xs.isEmpty() && ys.isEmpty()) {
                edit { it.copy(x = -1, y = -1) }
                toast(getString(R.string.toast_default_position_restored))
                return@setOnClickListener
            }
            val x = xs.toIntOrNull()
            val y = ys.toIntOrNull()
            if (x == null || y == null) {
                toast(getString(R.string.toast_enter_xy))
            } else {
                edit { it.copy(x = x, y = y) }
                toast(getString(R.string.toast_coords_applied))
            }
        }
        view.findViewById<MaterialButton>(R.id.btnResetPos).setOnClickListener {
            edit { it.copy(x = -1, y = -1) }
            editX.setText("")
            editY.setText("")
            toast(getString(R.string.toast_position_restored_default))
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
                                        text = w.displayName(requireContext())
                                        isCheckable = true
                                        isChecked = w.id == window.id
                                        setOnClickListener { vm.selectWindow(w.id) }
                                    }
                                    chipWindows.addView(chip)
                                }
                                syncing = false
                            }

                            syncing = true
                            txtWindowHint.text = getString(
                                R.string.window_selected_fmt,
                                window.displayName(requireContext()),
                                s.windows.indexOfFirst { it.id == window.id } + 1,
                                s.windows.size
                            )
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
                            setSlider(sliderOpacity, c.opacity * 100f)
                            setSlider(sliderRadius, c.cornerRadiusDp.toFloat())
                            setSlider(sliderBorder, c.borderWidthDp.toFloat())
                            setSlider(sliderMargin, c.marginDp.toFloat())
                            switchLocked.isChecked = c.locked
                            switchControls.isChecked = c.showControls
                            switchKeepVisibleGame.isChecked = c.keepVisibleInGame
                            if (!editX.hasFocus()) editX.setText(if (c.x >= 0) c.x.toString() else "")
                            if (!editY.hasFocus()) editY.setText(if (c.y >= 0) c.y.toString() else "")
                            syncing = false

                            lblWidth.text = getString(R.string.window_width_fmt, c.widthDp)
                            lblHeight.text = getString(R.string.window_height_fmt, c.heightDp)
                            lblOpacity.text = getString(R.string.window_opacity_fmt, (c.opacity * 100).roundToInt())
                            lblRadius.text = getString(R.string.window_radius_fmt, c.cornerRadiusDp)
                            lblBorder.text = getString(R.string.window_border_fmt, c.borderWidthDp)
                            lblMargin.text = getString(R.string.window_margin_fmt, c.marginDp)
                        }
                }
                launch {
                    combine(vm.overlayState, vm.selectedWindowId) { st, id -> st to id }
                        .collect { (st, selectedId) ->
                            val ws = st.windowStates[selectedId]
                                ?: st.windowStates.values.firstOrNull()
                            val r = ws?.rect
                            txtGeometry.text = if (r == null) {
                                getString(R.string.window_current_hidden)
                            } else {
                                getString(
                                    R.string.window_geometry_fmt,
                                    r.left, r.top, r.width(), r.height(),
                                    ws.screenWidth, ws.screenHeight
                                )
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
