package com.yawmi.app

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.yawmi.app.notify.LocaleHelper
import com.yawmi.app.ui.YawmiApp

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()

    private var unlocked by mutableStateOf(false)
    private var quick by mutableStateOf<String?>(null)
    private var stoppedAt = 0L

    private val credentialLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) unlocked = true
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The data file is the source of truth for the language. If it differs from the copy used to
        // build this activity's resources (for example right after a backup was restored), rebuild.
        val storedLang = vm.data.settings.lang
        if (LocaleHelper.savedLang(this) != storedLang) {
            LocaleHelper.saveLang(this, storedLang)
            recreate()
            return
        }
        enableEdgeToEdge()
        quick = intent?.getStringExtra("quick")

        setContent {
            val lock = vm.data.settings.appLock
            // Hide the screen from the recent-apps switcher and screenshots while App lock is on.
            LaunchedEffect(lock) {
                if (lock) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
            YawmiApp(
                vm = vm,
                locked = !unlocked,
                onUnlock = { requestUnlock() },
                onLanguageChanged = { recreate() },
                onLockChanged = { unlocked = true },
                quick = quick,
                onQuickHandled = { quick = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        quick = intent.getStringExtra("quick")
    }

    override fun onStart() {
        super.onStart()
        vm.reload()
        if (vm.data.settings.appLock && SystemClock.elapsedRealtime() - stoppedAt > LOCK_AFTER_MS) unlocked = false
    }

    override fun onStop() {
        super.onStop()
        stoppedAt = SystemClock.elapsedRealtime()
    }

    private fun requestUnlock() {
        val km = getSystemService(KeyguardManager::class.java)
        val credential = km?.createConfirmDeviceCredentialIntent(getString(R.string.app_name), getString(R.string.lock_prompt))
        if (km == null || credential == null || !km.isDeviceSecure) {
            // The phone no longer has a screen lock, so there is nothing to verify against.
            unlocked = true
        } else {
            credentialLauncher.launch(credential)
        }
    }

    private companion object {
        const val LOCK_AFTER_MS = 30_000L
    }
}
