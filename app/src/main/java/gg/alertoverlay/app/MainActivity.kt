package gg.alertoverlay.app

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.google.android.material.bottomnavigation.BottomNavigationView
import gg.alertoverlay.app.ui.AlertSettingsFragment
import gg.alertoverlay.app.ui.GamingModeFragment
import gg.alertoverlay.app.ui.HomeFragment
import gg.alertoverlay.app.ui.SystemFragment
import gg.alertoverlay.app.ui.WindowSettingsFragment

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val nav = findViewById<BottomNavigationView>(R.id.bottomNav)
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.fragmentContainer, HomeFragment())
                .commit()
        }
        nav.setOnItemSelectedListener { item ->
            val fragment: Fragment = when (item.itemId) {
                R.id.nav_home -> HomeFragment()
                R.id.nav_window -> WindowSettingsFragment()
                R.id.nav_alerts -> AlertSettingsFragment()
                R.id.nav_gaming -> GamingModeFragment()
                R.id.nav_system -> SystemFragment()
                else -> return@setOnItemSelectedListener false
            }
            supportFragmentManager.beginTransaction()
                .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
                .replace(R.id.fragmentContainer, fragment)
                .commit()
            true
        }
    }

    fun navigateTo(itemId: Int) {
        val nav = findViewById<BottomNavigationView>(R.id.bottomNav)
        if (nav.selectedItemId != itemId) {
            nav.selectedItemId = itemId
        }
    }
}
