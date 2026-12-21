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
import android.os.SystemClock
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.AdapterView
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
import gg.alertoverlay.app.auth.AuthConfig
import gg.alertoverlay.app.auth.SecureAuthStorage
import gg.alertoverlay.app.auth.SupabaseAuth
import gg.alertoverlay.app.auth.TwitchLoginActivity
import gg.alertoverlay.app.capture.CaptureDiagnosticService
import gg.alertoverlay.app.capture.CaptureReport
import gg.alertoverlay.app.storage.SettingsJson
import gg.alertoverlay.app.stream.TwitchAudio
import gg.alertoverlay.app.stream.TwitchAudioRate
import gg.alertoverlay.app.stream.TwitchCountdown
import gg.alertoverlay.app.stream.TwitchFps
import gg.alertoverlay.app.stream.TwitchQuality
import gg.alertoverlay.app.stream.TwitchStreamController
import gg.alertoverlay.app.stream.TwitchStreamService
import gg.alertoverlay.app.stream.TwitchStreamSettings
import gg.alertoverlay.app.stream.TwitchStreamStatus
import gg.alertoverlay.app.stream.TwitchStreamStore
import gg.alertoverlay.app.util.Permissions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

class SystemFragment : Fragment() {

    private val vm: MainViewModel by activityViewModels<MainViewModel>()
    private var syncing = false

    private var pendingStreamStart = false
    private var pendingStreamSettings: TwitchStreamSettings? = null
    private var countdownJob: Job? = null
    private var liveTimerJob: Job? = null
    private var twitchInfoJob: Job? = null
    private var twitchLiveText: String? = null

    private val streamMicLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (pendingStreamStart) {
            pendingStreamStart = false
            if (granted) launchStreamProjectionWithCountdown()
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

        val authSession = SecureAuthStorage.load(requireContext())
        view.findViewById<TextView>(R.id.txtAuthAccount).text = authSession?.let {
            val username = it.optString("username")
            val display = it.optString("display_name").ifBlank { username }
            getString(R.string.auth_connected_as, display, username)
        } ?: getString(R.string.auth_no_account)
        view.findViewById<MaterialButton>(R.id.btnAuthLogout).setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.auth_logout_dialog_title)
                .setMessage(R.string.auth_logout_dialog_message)
                .setNegativeButton(R.string.auth_cancel, null)
                .setPositiveButton(R.string.auth_logout_confirm) { _, _ ->
                    viewLifecycleOwner.lifecycleScope.launch {
                        gg.alertoverlay.app.auth.SupabaseAuth.logout(requireContext())
                        startActivity(Intent(requireContext(), TwitchLoginActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
                        requireActivity().finish()
                    }
                }
                .show()
        }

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
        val spinnerFps = view.findViewById<Spinner>(R.id.spinnerTwitchFps)
        val spinnerAudioRate = view.findViewById<Spinner>(R.id.spinnerTwitchAudioRate)
        val spinnerCountdown = view.findViewById<Spinner>(R.id.spinnerTwitchCountdown)
        val switchRemember = view.findViewById<MaterialSwitch>(R.id.switchTwitchRemember)
        val switchKeepScreenOn = view.findViewById<MaterialSwitch>(R.id.switchTwitchKeepScreenOn)
        val btnTwitchStart = view.findViewById<MaterialButton>(R.id.btnTwitchStart)
        val txtStreamStatus = view.findViewById<TextView>(R.id.txtTwitchStreamStatus)

        val stored = TwitchStreamStore.load(requireContext())
        editTwitchKey.setText(stored.streamKey)
        switchRemember.isChecked = stored.rememberKey
        switchKeepScreenOn.isChecked = stored.keepScreenOn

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
        val fpsLabels = TwitchFps.entries.map { getString(it.labelRes) }.toTypedArray()
        val audioRateLabels = TwitchAudioRate.entries.map { getString(it.labelRes) }.toTypedArray()
        val countdownLabels = TwitchCountdown.entries.map { getString(it.labelRes) }.toTypedArray()
        fun bindSpinner(spinner: Spinner, labels: Array<String>) {
            spinner.adapter = ArrayAdapter(
                requireContext(), android.R.layout.simple_spinner_item, labels
            ).also { it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        }
        bindSpinner(spinnerQuality, qualityLabels)
        bindSpinner(spinnerAudio, audioLabels)
        bindSpinner(spinnerFps, fpsLabels)
        bindSpinner(spinnerAudioRate, audioRateLabels)
        bindSpinner(spinnerCountdown, countdownLabels)
        spinnerQuality.setSelection(stored.quality.ordinal.coerceIn(0, 2))
        spinnerAudio.setSelection(stored.audio.ordinal.coerceIn(0, 3))
        spinnerFps.setSelection(stored.fps.ordinal.coerceIn(0, 1))
        spinnerAudioRate.setSelection(stored.audioRate.ordinal.coerceIn(0, 2))
        spinnerCountdown.setSelection(stored.countdown.ordinal.coerceIn(0, 3))

        fun applyFpsAvailability() {
            val quality = TwitchQuality.entries[spinnerQuality.selectedItemPosition.coerceIn(0, 2)]
            val limited = quality == TwitchQuality.P480
            if (limited && spinnerFps.selectedItemPosition != 0) spinnerFps.setSelection(0)
            spinnerFps.isEnabled = !limited
            spinnerFps.alpha = if (limited) 0.5f else 1f
        }
        applyFpsAvailability()

        fun currentStreamSettings(): TwitchStreamSettings = TwitchStreamSettings(
            streamKey = editTwitchKey.text?.toString().orEmpty().trim(),
            quality = TwitchQuality.entries[spinnerQuality.selectedItemPosition.coerceIn(0, 2)],
            audio = TwitchAudio.entries[spinnerAudio.selectedItemPosition.coerceIn(0, 3)],
            rememberKey = switchRemember.isChecked,
            fps = TwitchFps.entries[spinnerFps.selectedItemPosition.coerceIn(0, 1)],
            audioRate = TwitchAudioRate.entries[spinnerAudioRate.selectedItemPosition.coerceIn(0, 2)],
            countdown = TwitchCountdown.entries[spinnerCountdown.selectedItemPosition.coerceIn(0, 3)],
            keepScreenOn = switchKeepScreenOn.isChecked
        )

        fun saveStreamSettingsQuietly() {
            runCatching { TwitchStreamStore.save(requireContext(), currentStreamSettings()) }
        }

        switchRemember.setOnCheckedChangeListener { _, _ -> saveStreamSettingsQuietly() }
        switchKeepScreenOn.setOnCheckedChangeListener { _, checked ->
            saveStreamSettingsQuietly()
            if (TwitchStreamController.state.value.status == TwitchStreamStatus.LIVE) {
                if (checked) {
                    requireActivity().window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    requireActivity().window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
        }
        val streamOptionListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, v: View?, position: Int, id: Long) {
                applyFpsAvailability()
                saveStreamSettingsQuietly()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        spinnerQuality.onItemSelectedListener = streamOptionListener
        spinnerAudio.onItemSelectedListener = streamOptionListener
        spinnerFps.onItemSelectedListener = streamOptionListener
        spinnerAudioRate.onItemSelectedListener = streamOptionListener
        spinnerCountdown.onItemSelectedListener = streamOptionListener

        var fetchingTwitchKey = false
        fun fetchTwitchKeyIntoField(statusText: TextView?) {
            if (fetchingTwitchKey) return
            if (!AuthConfig.canFetchStreamKey) {
                toast(getString(R.string.auth_error_twitch_client_id))
                return
            }
            fetchingTwitchKey = true
            statusText?.text = getString(R.string.twitch_key_fetching)
            viewLifecycleOwner.lifecycleScope.launch {
                try {
                    val key = SupabaseAuth.fetchStreamKey(requireContext())
                    editTwitchKey.setText(key)
                    runCatching { TwitchStreamStore.save(requireContext(), currentStreamSettings()) }
                    statusText?.text = getString(R.string.twitch_key_fetched)
                    toast(getString(R.string.twitch_key_fetched))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val msg = getString(R.string.twitch_key_fetch_failed, e.message.orEmpty())
                    statusText?.text = msg
                    toast(msg)
                } finally {
                    fetchingTwitchKey = false
                }
            }
        }

        view.findViewById<MaterialButton>(R.id.btnTwitchFetchKey).setOnClickListener {
            fetchTwitchKeyIntoField(txtStreamStatus)
        }
        if (stored.streamKey.isBlank() && AuthConfig.canFetchStreamKey) {
            fetchTwitchKeyIntoField(null)
        }

        view.findViewById<MaterialButton>(R.id.btnTwitchDashboard).setOnClickListener {
            runCatching {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://dashboard.twitch.tv/settings/stream")))
            }.onFailure { toast(getString(R.string.twitch_open_dashboard)) }
        }

        fun proceedStreamStart() {
            val settings = currentStreamSettings()
            if (settings.streamKey.isBlank()) {
                toast(getString(R.string.twitch_invalid_key))
                editTwitchKey.requestFocus()
                return
            }
            runCatching { TwitchStreamStore.save(requireContext(), settings) }
            pendingStreamSettings = settings
            if (settings.audio != TwitchAudio.NONE &&
                ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.RECORD_AUDIO) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                pendingStreamStart = true
                streamMicLauncher.launch(Manifest.permission.RECORD_AUDIO)
            } else {
                launchStreamProjectionWithCountdown()
            }
        }

        btnTwitchStart.setOnClickListener {
            if (countdownJob?.isActive == true) return@setOnClickListener
            if (TwitchStreamController.state.value.active) {
                TwitchStreamService.stop(requireContext())
                return@setOnClickListener
            }
            if (currentStreamSettings().streamKey.isBlank() && AuthConfig.canFetchStreamKey) {
                if (fetchingTwitchKey) {
                    toast(getString(R.string.twitch_key_fetching))
                    return@setOnClickListener
                }
                fetchingTwitchKey = true
                btnTwitchStart.isEnabled = false
                viewLifecycleOwner.lifecycleScope.launch {
                    try {
                        val key = SupabaseAuth.fetchStreamKey(requireContext())
                        editTwitchKey.setText(key)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        toast(getString(R.string.twitch_key_fetch_failed, e.message.orEmpty()))
                    } finally {
                        fetchingTwitchKey = false
                        btnTwitchStart.isEnabled = true
                    }
                    proceedStreamStart()
                }
                return@setOnClickListener
            }
            proceedStreamStart()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                TwitchStreamController.state.collect { st ->
                    btnTwitchStart.text = getString(
                        if (st.active) R.string.twitch_stop else R.string.twitch_start
                    )
                    if (st.status != TwitchStreamStatus.LIVE) {
                        liveTimerJob?.cancel()
                        liveTimerJob = null
                        twitchInfoJob?.cancel()
                        twitchInfoJob = null
                        twitchLiveText = null
                    }
                    when (st.status) {
                        TwitchStreamStatus.IDLE -> txtStreamStatus.text =
                            getString(R.string.twitch_status_idle)
                        TwitchStreamStatus.PREPARING -> txtStreamStatus.text =
                            st.message ?: getString(R.string.twitch_status_preparing)
                        TwitchStreamStatus.LIVE -> {
                            if (liveTimerJob?.isActive != true) {
                                liveTimerJob = launch {
                                    val startedAt = st.liveStartedAtElapsed
                                        ?: SystemClock.elapsedRealtime()
                                    while (isActive) {
                                        val secs =
                                            (SystemClock.elapsedRealtime() - startedAt) / 1000L
                                        val base = getString(
                                            R.string.twitch_status_live_elapsed_fmt,
                                            formatElapsed(secs)
                                        )
                                        val kbps = TwitchStreamController.state.value.bitrateKbps
                                        val line = if (kbps > 0) {
                                            getString(
                                                R.string.twitch_status_live_bitrate_fmt,
                                                base,
                                                kbps
                                            )
                                        } else {
                                            base
                                        }
                                        val info = twitchLiveText
                                        txtStreamStatus.text = if (info != null) {
                                            line + "\n" + info
                                        } else {
                                            line
                                        }
                                        delay(1000L)
                                    }
                                }
                            }
                            if (twitchInfoJob?.isActive != true) {
                                twitchInfoJob = launch {
                                    // Da' tempo para a Twitch detectar a publicacao.
                                    delay(8_000L)
                                    while (isActive) {
                                        twitchLiveText = try {
                                            val info = SupabaseAuth.fetchLiveInfo(requireContext())
                                            if (info.live) {
                                                getString(
                                                    R.string.twitch_status_twitch_live_fmt,
                                                    info.viewers
                                                )
                                            } else {
                                                getString(R.string.twitch_status_twitch_offline)
                                            }
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (e: Exception) {
                                            getString(R.string.twitch_status_twitch_unknown)
                                        }
                                        delay(15_000L)
                                    }
                                }
                            }
                        }
                        TwitchStreamStatus.ERROR -> txtStreamStatus.text =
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
        ) + nscTag()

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

    override fun onDestroyView() {
        countdownJob?.cancel()
        liveTimerJob?.cancel()
        twitchInfoJob?.cancel()
        countdownJob = null
        liveTimerJob = null
        twitchInfoJob = null
        twitchLiveText = null
        super.onDestroyView()
    }

    private fun launchStreamProjectionWithCountdown() {
        val seconds = pendingStreamSettings?.countdown?.seconds ?: 0
        if (seconds <= 0) {
            launchStreamProjection()
            return
        }
        val root = view ?: return
        val btn = root.findViewById<MaterialButton>(R.id.btnTwitchStart)
        val txt = root.findViewById<TextView>(R.id.txtTwitchStreamStatus)
        countdownJob?.cancel()
        btn.isEnabled = false
        countdownJob = viewLifecycleOwner.lifecycleScope.launch {
            try {
                for (remaining in seconds downTo 1) {
                    txt.text = getString(R.string.twitch_countdown_status_fmt, remaining)
                    delay(1000L)
                }
            } finally {
                btn.isEnabled = true
            }
            if (isAdded) launchStreamProjection()
        }
    }

    private fun formatElapsed(totalSeconds: Long): String {
        val secs = totalSeconds.coerceAtLeast(0)
        val h = secs / 3600
        val m = (secs % 3600) / 60
        val s = secs % 60
        return if (h > 0) {
            String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.US, "%02d:%02d", m, s)
        }
    }

    /**
     * Diagnostico: a config de rede antiga bloqueava cleartext so' para twitch.tv
     * (domain-config), o que quebra o RTMPS. Se twitch.tv estiver bloqueado e
     * outro dominio nao, o APK instalado ainda tem a config antiga.
     */
    private fun nscTag(): String = runCatching {
        val policy = android.security.NetworkSecurityPolicy.getInstance()
        val twitch = policy.isCleartextTrafficPermitted("twitch.tv")
        val other = policy.isCleartextTrafficPermitted("example.invalid")
        if (twitch == other) " · NSC ok" else " · NSC ANTIGO (domain-config presente)"
    }.getOrDefault("")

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
