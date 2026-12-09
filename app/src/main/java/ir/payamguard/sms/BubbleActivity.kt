package ir.payamguard.sms

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import ir.payamguard.sms.domain.SpamFilterEngine
import ir.payamguard.sms.ui.ConversationScreen
import ir.payamguard.sms.ui.PayamGuardTheme
import ir.payamguard.sms.ui.PayamGuardViewModel
import ir.payamguard.sms.ui.stringsFor

class BubbleActivity : ComponentActivity() {
    private val viewModel: PayamGuardViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val address = intent?.getStringExtra("extra_address") ?: ""
        val name = intent?.getStringExtra("extra_name") ?: address

        setContent {
            val settings by viewModel.settings.collectAsState()
            val contactPrefs by viewModel.contactPrefs.collectAsState()
            val strings = remember(settings.language) { stringsFor(settings.language) }
            val layoutDir = if (settings.language == "en") LayoutDirection.Ltr else LayoutDirection.Rtl
            val norm = SpamFilterEngine.normalizePhone(address)
            val pref = contactPrefs.firstOrNull { it.normalizedAddress == norm }

            LaunchedEffect(address) {
                if (address.isNotBlank()) viewModel.loadConversation(address)
            }

            CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
                PayamGuardTheme(settings = settings) {
                    ConversationScreen(
                        address = address,
                        displayName = name,
                        pref = pref,
                        viewModel = viewModel,
                        strings = strings,
                        onBack = {
                            viewModel.clearActiveConversation()
                            finish()
                        }
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        viewModel.clearActiveConversation()
        super.onDestroy()
    }
}
