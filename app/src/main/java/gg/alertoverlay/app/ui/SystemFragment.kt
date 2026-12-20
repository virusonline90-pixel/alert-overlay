package gg.alertoverlay.app.ui

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.textfield.TextInputEditText
import gg.alertoverlay.app.R
import gg.alertoverlay.app.capture.CaptureDiagnosticService
import gg.alertoverlay.app.capture.CaptureReport
import gg.alertoverlay.app.storage.SettingsJson
import gg.alertoverlay.app.stream.TwitchAudio
import gg.alertoverlay.app.stream.TwitchAuth
import gg.alertoverlay.app.stream.TwitchAuthErrorKind
import gg.alertoverlay.app.stream.TwitchAuthException
import gg.alertoverlay.app.stream.TwitchAuthStore
import gg.alertoverlay.app.stream.TwitchQuality
import gg.alertoverlay.app.stream.TwitchStreamController
import gg.alertoverlay.app.stream.TwitchStreamService
import gg.alertoverlay.app.stream.TwitchStreamSettings
import gg.alertoverlay.app.stream.TwitchStreamStatus
import gg.alertoverlay.app.stream.TwitchStreamStore
import gg.alertoverlay.app.util.Permissions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class SystemFragment : Fragment() {

    private val vm: MainViewModel by activityViewModels<MainViewModel>()
    private var syncing = false

    private var pendingStreamStart = false
    private var pendingStreamSettings: TwitchStreamSettings? = null
    private var twitchLinkJob: Job? = null
    private var pendingActivateUri: String? = null

    private val streamMicLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (pendingStreamStart) {
            pendingStreamStart = false
            if (granted) launchStreamProjection()
            else toast(getString(R.string.twitch_permission_mic))
        }
    }

    private val streamProjectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        val settings = pendingStreamSettings
        pendingStreamSettings = null
        if (result.resultCode == Activity.RESULT_OK && data != null && settings != null) {
            TwitchStreamService.start(requireContext(), result.resultCode, data, settings)
        } else {
            toast(getString(R.string.twitch_consent_denied))
        }
    }

    private val overlaySettingsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { refreshPermissions() }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refreshPermissions() }

    private val batterySettingsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { refreshPermissions() }

    private val exportSettingsLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) exportSettings(uri) }

    private val importSettingsLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) importSettings(uri) }

    private val captureConsentLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            CaptureDiagnosticService.start(requireContext(), result.resultCode, data)
        } else {
            toast(getString(R.string.toast_capture_consent_denied))
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_system, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        view.findViewById<MaterialButton>(R.id.btnOverlayPerm).setOnClickListener {
            runCatching { overlaySettingsLauncher.launch(Permissions.overlaySettingsIntent(requireContext())) }
                .onFailure { toast(getString(R.string.toast_cannot_open_overlay_settings)) }
        }
        view.findViewById<MaterialButton>(R.id.btnNotifPerm).setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                runCatching {
                    startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, requireContext().packageName))
                }
            }
        }
        view.findViewById<MaterialButton>(R.id.btnBattery).setOnClickListener {
            runCatching { batterySettingsLauncher.launch(Permissions.batterySettingsIntent()) }
                .onFailure {
                    runCatching { batterySettingsLauncher.launch(Permissions.appDetailsIntent(requireContext())) }
                        .onFailure { toast(getString(R.string.toast_cannot_open_battery_settings)) }
                }
        }

        val switchAutoStart = view.findViewById<MaterialSwitch>(R.id.switchAutoStart)
        switchAutoStart.setOnCheckedChangeListener { _, c ->
            if (!syncing) vm.updateSystem { it.copy(autoStart = c) }
        }

        view.findViewById<MaterialButton>(R.id.btnLanguage).setOnClickListener {
            val labels = arrayOf(
                getString(R.string.language_system),
                getString(R.string.language_pt),
                getString(R.string.language_en),
                getString(R.string.language_es)
            )
            val current = AppCompatDelegate.getApplicationLocales().toLanguageTags().lowercase()
            val checked = when {
                current.startsWith("pt") -> 1
                current.startsWith("en") -> 2
                current.startsWith("es") -> 3
                else -> 0
            }
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.language_dialog_title)
                .setSingleChoiceItems(labels, checked) { d, which ->
                    val locales = when (which) {
                        1 -> LocaleListCompat.forLanguageTags("pt-BR")
                        2 -> LocaleListCompat.forLanguageTags("en")
                        3 -> LocaleListCompat.forLanguageTags("es")
                        else -> LocaleListCompat.getEmptyLocaleList()
                    }
                    d.dismiss()
                    AppCompatDelegate.setApplicationLocales(locales)
                }
                .show()
        }
        updateLanguageButton()

        view.findViewById<MaterialButton>(R.id.btnExportSettings).setOnClickListener {
            exportSettingsLauncher.launch("alert-overlay-settings.json")
        }
        view.findViewById<MaterialButton>(R.id.btnImportSettings).setOnClickListener {
            importSettingsLauncher.launch(arrayOf("application/json", "text/plain"))
        }

        val btnCapture = view.findViewById<MaterialButton>(R.id.btnCaptureTest)
        val txtResult = view.findViewById<TextView>(R.id.txtCaptureResult)
        val txtDetail = view.findViewById<TextView>(R.id.txtCaptureDetail)
        val btnCopy = view.findViewById<MaterialButton>(R.id.btnCopyReport)

        btnCapture.setOnClickListener {
            val st = vm.overlayState.value
            if (!st.serviceRunning || !st.windowVisible) {
                toast(getString(R.string.toast_enable_overlay_visible_capture))
                return@setOnClickListener
            }
            val mpm = requireContext()
                .getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            runCatching { captureConsentLauncher.launch(mpm.createScreenCaptureIntent()) }
                .onFailure { toast(getString(R.string.toast_cannot_request_capture)) }
        }

        btnCopy.setOnClickListener {
            val report = vm.overlayState.value.lastCapture
            if (report == null) {
                toast(getString(R.string.toast_no_report_copy))
            } else {
                val cm = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Alert Overlay capture report", report.toText(requireContext())))
                toast(getString(R.string.toast_report_copied))
            }
        }

        val txtTwitch = view.findViewById<TextView>(R.id.txtTwitchStatus)
        val twitchInstalled = vm.isTwitchInstalled()
        txtTwitch.text = buildString {
            append(getString(if (twitchInstalled) R.string.system_report_twitch_installed else R.string.system_report_twitch_missing))
            append("\n")
            append(getString(R.string.system_report_compat_note))
        }

        val editTwitchKey = view.findViewById<TextInputEditText>(R.id.editTwitchKey)
        val spinnerQuality = view.findViewById<Spinner>(R.id.spinnerTwitchQuality)
        val spinnerAudio = view.findViewById<Spinner>(R.id.spinnerTwitchAudio)
        val switchRemember = view.findViewById<MaterialSwitch>(R.id.switchTwitchRemember)
        val btnTwitchStart = view.findViewById<MaterialButton>(R.id.btnTwitchStart)
        val txtStreamStatus = view.findViewById<TextView>(R.id.txtTwitchStreamStatus)
        val editClientId = view.findViewById<TextInputEditText>(R.id.editTwitchClientId)
        val btnTwitchLink = view.findViewById<MaterialButton>(R.id.btnTwitchLink)
        val btnTwitchActivate = view.findViewById<MaterialButton>(R.id.btnTwitchActivate)
        val txtTwitchAccount = view.findViewById<TextView>(R.id.txtTwitchAccount)

        val stored = TwitchStreamStore.load(requireContext())
        editTwitchKey.setText(stored.streamKey)
        switchRemember.isChecked = stored.rememberKey

        val qualityLabels = arrayOf(
            getString(R.string.twitch_quality_480),
            getString(R.string.twitch_quality_720),
            getString(R.string.twitch_quality_1080)
        )
        val audioLabels = arrayOf(
            getString(R.string.twitch_audio_mix),
            getString(R.string.twitch_audio_mic),
            getString(R.string.twitch_audio_internal),
            getString(R.string.twitch_audio_none)
        )
        spinnerQuality.adapter = ArrayAdapter(
            requireContext(), android.R.layout.simple_spinner_item, qualityLabels
        ).also { it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        spinnerAudio.adapter = ArrayAdapter(
            requireContext(), android.R.layout.simple_spinner_item, audioLabels
        ).also { it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        spinnerQuality.setSelection(stored.quality.ordinal.coerceIn(0, 2))
        spinnerAudio.setSelection(stored.audio.ordinal.coerceIn(0, 3))

        fun currentStreamSettings(): TwitchStreamSettings = TwitchStreamSettings(
            streamKey = editTwitchKey.text?.toString().orEmpty().trim(),
            quality = TwitchQuality.entries[spinnerQuality.selectedItemPosition.coerceIn(0, 2)],
            audio = TwitchAudio.entries[spinnerAudio.selectedItemPosition.coerceIn(0, 3)],
            rememberKey = switchRemember.isChecked
        )

        fun applyStreamKeyFromAccount(key: String) {
            editTwitchKey.setText(key)
            if (switchRemember.isChecked) {
                runCatching { TwitchStreamStore.save(requireContext(), currentStreamSettings()) }
            }
        }

        fun openTwitchActivate(url: String) {
            runCatching {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }.onFailure { toast(getString(R.string.twitch_activate_open_error)) }
        }

        fun authErrorMessage(t: Throwable): String = when (t) {
            is TwitchAuthException -> when (t.kind) {
                TwitchAuthErrorKind.DENIED -> getString(R.string.twitch_link_denied)
                TwitchAuthErrorKind.EXPIRED -> getString(R.string.twitch_link_expired)
                TwitchAuthErrorKind.NETWORK -> getString(R.string.twitch_network_error)
                TwitchAuthErrorKind.INVALID_CLIENT -> getString(R.string.twitch_client_id_invalid)
                TwitchAuthErrorKind.SESSION -> getString(R.string.twitch_session_expired)
                else -> getString(R.string.twitch_link_error, t.message.orEmpty())
            }
            else -> getString(R.string.twitch_link_error, t.message.orEmpty())
        }

        fun refreshAccountUi() {
            val session = TwitchAuthStore.load(requireContext())
            if (session.isLinked) {
                txtTwitchAccount.text = getString(
                    R.string.twitch_linked_as,
                    session.displayName.ifBlank { session.login }
                )
                btnTwitchLink.text = getString(R.string.twitch_unlink)
            } else {
                txtTwitchAccount.text = getString(R.string.twitch_not_linked)
                btnTwitchLink.text = getString(R.string.twitch_link)
                btnTwitchActivate.visibility = View.GONE
            }
        }

        fun proceedStreamStart(settings: TwitchStreamSettings) {
            runCatching { TwitchStreamStore.save(requireContext(), settings) }
            pendingStreamSettings = settings
            if (settings.audio != TwitchAudio.NONE &&
                ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.RECORD_AUDIO) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                pendingStreamStart = true
                streamMicLauncher.launch(Manifest.permission.RECORD_AUDIO)
            } else {
                launchStreamProjection()
            }
        }

        val authSession = TwitchAuthStore.load(requireContext())
        editClientId.setText(authSession.clientId)
        refreshAccountUi()
        if (authSession.isLinked && stored.streamKey.isBlank()) {
            viewLifecycleOwner.lifecycleScope.launch {
                val result = runCatching { TwitchAuth.fetchStreamKey(requireContext()) }
                if (!isAdded) return@launch
                result.onSuccess { key -> applyStreamKeyFromAccount(key) }
                    .onFailure { e ->
                        if (e is TwitchAuthException && e.kind == TwitchAuthErrorKind.SESSION) {
                            refreshAccountUi()
                        }
                    }
            }
        }

        btnTwitchActivate.setOnClickListener {
            pendingActivateUri?.let { openTwitchActivate(it) }
        }

        btnTwitchLink.setOnClickListener {
            val current = TwitchAuthStore.load(requireContext())
            if (current.isLinked) {
                twitchLinkJob?.cancel()
                twitchLinkJob = null
                pendingActivateUri = null
                btnTwitchActivate.visibility = View.GONE
                viewLifecycleOwner.lifecycleScope.launch {
                    runCatching { TwitchAuth.unlink(requireContext()) }
                    if (!isAdded) return@launch
                    editTwitchKey.setText("")
                    runCatching {
                        TwitchStreamStore.save(
                            requireContext(),
                            currentStreamSettings().copy(streamKey = "")
                        )
                    }
                    refreshAccountUi()
                    toast(getString(R.string.twitch_unlinked))
                }
                return@setOnClickListener
            }
            val clientId = editClientId.text?.toString().orEmpty().trim()
            if (clientId.isBlank()) {
                toast(getString(R.string.twitch_client_id_required))
                editClientId.requestFocus()
                return@setOnClickListener
            }
            TwitchAuthStore.saveClientId(requireContext(), clientId)
            twitchLinkJob?.cancel()
            pendingActivateUri = null
            btnTwitchActivate.visibility = View.GONE
            btnTwitchLink.isEnabled = false
            txtTwitchAccount.text = getString(R.string.twitch_link_requesting)
            twitchLinkJob = viewLifecycleOwner.lifecycleScope.launch {
                try {
                    TwitchAuth.link(requireContext(), clientId) { device ->
                        pendingActivateUri = device.verificationUri
                        txtTwitchAccount.text = getString(
                            R.string.twitch_link_prompt,
                            device.userCode
                        ) + "\n" + getString(R.string.twitch_link_waiting)
                        btnTwitchActivate.visibility = View.VISIBLE
                        openTwitchActivate(device.verificationUri)
                    }
                    if (!isAdded) return@launch
                    pendingActivateUri = null
                    btnTwitchActivate.visibility = View.GONE
                    refreshAccountUi()
                    val keyResult = runCatching { TwitchAuth.fetchStreamKey(requireContext()) }
                    if (!isAdded) return@launch
                    keyResult.onSuccess { key ->
                        applyStreamKeyFromAccount(key)
                        toast(getString(R.string.twitch_key_fetched))
                    }.onFailure { e ->
                        toast(getString(R.string.twitch_key_fetch_error, authErrorMessage(e)))
                    }
                } catch (c: CancellationException) {
                    throw c
                } catch (t: Throwable) {
                    if (!isAdded) return@launch
                    pendingActivateUri = null
                    btnTwitchActivate.visibility = View.GONE
                    refreshAccountUi()
                    txtTwitchAccount.text = authErrorMessage(t)
                    toast(txtTwitchAccount.text.toString())
                } finally {
                    if (isAdded) {
                        btnTwitchLink.isEnabled = true
                    }
                }
            }
        }

        switchRemember.setOnCheckedChangeListener { _, _ ->
            runCatching { TwitchStreamStore.save(requireContext(), currentStreamSettings()) }
        }

        view.findViewById<MaterialButton>(R.id.btnTwitchDashboard).setOnClickListener {
            runCatching {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://dashboard.twitch.tv/settings/stream")))
            }.onFailure { toast(getString(R.string.twitch_open_dashboard)) }
        }

        btnTwitchStart.setOnClickListener {
            if (TwitchStreamController.state.value.active) {
                TwitchStreamService.stop(requireContext())
                return@setOnClickListener
            }
            val settings = currentStreamSettings()
            if (settings.streamKey.isNotBlank()) {
                proceedStreamStart(settings)
                return@setOnClickListener
            }
            val session = TwitchAuthStore.load(requireContext())
            if (session.isLinked) {
                btnTwitchStart.isEnabled = false
                txtStreamStatus.text = getString(R.string.twitch_status_preparing)
                viewLifecycleOwner.lifecycleScope.launch {
                    val result = runCatching { TwitchAuth.fetchStreamKey(requireContext()) }
                    if (!isAdded) return@launch
                    btnTwitchStart.isEnabled = true
                    result.onSuccess { key ->
                        editTwitchKey.setText(key)
                        toast(getString(R.string.twitch_key_fetched))
                        proceedStreamStart(currentStreamSettings())
                    }.onFailure { e ->
                        toast(getString(R.string.twitch_key_fetch_error, authErrorMessage(e)))
                        refreshAccountUi()
                        if (TwitchStreamController.state.value.status == TwitchStreamStatus.IDLE) {
                            txtStreamStatus.text = getString(R.string.twitch_status_idle)
                        }
                    }
                }
            } else {
                toast(getString(R.string.twitch_invalid_key))
                editTwitchKey.requestFocus()
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                TwitchStreamController.state.collect { st ->
                    btnTwitchStart.text = getString(
                        if (st.active) R.string.twitch_stop else R.string.twitch_start
                    )
                    txtStreamStatus.text = when (st.status) {
                        TwitchStreamStatus.IDLE -> getString(R.string.twitch_status_idle)
                        TwitchStreamStatus.PREPARING ->
                            st.message ?: getString(R.string.twitch_status_preparing)
                        TwitchStreamStatus.LIVE -> getString(R.string.twitch_status_live)
                        TwitchStreamStatus.ERROR ->
                            getString(R.string.twitch_status_error_fmt, st.message.orEmpty())
                    }
                }
            }
        }

        val txtAppInfo = view.findViewById<TextView>(R.id.txtAppInfo)
        val version = runCatching {
            requireContext().packageManager.getPackageInfo(requireContext().packageName, 0).versionName
        }.getOrNull() ?: "1.0.0"
        txtAppInfo.text = getString(
            R.string.system_app_info_fmt,
            version,
            Build.VERSION.RELEASE,
            Build.VERSION.SDK_INT,
            Build.SUPPORTED_ABIS.firstOrNull() ?: "?"
        )

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    vm.overlayState.collect { st ->
                        val r = st.lastCapture
                        if (r == null) {
                            txtResult.text = getString(R.string.system_no_test)
                            txtDetail.text = ""
                        } else {
                            txtResult.text = "${r.verdictLabel(requireContext())}\n${r.message}"
                            txtDetail.text = renderDetail(r)
                        }
                    }
                }
                launch {
                    vm.settings.collect { s ->
                        syncing = true
                        switchAutoStart.isChecked = s.system.autoStart
                        syncing = false
                    }
                }
            }
        }
    }

    private fun launchStreamProjection() {
        val mpm = requireContext()
            .getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        runCatching { streamProjectionLauncher.launch(mpm.createScreenCaptureIntent()) }
            .onFailure { toast(getString(R.string.twitch_err_projection)) }
    }

    private fun exportSettings(uri: Uri) {
        runCatching {
            val json = SettingsJson.encode(vm.settings.value)
            requireContext().contentResolver.openOutputStream(uri)?.use {
                it.write(json.toByteArray(Charsets.UTF_8))
            } ?: error("sem stream")
        }.onSuccess {
            toast(getString(R.string.toast_export_ok))
        }.onFailure {
            toast(getString(R.string.toast_export_failed))
        }
    }

    private fun importSettings(uri: Uri) {
        val raw = runCatching {
            requireContext().contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull()
        val parsed = SettingsJson.decodeStrict(raw)
        if (parsed == null) {
            toast(getString(R.string.toast_import_invalid))
            return
        }
        runCatching {
            vm.replaceSettings(parsed)
        }.onSuccess {
            toast(getString(R.string.toast_import_ok))
        }.onFailure {
            toast(getString(R.string.toast_import_failed))
        }
    }

    private fun renderDetail(r: CaptureReport): String = buildString {
        append(getString(R.string.system_detail_screen_fmt, r.width, r.height, r.overlayRect?.toString() ?: "n/d"))
        append(getString(
            R.string.system_report_motion_fmt,
            "%.2f".format(r.changedInsideOverlay * 100),
            "%.2f".format(r.changedOutsideOverlay * 100)
        ))
        if (r.frameAFile != null) append(getString(R.string.system_report_frame_a, r.frameAFile))
        if (r.frameBFile != null) append(getString(R.string.system_report_frame_b, r.frameBFile))
        if (r.reportFile != null) append(getString(R.string.system_detail_report_file_fmt, r.reportFile))
    }

    override fun onResume() {
        super.onResume()
        refreshPermissions()
    }

    private fun refreshPermissions() {
        val v = view ?: return
        val ctx = requireContext()
        val overlayOk = Permissions.canDrawOverlays(ctx)
        v.findViewById<TextView>(R.id.txtOverlayPerm).text =
            getString(if (overlayOk) R.string.perm_overlay_granted else R.string.perm_overlay_denied)
        v.findViewById<MaterialButton>(R.id.btnOverlayPerm).text =
            getString(if (overlayOk) R.string.perm_overlay_manage else R.string.system_grant_overlay)
        val notifOk = Permissions.areNotificationsEnabled(ctx)
        v.findViewById<TextView>(R.id.txtNotifPerm).text =
            getString(if (notifOk) R.string.perm_notif_enabled else R.string.perm_notif_disabled)
        val batteryOk = Permissions.isIgnoringBatteryOptimizations(ctx)
        v.findViewById<TextView>(R.id.txtBattery).text =
            getString(if (batteryOk) R.string.perm_battery_ok else R.string.perm_battery_active)
        updateLanguageButton()
    }

    private fun updateLanguageButton() {
        val v = view ?: return
        val btn = v.findViewById<MaterialButton>(R.id.btnLanguage) ?: return
        val locales = AppCompatDelegate.getApplicationLocales()
        val label = if (locales.isEmpty) {
            getString(R.string.language_system)
        } else {
            val tag = locales.toLanguageTags().lowercase()
            when {
                tag.startsWith("pt") -> getString(R.string.language_pt)
                tag.startsWith("en") -> getString(R.string.language_en)
                tag.startsWith("es") -> getString(R.string.language_es)
                else -> tag
            }
        }
        btn.text = getString(R.string.system_language_fmt, label)
    }

    private fun toast(msg: String) {
        if (isAdded) Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
    }
}
