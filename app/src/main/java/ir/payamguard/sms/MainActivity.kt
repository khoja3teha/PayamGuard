package ir.payamguard.sms

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import ir.payamguard.sms.sms.DeviceSmsHelper
import ir.payamguard.sms.sms.NotificationHelper
import ir.payamguard.sms.ui.PayamGuardApp
import ir.payamguard.sms.ui.PayamGuardViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: PayamGuardViewModel by viewModels()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { viewModel.refreshAll() }

    private val defaultSmsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { viewModel.refreshAll() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NotificationHelper.ensureChannel(this)
        requestRequiredPermissions()

        val initialAddress = intent?.getStringExtra("extra_open_address")
        val initialName = intent?.getStringExtra("extra_open_name")

        setContent {
            PayamGuardApp(
                viewModel = viewModel,
                initialAddress = initialAddress,
                initialName = initialName,
                onRequestDefaultSms = {
                    defaultSmsLauncher.launch(DeviceSmsHelper.buildDefaultSmsIntent(this))
                },
                onRequestPermissions = { requestRequiredPermissions() }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshAll()
    }

    private fun requestRequiredPermissions() {
        val perms = mutableListOf(
            Manifest.permission.READ_SMS,
            Manifest.permission.RECEIVE_SMS,
            Manifest.permission.SEND_SMS,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.RECORD_AUDIO
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissionLauncher.launch(perms.toTypedArray())
    }
}
