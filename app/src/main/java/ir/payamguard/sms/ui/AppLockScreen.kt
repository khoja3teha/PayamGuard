package ir.payamguard.sms.ui

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CenterFocusWeak
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.security.MessageDigest
import java.security.SecureRandom
import kotlin.math.roundToInt

/**
 * Offline cryptographic hashing and native Android BiometricPrompt helper for App Lock.
 */
object PasscodeCrypto {
    fun generateSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashSecret(secret: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = "$salt::${secret.trim().lowercase()}::amessages_offline_lock".toByteArray(Charsets.UTF_8)
        return digest.digest(input).joinToString("") { "%02x".format(it) }
    }

    fun verifySecret(secret: String, salt: String, expectedHash: String): Boolean {
        if (expectedHash.isBlank()) return false
        return hashSecret(secret, salt) == expectedHash
    }

    fun isBiometricHardwareAvailable(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        val pm = context.packageManager
        return pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT) ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                (pm.hasSystemFeature(PackageManager.FEATURE_FACE) || pm.hasSystemFeature(PackageManager.FEATURE_IRIS)))
    }

    fun triggerBiometricPrompt(
        context: Context,
        title: String,
        subtitle: String,
        cancelLabel: String,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            onFailure("Biometric unlock requires Android 9+")
            return
        }
        try {
            val cancellation = CancellationSignal()
            val prompt = BiometricPrompt.Builder(context)
                .setTitle(title)
                .setSubtitle(subtitle)
                .setNegativeButton(cancelLabel, context.mainExecutor) { _, _ -> }
                .build()
            prompt.authenticate(
                cancellation,
                context.mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        onSuccess()
                    }
                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        if (errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED &&
                            errorCode != BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                        ) {
                            onFailure(errString?.toString() ?: "Authentication error")
                        }
                    }
                }
            )
        } catch (t: Throwable) {
            onFailure(t.message ?: "Biometric unavailable")
        }
    }
}

enum class PasscodeScreenMode {
    UNLOCK,
    SETUP_NEW,
    VERIFY_CURRENT
}

private data class KeypadDigit(val digit: String, val letters: String = "")

private val KEYPAD_ROWS = listOf(
    listOf(KeypadDigit("1", ""), KeypadDigit("2", "ABC"), KeypadDigit("3", "DEF")),
    listOf(KeypadDigit("4", "GHI"), KeypadDigit("5", "JKL"), KeypadDigit("6", "MNO")),
    listOf(KeypadDigit("7", "PQRS"), KeypadDigit("8", "TUV"), KeypadDigit("9", "WXYZ"))
)

/**
 * Full-screen minimalist dark passcode screen inspired by pass.mp4:
 * - Centered circular profile avatar
 * - "Welcome back, [Name]" greeting + "Enter your passcode" subtitle
 * - 4 animated indicator dots with spring shake on wrong entry
 * - Circular matte-dark 3x4 keypad with ABC/DEF sub-labels, biometric icon, and contextual backspace
 * - "Forgot passcode?" offline recovery flow
 */
@Composable
fun AppLockPasscodeScreen(
    mode: PasscodeScreenMode,
    isEnglish: Boolean,
    storedHash: String,
    storedSalt: String,
    biometricEnabled: Boolean,
    recoveryQuestion: String,
    recoveryAnswerHash: String,
    onUnlocked: () -> Unit = {},
    onPasscodeCreated: (passcode: String) -> Unit = {},
    onVerifiedCurrent: () -> Unit = {},
    onRecoveryReset: () -> Unit = {},
    onCancel: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val ownerProfile = remember { DeviceOwnerProfileLoader.load(context) }
    val ownerFirstName = remember(ownerProfile.displayName) {
        ownerProfile.displayName?.trim()?.split(" ")?.firstOrNull()?.takeIf { it.isNotBlank() }
    }
    val ownerInitial = ownerFirstName?.firstOrNull()?.uppercaseChar()?.toString()

    var digits by remember(mode) { mutableStateOf("") }
    var firstEntryForSetup by remember(mode) { mutableStateOf<String?>(null) }
    var errorMessage by remember(mode) { mutableStateOf<String?>(null) }
    var isErrorFlash by remember { mutableStateOf(false) }
    var showRecoveryDialog by remember { mutableStateOf(false) }
    var recoveryAnswerInput by remember { mutableStateOf("") }
    var recoveryError by remember { mutableStateOf<String?>(null) }

    val shakeOffset = remember { Animatable(0f) }

    fun triggerErrorShake(msg: String) {
        errorMessage = msg
        isErrorFlash = true
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        SoundEffectsManager.play(context, AmessagesSound.ERROR_SHAKE)
        scope.launch {
            val pattern = listOf(-18f, 18f, -14f, 14f, -8f, 8f, 0f)
            for (target in pattern) {
                shakeOffset.animateTo(target, animationSpec = tween(42))
            }
            delay(260)
            digits = ""
            isErrorFlash = false
        }
    }

    val biometricReady = mode == PasscodeScreenMode.UNLOCK &&
        biometricEnabled &&
        PasscodeCrypto.isBiometricHardwareAvailable(context)

    LaunchedEffect(biometricReady) {
        if (biometricReady) {
            delay(220)
            PasscodeCrypto.triggerBiometricPrompt(
                context = context,
                title = if (isEnglish) "Unlock Amessages" else "باز کردن قفل Amessages",
                subtitle = if (isEnglish) "Verify with biometrics" else "احراز هویت با اثر انگشت یا چهره",
                cancelLabel = if (isEnglish) "Use Passcode" else "ورود با رمز",
                onSuccess = {
                    SoundEffectsManager.play(context, AmessagesSound.UNLOCK_SUCCESS)
                    onUnlocked()
                },
                onFailure = {}
            )
        }
    }

    fun handleDigitPress(d: String) {
        if (digits.length >= 4 || isErrorFlash) return
        errorMessage = null
        SoundEffectsManager.play(context, AmessagesSound.KEYPAD_TAP)
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val updated = digits + d
        digits = updated

        if (updated.length == 4) {
            scope.launch {
                delay(140)
                when (mode) {
                    PasscodeScreenMode.UNLOCK -> {
                        if (PasscodeCrypto.verifySecret(updated, storedSalt, storedHash)) {
                            SoundEffectsManager.play(context, AmessagesSound.UNLOCK_SUCCESS)
                            onUnlocked()
                        } else {
                            triggerErrorShake(if (isEnglish) "Incorrect passcode" else "رمز عبور اشتباه است")
                        }
                    }
                    PasscodeScreenMode.VERIFY_CURRENT -> {
                        if (PasscodeCrypto.verifySecret(updated, storedSalt, storedHash)) {
                            SoundEffectsManager.play(context, AmessagesSound.UNLOCK_SUCCESS)
                            onVerifiedCurrent()
                        } else {
                            triggerErrorShake(if (isEnglish) "Incorrect current passcode" else "رمز فعلی اشتباه است")
                        }
                    }
                    PasscodeScreenMode.SETUP_NEW -> {
                        if (firstEntryForSetup == null) {
                            firstEntryForSetup = updated
                            digits = ""
                            SoundEffectsManager.play(context, AmessagesSound.TOGGLE_ON)
                        } else if (firstEntryForSetup == updated) {
                            SoundEffectsManager.play(context, AmessagesSound.UNLOCK_SUCCESS)
                            onPasscodeCreated(updated)
                        } else {
                            firstEntryForSetup = null
                            triggerErrorShake(
                                if (isEnglish) "Passcodes didn't match. Try again."
                                else "رمزها مطابقت نداشتند. دوباره وارد کنید."
                            )
                        }
                    }
                }
            }
        }
    }

    val titleText = when (mode) {
        PasscodeScreenMode.UNLOCK -> {
            if (ownerFirstName != null) {
                if (isEnglish) "Welcome back, $ownerFirstName" else "خوش آمدی، $ownerFirstName"
            } else {
                if (isEnglish) "Welcome back" else "خوش آمدی"
            }
        }
        PasscodeScreenMode.SETUP_NEW -> {
            if (firstEntryForSetup == null) {
                if (isEnglish) "Create passcode" else "تنظیم رمز عبور جدید"
            } else {
                if (isEnglish) "Confirm passcode" else "تأیید رمز عبور"
            }
        }
        PasscodeScreenMode.VERIFY_CURRENT -> {
            if (isEnglish) "Verify passcode" else "تأیید رمز فعلی"
        }
    }

    val subtitleText = errorMessage ?: when (mode) {
        PasscodeScreenMode.UNLOCK -> if (isEnglish) "Enter your passcode" else "رمز عبور خود را وارد کنید"
        PasscodeScreenMode.SETUP_NEW -> if (firstEntryForSetup == null) {
            if (isEnglish) "Choose a 4-digit passcode" else "یک رمز ۴ رقمی انتخاب کنید"
        } else {
            if (isEnglish) "Re-enter your 4-digit passcode" else "رمز ۴ رقمی را دوباره وارد کنید"
        }
        PasscodeScreenMode.VERIFY_CURRENT -> if (isEnglish) "Enter current passcode to continue" else "برای ادامه رمز فعلی را وارد کنید"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0E0E10), Color(0xFF121215), Color(0xFF0A0A0C))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        if (onCancel != null) {
            IconButton(
                onClick = {
                    SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                    onCancel()
                },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // TOP SECTION: Avatar, Greeting, Subtitle, 4 Indicator Dots
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 34.dp)
            ) {
                // Circular User Profile Avatar (matching pass.mp4 top center)
                Box(
                    modifier = Modifier
                        .size(74.dp)
                        .clip(CircleShape)
                        .background(
                            if (ownerInitial != null) {
                                Brush.linearGradient(listOf(Color(0xFF3A3A44), Color(0xFF1F1F26)))
                            } else {
                                SolidColor(Color(0xFF202026))
                            }
                        )
                        .border(1.5.dp, Color.White.copy(alpha = 0.14f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (mode == PasscodeScreenMode.UNLOCK && ownerInitial != null) {
                        Text(
                            text = ownerInitial,
                            color = Color.White,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        Icon(
                            imageVector = if (mode == PasscodeScreenMode.UNLOCK) Icons.Rounded.Person else Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))

                Text(
                    text = titleText,
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = subtitleText,
                    color = if (errorMessage != null) Color(0xFFFF6B6B) else Color(0xFF8E8E93),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(26.dp))

                // 4 Circular Passcode Dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
                ) {
                    repeat(4) { idx ->
                        val filled = idx < digits.length
                        val dotScale by animateFloatAsState(
                            targetValue = if (filled) 1.12f else 1.0f,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "dot_scale_$idx"
                        )
                        val fillColor by animateColorAsState(
                            targetValue = when {
                                isErrorFlash -> Color(0xFFFF5A5F)
                                filled -> Color.White
                                else -> Color.Transparent
                            },
                            animationSpec = tween(140),
                            label = "dot_fill_$idx"
                        )
                        val strokeColor by animateColorAsState(
                            targetValue = when {
                                isErrorFlash -> Color(0xFFFF5A5F)
                                filled -> Color.White
                                else -> Color.White.copy(alpha = 0.36f)
                            },
                            animationSpec = tween(140),
                            label = "dot_stroke_$idx"
                        )
                        Box(
                            modifier = Modifier
                                .size(13.dp)
                                .scale(dotScale)
                                .clip(CircleShape)
                                .background(fillColor)
                                .border(1.5.dp, strokeColor, CircleShape)
                        )
                    }
                }
            }

            // MIDDLE SECTION: 3x4 Circular Dark Keypad (matching pass.mp4)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                KEYPAD_ROWS.forEach { rowDigits ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        rowDigits.forEach { item ->
                            PasscodeCircleKey(
                                digit = item.digit,
                                letters = item.letters,
                                onClick = { handleDigitPress(item.digit) }
                            )
                        }
                    }
                }

                // Bottom row: [Biometric]  [0]  [Backspace]
                Row(
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left slot: Biometric icon (matches pass.mp4 bottom-left scan icon)
                    Box(
                        modifier = Modifier.size(74.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (biometricReady) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                        PasscodeCrypto.triggerBiometricPrompt(
                                            context = context,
                                            title = if (isEnglish) "Unlock Amessages" else "باز کردن قفل Amessages",
                                            subtitle = if (isEnglish) "Verify with biometrics" else "احراز هویت با اثر انگشت یا چهره",
                                            cancelLabel = if (isEnglish) "Use Passcode" else "ورود با رمز",
                                            onSuccess = {
                                                SoundEffectsManager.play(context, AmessagesSound.UNLOCK_SUCCESS)
                                                onUnlocked()
                                            },
                                            onFailure = { msg -> errorMessage = msg }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CenterFocusWeak,
                                    contentDescription = "Biometric",
                                    tint = Color.White.copy(alpha = 0.88f),
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }

                    // Center slot: 0
                    PasscodeCircleKey(
                        digit = "0",
                        letters = "",
                        onClick = { handleDigitPress("0") }
                    )

                    // Right slot: Backspace (fades in only when digits entered, just like pass.mp4 00:04)
                    Box(
                        modifier = Modifier.size(74.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = digits.isNotEmpty(),
                            enter = fadeIn(tween(140)),
                            exit = fadeOut(tween(140))
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                        digits = digits.dropLast(1)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Backspace,
                                    contentDescription = "Backspace",
                                    tint = Color.White.copy(alpha = 0.90f),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }
            }

            // BOTTOM SECTION: Forgot passcode?
            Box(
                modifier = Modifier
                    .height(40.dp)
                    .padding(bottom = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                if (mode == PasscodeScreenMode.UNLOCK) {
                    Text(
                        text = if (isEnglish) "Forgot passcode?" else "رمز عبور را فراموش کردید؟",
                        color = Color(0xFF9A9AA2),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                SoundEffectsManager.play(context, AmessagesSound.TAP_SOFT)
                                recoveryAnswerInput = ""
                                recoveryError = null
                                showRecoveryDialog = true
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }

    if (showRecoveryDialog) {
        val hasRecovery = recoveryQuestion.isNotBlank() && recoveryAnswerHash.isNotBlank()
        AlertDialog(
            onDismissRequest = { showRecoveryDialog = false },
            containerColor = Color(0xFF1A1A1F),
            titleContentColor = Color.White,
            textContentColor = Color(0xFFD0D0D6),
            title = {
                Text(
                    text = if (isEnglish) "Recover Passcode" else "بازیابی رمز عبور",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (hasRecovery) {
                        Text(
                            text = recoveryQuestion,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        OutlinedTextField(
                            value = recoveryAnswerInput,
                            onValueChange = {
                                recoveryAnswerInput = it
                                recoveryError = null
                            },
                            singleLine = true,
                            placeholder = {
                                Text(if (isEnglish) "Your recovery answer" else "پاسخ امنیتی شما")
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color(0xFF818CF8),
                                unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
                            )
                        )
                        if (recoveryError != null) {
                            Text(recoveryError!!, color = Color(0xFFFF6B6B), fontSize = 12.sp)
                        }
                    } else if (biometricReady) {
                        Text(
                            text = if (isEnglish)
                                "No recovery question was set, but you can verify with your device biometrics to disable the passcode."
                            else
                                "سوال امنیتی تنظیم نشده است، اما می‌توانید با اثر انگشت یا چهره گوشی رمز را غیرفعال کنید.",
                            fontSize = 13.5.sp
                        )
                    } else {
                        Text(
                            text = if (isEnglish)
                                "No recovery question is configured. You can set a recovery question in Settings → App Lock for future offline recovery."
                            else
                                "سوال امنیتی تنظیم نشده است. برای بازیابی آفلاین در آینده، از بخش تنظیمات ← قفل برنامه یک سوال امنیتی ثبت کنید.",
                            fontSize = 13.5.sp
                        )
                    }
                }
            },
            confirmButton = {
                if (hasRecovery) {
                    Button(
                        onClick = {
                            if (PasscodeCrypto.verifySecret(recoveryAnswerInput, storedSalt, recoveryAnswerHash)) {
                                SoundEffectsManager.play(context, AmessagesSound.UNLOCK_SUCCESS)
                                showRecoveryDialog = false
                                onRecoveryReset()
                            } else {
                                SoundEffectsManager.play(context, AmessagesSound.ERROR_SHAKE)
                                recoveryError = if (isEnglish) "Incorrect answer" else "پاسخ اشتباه است"
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6366F1))
                    ) {
                        Text(if (isEnglish) "Reset Lock" else "حذف قفل")
                    }
                } else if (biometricReady) {
                    Button(
                        onClick = {
                            PasscodeCrypto.triggerBiometricPrompt(
                                context = context,
                                title = if (isEnglish) "Reset App Lock" else "حذف قفل برنامه",
                                subtitle = if (isEnglish) "Verify identity" else "تأیید هویت",
                                cancelLabel = if (isEnglish) "Cancel" else "انصراف",
                                onSuccess = {
                                    SoundEffectsManager.play(context, AmessagesSound.UNLOCK_SUCCESS)
                                    showRecoveryDialog = false
                                    onRecoveryReset()
                                },
                                onFailure = {}
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6366F1))
                    ) {
                        Icon(Icons.Rounded.Fingerprint, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isEnglish) "Verify" else "تأیید")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showRecoveryDialog = false }) {
                    Text(if (isEnglish) "Close" else "بستن", color = Color(0xFFA0A0A8))
                }
            }
        )
    }
}

@Composable
private fun PasscodeCircleKey(
    digit: String,
    letters: String,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1.0f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "key_scale_$digit"
    )
    val bgColor by animateColorAsState(
        targetValue = if (pressed) Color(0xFF33333A) else Color(0xFF1D1D21),
        animationSpec = tween(100),
        label = "key_bg_$digit"
    )

    Surface(
        modifier = Modifier
            .size(74.dp)
            .scale(scale)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(0.6.dp, Color.White.copy(alpha = if (pressed) 0.16f else 0.05f))
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = digit,
                color = Color.White,
                fontSize = 27.sp,
                fontWeight = FontWeight.Normal,
                lineHeight = 29.sp
            )
            if (letters.isNotEmpty()) {
                Text(
                    text = letters,
                    color = Color(0xFF9A9AA2),
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.2.sp
                )
            }
        }
    }
}
