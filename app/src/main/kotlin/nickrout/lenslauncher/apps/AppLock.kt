package nickrout.lenslauncher.apps

import android.app.KeyguardManager
import android.content.Context
import android.widget.Toast
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.apps.AppKey

/** Asks the user to show it's them: with a fingerprint or face, or the device's PIN, pattern or password. */
interface Authenticator {
    /** Whether the device has a screen lock, without which there's nothing to ask for. */
    fun available(): Boolean

    /** @return true once the user is confirmed; false if they cancel or it fails */
    suspend fun authenticate(title: String, subtitle: String?): Boolean
}

/** [Authenticator] with the system's biometric prompt, which offers the screen lock too. */
class BiometricAuthenticator(private val activity: FragmentActivity) : Authenticator {

    override fun available(): Boolean = activity.getSystemService(KeyguardManager::class.java).isDeviceSecure

    override suspend fun authenticate(title: String, subtitle: String?): Boolean =
        suspendCancellableCoroutine { continuation ->
            val prompt = BiometricPrompt(
                activity,
                ContextCompat.getMainExecutor(activity),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        if (continuation.isActive) continuation.resume(true)
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        if (continuation.isActive) continuation.resume(false)
                    }

                    // A finger that isn't recognized leaves the prompt up to try again, so it isn't an answer.
                },
            )
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .apply { if (subtitle != null) setSubtitle(subtitle) }
                // Whatever unlocks the phone: weak biometrics (as face unlock often is), or the screen lock.
                .setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
                .build()
            prompt.authenticate(info)
            continuation.invokeOnCancellation { prompt.cancelAuthentication() }
        }
}

/**
 * Stands before every way Lens Launcher opens an app (the lens, the Apps screen, and the app menu's shortcuts) and
 * before an app is locked or its lock removed.
 */
interface AppGate {
    /**
     * @param locked whether the app is locked and the lock applies (see AppEntry.locked)
     * @return true if [key] may open now
     */
    suspend fun mayOpen(key: AppKey, label: String, locked: Boolean): Boolean

    /**
     * Asks before [key] is locked ([lock] true) or its lock removed. Without a screen lock there's nothing to lock
     * with, so it says so instead.
     *
     * @return true once the user is confirmed
     */
    suspend fun mayChangeLock(key: AppKey, label: String, lock: Boolean): Boolean
}

/** Lets everything through: for previews and tests, and wherever nothing can be asked. */
object OpenGate : AppGate {
    override suspend fun mayOpen(key: AppKey, label: String, locked: Boolean) = true

    override suspend fun mayChangeLock(key: AppKey, label: String, lock: Boolean) = true
}

/**
 * [AppGate] for locked apps: a locked app opens only once the user is confirmed, every time, as locking it and
 * removing its lock ask too.
 */
class LockGate(private val context: Context, private val authenticator: Authenticator) : AppGate {

    override suspend fun mayOpen(key: AppKey, label: String, locked: Boolean): Boolean {
        if (!locked) return true
        // With the screen lock since removed there's nothing to ask for, and the app opens.
        if (!authenticator.available()) return true
        return authenticator.authenticate(context.getString(R.string.unlock_app_title, label), null)
    }

    override suspend fun mayChangeLock(key: AppKey, label: String, lock: Boolean): Boolean {
        if (!authenticator.available()) {
            Toast.makeText(context, R.string.lock_needs_screen_lock, Toast.LENGTH_LONG).show()
            return false
        }
        return if (lock) {
            authenticator.authenticate(
                context.getString(R.string.lock_app_title, label),
                context.getString(R.string.lock_app_subtitle),
            )
        } else {
            authenticator.authenticate(context.getString(R.string.remove_lock_title, label), null)
        }
    }
}

/** The gate for opening and locking apps here, provided by each activity. */
val LocalAppGate = staticCompositionLocalOf<AppGate> { OpenGate }
