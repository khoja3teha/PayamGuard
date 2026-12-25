package ir.payamguard.sms

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import ir.payamguard.sms.sms.DeviceContactsHelper
import ir.payamguard.sms.sms.DeviceSmsHelper
import ir.payamguard.sms.sms.FloatingSmsOverlayService
import ir.payamguard.sms.sms.NotificationHelper
import ir.payamguard.sms.ui.PayamGuardApp
import ir.payamguard.sms.ui.PayamGuardViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: PayamGuardViewModel by viewModels()

    private var openAddressState by mutableStateOf<String?>(null)
    private var openNameState by mutableStateOf<String?>(null)
    private var openDraftBodyState by mutableStateOf<String?>(null)
    private var openRequestToken by mutableIntStateOf(0)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { viewModel.refreshAll() }

    private val defaultSmsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { viewModel.refreshAll() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NotificationHelper.ensureChannel(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.decorView.setOnApplyWindowInsetsListener { v, insets ->
                FloatingSmsOverlayService.cacheDisplayCutout(
                    context = this,
                    insets = insets,
                    screenWidth = resources.displayMetrics.widthPixels
                )
                v.onApplyWindowInsets(insets)
            }
        }
        requestMissingPermissionsOnly()
        handleIncomingIntent(intent)

        setContent {
            PayamGuardApp(
                viewModel = viewModel,
                initialAddress = openAddressState,
                initialName = openNameState,
                initialDraftBody = openDraftBodyState,
                initialOpenToken = openRequestToken,
                onConsumeInitialDraft = { openDraftBodyState = null },
                onConsumeInitialAddress = {
                    openAddressState = null
                    openNameState = null
                },
                onRequestDefaultSms = {
                    defaultSmsLauncher.launch(DeviceSmsHelper.buildDefaultSmsIntent(this))
                },
                onRequestPermissions = { requestMissingPermissionsOnly(forceAll = true) }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        NotificationHelper.cancelAllNotifications(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.decorView.rootWindowInsets?.let { insets ->
                FloatingSmsOverlayService.cacheDisplayCutout(
                    context = this,
                    insets = insets,
                    screenWidth = resources.displayMetrics.widthPixels
                )
            }
        }
        viewModel.refreshAll()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val extraAddr = intent.getStringExtra("extra_open_address")?.takeIf { it.isNotBlank() }
        val extraName = intent.getStringExtra("extra_open_name")?.takeIf { it.isNotBlank() }
        val addrExtra = intent.getStringExtra("address")?.takeIf { it.isNotBlank() }

        var parsedAddress: String? = extraAddr ?: addrExtra
        var parsedBody: String? = intent.getStringExtra("sms_body")
            ?: intent.getStringExtra(Intent.EXTRA_TEXT)

        val data: Uri? = intent.data
        if (data != null && parsedAddress.isNullOrBlank()) {
            val scheme = data.scheme?.lowercase()
            if (scheme in setOf("sms", "smsto", "mms", "mmsto")) {
                val rawPart = data.schemeSpecificPart ?: ""
                val qIdx = rawPart.indexOf('?')
                val numberPart = if (qIdx >= 0) rawPart.substring(0, qIdx) else rawPart
                val cleaned = Uri.decode(numberPart)
                    .split(",", ";")
                    .firstOrNull { it.isNotBlank() }
                    ?.trim()
                if (!cleaned.isNullOrBlank()) {
                    parsedAddress = cleaned
                }
                if (parsedBody.isNullOrBlank() && qIdx >= 0) {
                    val query = rawPart.substring(qIdx + 1)
                    query.split("&").forEach { param ->
                        val kv = param.split("=", limit = 2)
                        if (kv.size == 2 && kv[0].equals("body", ignoreCase = true)) {
                            parsedBody = Uri.decode(kv[1])
                        }
                    }
                }
            }
        }

        if (!parsedAddress.isNullOrBlank()) {
            openAddressState = parsedAddress
            openNameState = extraName
                ?: DeviceContactsHelper.lookupContactName(this, parsedAddress)
                ?: parsedAddress
            openDraftBodyState = parsedBody
            openRequestToken++
            NotificationHelper.cancelNotificationForSender(this, parsedAddress)
        }
    }

    private fun requestMissingPermissionsOnly(forceAll: Boolean = false) {
        val required = mutableListOf(
            Manifest.permission.READ_SMS,
            Manifest.permission.RECEIVE_SMS,
            Manifest.permission.SEND_SMS,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_PHONE_STATE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            required.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        val missing = if (forceAll) {
            required
        } else {
            required.filter {
                ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
            }
        }
        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }
}
