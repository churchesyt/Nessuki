package eu.kanade.tachiyomi.ui.setting.track

import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import eu.kanade.tachiyomi.data.sync.service.GoogleDriveService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.sy.SYMR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// ANZ -->
class GoogleDriveLoginActivity : AppCompatActivity() {
    private val service = Injekt.get<GoogleDriveService>()
    private val client by lazy { Identity.getAuthorizationClient(this) }
    private var awaitingConsent = false
    private val consent = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        awaitingConsent = false
        if (result.resultCode != RESULT_OK) {
            finish()
        } else {
            try {
                accept(client.getAuthorizationResultFromIntent(result.data))
            } catch (e: Exception) {
                fail(e)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        awaitingConsent = savedInstanceState?.getBoolean("consent") == true
        if (awaitingConsent) return
        client.authorize(service.request())
            .addOnSuccessListener { result ->
                if (isDestroyed || isFinishing) return@addOnSuccessListener
                val pending = result.pendingIntent
                if (pending != null) {
                    awaitingConsent = true
                    consent.launch(IntentSenderRequest.Builder(pending).build())
                } else {
                    accept(result)
                }
            }
            .addOnFailureListener { fail(it) }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("consent", awaitingConsent)
        super.onSaveInstanceState(outState)
    }

    private fun accept(result: AuthorizationResult) {
        lifecycleScope.launch {
            try {
                service.connect(checkNotNull(result.accessToken))
                Toast.makeText(this@GoogleDriveLoginActivity, stringResource(SYMR.strings.google_drive_login_success), Toast.LENGTH_LONG).show()
                finish()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                fail(e)
            }
        }
    }

    private fun fail(error: Exception) {
        if (isDestroyed) return
        val reason = error.message ?: error.javaClass.simpleName
        Toast.makeText(this, stringResource(SYMR.strings.google_drive_login_failed, reason), Toast.LENGTH_LONG).show()
        finish()
    }
}
// ANZ <--
