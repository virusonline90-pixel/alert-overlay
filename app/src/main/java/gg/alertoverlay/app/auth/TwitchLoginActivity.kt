package gg.alertoverlay.app.auth

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import gg.alertoverlay.app.MainActivity
import gg.alertoverlay.app.R
import kotlinx.coroutines.launch

class TwitchLoginActivity : AppCompatActivity() {
    private lateinit var status: TextView
    private lateinit var login: MaterialButton
    private var handlingCallback = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!AuthConfig.isConfigured) {
            showLogin(getString(R.string.auth_not_configured), false)
            return
        }
        showLogin(getString(R.string.auth_prompt_login), true)
        handleCallback(intent?.data)
        if (intent?.data == null) restore()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleCallback(intent.data)
    }

    private fun showLogin(message: String, enabled: Boolean) {
        val pad = (24 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(pad, pad, pad, pad)
            setBackgroundColor(getColor(R.color.lp_bg))
        }
        val card = MaterialCardView(this).apply {
            radius = 28f
            cardElevation = 2f
            setCardBackgroundColor(getColor(R.color.lp_surface))
            addView(LinearLayout(this@TwitchLoginActivity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(pad, pad, pad, pad)
                addView(TextView(this@TwitchLoginActivity).apply {
                    text = getString(R.string.auth_brand)
                    textSize = 13f
                    letterSpacing = .16f
                    setTextColor(getColor(R.color.lp_on_surface_variant))
                })
                addView(TextView(this@TwitchLoginActivity).apply {
                    text = getString(R.string.auth_screen_title)
                    textSize = 25f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(getColor(R.color.lp_on_surface))
                    setPadding(0, (12 * resources.displayMetrics.density).toInt(), 0, (8 * resources.displayMetrics.density).toInt())
                })
                status = TextView(this@TwitchLoginActivity).apply {
                    text = message
                    textSize = 14f
                    setTextColor(getColor(R.color.lp_on_surface_variant))
                }
                addView(status)
                login = MaterialButton(this@TwitchLoginActivity).apply {
                    text = getString(R.string.auth_login_button)
                    isEnabled = enabled
                    setIconResource(R.drawable.ic_twitch)
                    iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
                    iconPadding = (10 * resources.displayMetrics.density).toInt()
                    iconTint = ColorStateList.valueOf(getColor(R.color.lp_on_primary))
                    gravity = Gravity.CENTER
                    setPadding((20 * resources.displayMetrics.density).toInt(), paddingTop, (20 * resources.displayMetrics.density).toInt(), paddingBottom)
                    setOnClickListener { beginLogin() }
                }
                addView(login, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = (22 * resources.displayMetrics.density).toInt()
                    gravity = Gravity.CENTER_HORIZONTAL
                })
                addView(TextView(this@TwitchLoginActivity).apply {
                    text = getString(R.string.auth_disclaimer)
                    textSize = 11f
                    setTextColor(getColor(R.color.lp_on_surface_variant))
                    setPadding(0, (14 * resources.displayMetrics.density).toInt(), 0, 0)
                })
            })
        }
        root.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        setContentView(root)
    }

    private fun restore() {
        login.isEnabled = false
        status.text = getString(R.string.auth_checking_session)
        lifecycleScope.launch {
            val profile = SupabaseAuth.restoreSession(this@TwitchLoginActivity)
            if (profile != null) openApp() else {
                status.text = getString(R.string.auth_prompt_login)
                login.isEnabled = true
            }
        }
    }

    private fun beginLogin() {
        runCatching {
            val url = SupabaseAuth.createAuthorizationUrl(this)
            login.isEnabled = false
            status.text = getString(R.string.auth_opening_twitch)
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            status.text = it.message ?: getString(R.string.auth_start_login_error)
            login.isEnabled = true
        }
    }

    private fun handleCallback(uri: Uri?) {
        if (uri == null || uri.scheme != "gg.alertoverlay.app" || uri.host != "auth" || uri.path != "/callback" || handlingCallback) return
        handlingCallback = true
        login.isEnabled = false
        status.text = getString(R.string.auth_validating)
        lifecycleScope.launch {
            runCatching { SupabaseAuth.completeLogin(this@TwitchLoginActivity, uri) }
                .onSuccess { openApp() }
                .onFailure {
                    handlingCallback = false
                    status.text = it.message ?: getString(R.string.auth_login_failed)
                    login.isEnabled = true
                }
        }
    }

    private fun openApp() {
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
    }
}
