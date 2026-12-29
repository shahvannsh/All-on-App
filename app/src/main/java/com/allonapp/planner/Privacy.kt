package com.allonapp.planner

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.view.WindowManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalLifecycleOwner

/** Lock-screen privacy and optional app lock. These prefs are deliberately NOT in the backup allow-list,
 * so restoring a backup can never lock you out. */
object Privacy {
    private fun p(c: Context) = c.getSharedPreferences("autopilot_prefs", Context.MODE_PRIVATE)

    fun hideOnLockScreen(c: Context) = p(c).getBoolean("priv_hide_lock", false)
    fun setHideOnLockScreen(c: Context, on: Boolean) { p(c).edit().putBoolean("priv_hide_lock", on).apply() }

    fun appLockEnabled(c: Context) = p(c).getBoolean("app_lock", false)
    fun setAppLock(c: Context, on: Boolean) { p(c).edit().putBoolean("app_lock", on).apply() }

    /** Needs Android 11+ (framework BiometricPrompt with device-credential fallback) and a screen lock. */
    fun lockSupported(c: Context): Boolean =
        Build.VERSION.SDK_INT >= 30 && (c.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager)?.isDeviceSecure == true

    /** Shows a generic version on the lock screen when "hide details" is on. */
    fun apply(context: Context, builder: NotificationCompat.Builder, channelId: String, smallIcon: Int, publicTitle: String): NotificationCompat.Builder {
        if (!hideOnLockScreen(context)) return builder.setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        val pub = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(smallIcon)
            .setContentTitle(publicTitle)
            .setContentText(L.t("Tap to open"))
            .build()
        return builder.setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setPublicVersion(pub)
    }

    /** Widgets must not show or change content while the app needs unlocking. */
    fun widgetsLocked(c: Context) = appLockEnabled(c) && lockSupported(c)

    fun setSecureWindow(activity: Activity?, on: Boolean) {
        if (on) activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    fun authenticate(activity: Activity, onResult: (Boolean) -> Unit) {
        if (Build.VERSION.SDK_INT < 30) { onResult(false); return }
        val prompt = BiometricPrompt.Builder(activity)
            .setTitle("Unlock All on App")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
            .build()
        prompt.authenticate(CancellationSignal(), activity.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) { onResult(true) }
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) { onResult(false) }
        })
    }
}

@Composable
fun LockGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val activity = context as? Activity
    val enabled = Privacy.appLockEnabled(context) && Privacy.lockSupported(context)
    var unlocked by remember { mutableStateOf(!enabled) }
    var lastStop by remember { mutableLongStateOf(0L) }
    val owner = LocalLifecycleOwner.current

    DisposableEffect(owner, enabled) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_STOP) lastStop = System.currentTimeMillis()
            if (e == Lifecycle.Event.ON_START && enabled && lastStop > 0 && System.currentTimeMillis() - lastStop > 30_000) unlocked = false
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    DisposableEffect(enabled) {
        Privacy.setSecureWindow(activity, enabled)
        onDispose { }
    }

    fun ask() { if (activity != null) Privacy.authenticate(activity) { ok -> if (ok) unlocked = true } }
    LaunchedEffect(unlocked, enabled) { if (enabled && !unlocked) ask() }

    if (!enabled || unlocked) content() else {
        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("\uD83D\uDD12", fontSize = 56.sp)
            Text(L.t("All on App is locked"), style = MaterialTheme.typography.titleLarge)
            Button(onClick = { ask() }) { Text(L.t("Unlock")) }
        }
    }
}
