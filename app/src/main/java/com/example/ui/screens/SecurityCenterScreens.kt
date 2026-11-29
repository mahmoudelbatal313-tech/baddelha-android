package com.example.ui.screens

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.security.BiometricHardwareStatus
import com.example.security.EgyptianPhoneValidator
import com.example.ui.SecurityViewModel
import com.example.ui.components.BaddelhaIconBadge
import com.example.ui.components.BaddelhaTopAppBar
import com.example.ui.components.QrCodeGenerator
import com.example.ui.theme.BaddelhaAccentContainer
import com.example.ui.theme.BaddelhaOnAccent
import com.example.ui.theme.BaddelhaPrimary
import com.example.ui.theme.BaddelhaPrimaryContainer
import com.example.ui.theme.BaddelhaWhite
import com.example.ui.theme.DonationBackground
import com.example.ui.theme.DonationOnContainer
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Screen 7: مركز الأمان (Security Center Hub)
 */
@Composable
fun SecurityCenterHubScreen(
    securityViewModel: SecurityViewModel,
    isArabic: Boolean,
    onBack: () -> Unit,
    onOpenVerifyEmail: () -> Unit,
    onOpenVerifyPhone: () -> Unit,
    onOpenBiometrics: () -> Unit,
    onOpenTwoFactor: () -> Unit,
    onOpenConnectedDevices: () -> Unit,
    onOpenActivityLog: () -> Unit,
    onOpenChangePassword: () -> Unit,
    onOpenChangeContact: () -> Unit = {},
    onOpenLogoutAll: () -> Unit,
    onOpenDeleteAccount: () -> Unit,
    onOpenSafetyTips: () -> Unit
) {
    val userPrivate by securityViewModel.userPrivate.collectAsStateWithLifecycle()
    val settings by securityViewModel.securitySettings.collectAsStateWithLifecycle()
    val bioEnabled by securityViewModel.biometricEnabledLocal.collectAsStateWithLifecycle()
    val mfaFactors by securityViewModel.enrolledMfaFactors.collectAsStateWithLifecycle()
    val sessions by securityViewModel.activeSessions.collectAsStateWithLifecycle()
    val devices by securityViewModel.trustedDevices.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        securityViewModel.refreshBiometricStatus()
    }

    val emailVerified = userPrivate?.emailVerified == true
    val hasContactPhone = EgyptianPhoneValidator.normalizeToE164(userPrivate?.phoneE164.orEmpty()) != null
    val activeSessionsCount = sessions.count { it.status == "ACTIVE" }.coerceAtLeast(devices.count { it.status == "ACTIVE" })

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("security_center_hub_screen")
    ) {
        BaddelhaTopAppBar(
            title = if (isArabic) "مركز الأمان" else "Security Center",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Security Posture Summary Card
            item {
                val allVerified = emailVerified
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = if (allVerified) DonationBackground else BaddelhaAccentContainer),
                    border = BorderStroke(1.dp, if (allVerified) BaddelhaPrimary.copy(alpha = 0.25f) else StatusWarning.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(
                                imageVector = if (allVerified) Icons.Rounded.VerifiedUser else Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = if (allVerified) BaddelhaPrimary else StatusWarning,
                                modifier = Modifier.size(30.dp)
                            )
                            Column {
                                Text(
                                    text = if (allVerified) {
                                        if (isArabic) "حسابك موثّق ومؤمّن" else "Account Verified & Protected"
                                    } else {
                                        if (isArabic) "أكمل توثيق حسابك للتعامل في السوق" else "Complete Verification to Transact"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (allVerified) DonationOnContainer else BaddelhaOnAccent,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isArabic) {
                                        "تأكيد البريد الإلكتروني مطلوب للتعامل، ورقم التواصل مطلوب لنشر الإعلانات دون توثيق الهاتف."
                                    } else {
                                        "Verified email is required for transactions; a contact number is required to publish listings."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            VerificationBadgeChip(
                                label = if (isArabic) "البريد الإلكتروني" else "Email",
                                verified = emailVerified,
                                onClick = onOpenVerifyEmail,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("security_verify_email_chip")
                            )
                            VerificationBadgeChip(
                                label = if (isArabic) "رقم التواصل (مسجل فقط)" else "Contact phone (saved only)",
                                verified = hasContactPhone,
                                onClick = onOpenVerifyPhone,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("security_verify_phone_chip")
                            )
                        }
                    }
                }
            }

            // Authentication & Protection Controls
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column {
                        SecurityMenuRow(
                            icon = Icons.Rounded.Email,
                            title = if (isArabic) "تأكيد البريد الإلكتروني" else "Email Verification (OTP)",
                            subtitle = if (emailVerified) (if (isArabic) "موثّق" else "Verified") else (if (isArabic) "غير مؤكد — اضغط للتأكيد" else "Unverified — tap to verify"),
                            statusColor = if (emailVerified) StatusSuccess else StatusWarning,
                            onClick = onOpenVerifyEmail,
                            testTag = "sec_row_email_otp"
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SecurityMenuRow(
                            icon = Icons.Rounded.PhoneAndroid,
                            title = if (isArabic) "رقم التواصل" else "Contact phone",
                            subtitle = if (hasContactPhone) (if (isArabic) "مسجل للتواصل" else "Saved for contact") else (if (isArabic) "أضف رقم التواصل" else "Add contact number"),
                            statusColor = if (hasContactPhone) StatusSuccess else StatusWarning,
                            onClick = onOpenVerifyPhone,
                            testTag = "sec_row_phone_verify"
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SecurityMenuRow(
                            icon = Icons.Rounded.Fingerprint,
                            title = if (isArabic) "تفعيل البصمة" else "Biometric Unlock",
                            subtitle = if (bioEnabled) (if (isArabic) "مفعّلة على هذا الجهاز" else "Enabled on this device") else (if (isArabic) "غير مفعّلة" else "Disabled"),
                            statusColor = if (bioEnabled) StatusSuccess else BaddelhaPrimary,
                            onClick = onOpenBiometrics,
                            testTag = "sec_row_biometrics"
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SecurityMenuRow(
                            icon = Icons.Rounded.Security,
                            title = if (isArabic) "التحقق بخطوتين" else "Two-Factor Authentication (MFA)",
                            subtitle = if (mfaFactors.isNotEmpty() || settings?.mfaEnrolled == true) {
                                if (isArabic) "مفعّل (${mfaFactors.size} وسيلة)" else "Enabled (${mfaFactors.size} factor)"
                            } else {
                                if (isArabic) "مُوصى به · إجباري للمشرفين" else "Recommended · Required for admins"
                            },
                            statusColor = if (mfaFactors.isNotEmpty()) StatusSuccess else BaddelhaPrimary,
                            onClick = onOpenTwoFactor,
                            testTag = "sec_row_mfa"
                        )
                    }
                }
            }

            // Sessions, Devices & Activity
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column {
                        SecurityMenuRow(
                            icon = Icons.Rounded.Devices,
                            title = if (isArabic) "الأجهزة المتصلة" else "Connected Devices",
                            subtitle = if (isArabic) "$activeSessionsCount جهاز نشط" else "$activeSessionsCount active device(s)",
                            onClick = onOpenConnectedDevices,
                            testTag = "sec_row_devices"
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SecurityMenuRow(
                            icon = Icons.Rounded.History,
                            title = if (isArabic) "سجل النشاط الأمني" else "Security Activity Log",
                            subtitle = if (isArabic) "تسجيلات الدخول، التنبيهات والتغييرات الأمنية" else "Logins, new device alerts & security events",
                            onClick = onOpenActivityLog,
                            testTag = "sec_row_activity_log"
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SecurityMenuRow(
                            icon = Icons.Rounded.Key,
                            title = if (isArabic) "تغيير كلمة المرور" else "Change Password",
                            subtitle = if (isArabic) "يتطلب إعادة تأكيد كلمة المرور الحالية" else "Requires fresh reauthentication",
                            onClick = onOpenChangePassword,
                            testTag = "sec_row_change_password"
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SecurityMenuRow(
                            icon = Icons.Rounded.ManageAccounts,
                            title = if (isArabic) "تغيير البريد الإلكتروني أو رقم الهاتف" else "Change Email or Phone",
                            subtitle = if (isArabic) "مع إعادة التحقق وإشعار القناة السابقة" else "With reauthentication & channel verification",
                            onClick = onOpenChangeContact,
                            testTag = "sec_row_change_contact"
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SecurityMenuRow(
                            icon = Icons.Rounded.Shield,
                            title = if (isArabic) "إرشادات التبادل الآمن" else "Marketplace Safety Tips",
                            subtitle = if (isArabic) "نصائح التسليم الآمن في الأماكن العامة" else "Safe public meetup guidance",
                            onClick = onOpenSafetyTips,
                            testTag = "sec_row_safety_tips"
                        )
                    }
                }
            }

            // Alerts Toggle
            item {
                val newDevAlerts = settings?.newDeviceAlerts ?: true
                val loginNotifs = settings?.loginNotifications ?: true
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(if (isArabic) "تنبيه عند تسجيل الدخول من جهاز جديد" else "New device login alerts", style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = newDevAlerts,
                                onCheckedChange = { securityViewModel.toggleSecurityAlerts(it, loginNotifs) }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(if (isArabic) "إشعارات البريد عند تغييرات الأمان" else "Email alerts on security changes", style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = loginNotifs,
                                onCheckedChange = { securityViewModel.toggleSecurityAlerts(newDevAlerts, it) }
                            )
                        }
                    }
                }
            }

            // Destructive / Global Actions
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column {
                        SecurityMenuRow(
                            icon = Icons.AutoMirrored.Rounded.Logout,
                            title = if (isArabic) "تسجيل الخروج من جميع الأجهزة" else "Log Out From All Devices",
                            subtitle = if (isArabic) "إلغاء جميع رموز الجلسات وإيقاف البصمة" else "Revoke all refresh tokens globally",
                            statusColor = StatusWarning,
                            onClick = onOpenLogoutAll,
                            testTag = "sec_row_logout_all"
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SecurityMenuRow(
                            icon = Icons.Rounded.DeleteForever,
                            title = if (isArabic) "حذف الحساب" else "Delete Account",
                            subtitle = if (isArabic) "حذف دائم للحساب بعد إعادة تأكيد الهوية" else "Permanent deletion after reauthentication",
                            statusColor = StatusDanger,
                            onClick = onOpenDeleteAccount,
                            testTag = "sec_row_delete_account"
                        )
                    }
                }
            }
        }
    }
}

/**
 * Screen 8: تفعيل البصمة (Real AndroidX BiometricPrompt + Android Keystore AES-GCM)
 */
@Composable
fun BiometricSettingsScreen(
    securityViewModel: SecurityViewModel,
    isArabic: Boolean,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val hwStatus by securityViewModel.biometricHardwareStatus.collectAsStateWithLifecycle()
    val bioEnabled by securityViewModel.biometricEnabledLocal.collectAsStateWithLifecycle()
    val isLoading by securityViewModel.isLoading.collectAsStateWithLifecycle()
    val errorMessage by securityViewModel.errorMessage.collectAsStateWithLifecycle()
    val successMessage by securityViewModel.successMessage.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        securityViewModel.refreshBiometricStatus()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("biometric_settings_screen")
    ) {
        BaddelhaTopAppBar(
            title = if (isArabic) "تفعيل البصمة" else "Biometric Unlock",
            onBack = onBack
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = BaddelhaPrimary, modifier = Modifier.size(64.dp))
                    Text(
                        text = if (isArabic) "الدخول السريع الآمن عبر Android Keystore" else "Hardware-Backed Biometric Unlock",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isArabic) {
                            "• يستخدم نافذة البصمة الرسمية لنظام أندرويد (BIOMETRIC_STRONG + CryptoObject).\n• لا يتم تخزين صورة البصمة أو كلمة المرور أبداً.\n• يرتبط المفتاح بحسابك الحالي ويُبطل تلقائياً عند تسجيل الخروج أو تغيير بصمات الجهاز."
                        } else {
                            "• Uses official Android BiometricPrompt (BIOMETRIC_STRONG + CryptoObject).\n• Never stores biometric data or plaintext passwords.\n• Bound to current UID and invalidated automatically on logout or biometric enrollment change."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FeedbackBanner(errorMessage = errorMessage, successMessage = successMessage)

                    val statusText = when (hwStatus) {
                        BiometricHardwareStatus.AVAILABLE -> if (isArabic) "مستشعر البصمة القوي متاح وجاهز" else "Strong biometric hardware ready"
                        BiometricHardwareStatus.NOT_ENROLLED -> if (isArabic) "لم يتم تسجيل بصمة في إعدادات أندرويد بعد" else "No biometrics enrolled in Android settings"
                        BiometricHardwareStatus.NO_HARDWARE -> if (isArabic) "هذا الجهاز لا يحتوي على مستشعر بصمة مدعوم" else "No supported biometric hardware on this device"
                        else -> if (isArabic) "البصمة غير متاحة حالياً على الجهاز" else "Biometric authentication currently unavailable"
                    }

                    Surface(
                        color = if (hwStatus == BiometricHardwareStatus.AVAILABLE) DonationBackground else BaddelhaAccentContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (hwStatus == BiometricHardwareStatus.AVAILABLE) DonationOnContainer else BaddelhaOnAccent,
                            modifier = Modifier.padding(12.dp)
                        )
                    }

                    if (!bioEnabled) {
                        Button(
                            onClick = {
                                if (activity != null) {
                                    securityViewModel.enableBiometrics(activity, isArabic)
                                }
                            },
                            enabled = hwStatus == BiometricHardwareStatus.AVAILABLE && !isLoading,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("enable_biometrics_button")
                        ) {
                            if (isLoading) CircularProgressIndicator(Modifier.size(20.dp), color = BaddelhaWhite, strokeWidth = 2.dp)
                            else Text(if (isArabic) "تفعيل البصمة لهذا الجهاز" else "Enable Biometrics on This Device", color = BaddelhaWhite)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { securityViewModel.disableBiometrics(isArabic) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("disable_biometrics_button")
                        ) {
                            Text(if (isArabic) "إيقاف البصمة ومسح المفتاح المحلي" else "Disable Biometrics & Wipe Key", color = StatusDanger)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Screen 9: التحقق بخطوتين (Identity Platform MFA - TOTP Authenticator + Enrolled Factors)
 */
@Composable
fun TwoFactorAuthScreen(
    securityViewModel: SecurityViewModel,
    isArabic: Boolean,
    onBack: () -> Unit
) {
    val enrolledFactors by securityViewModel.enrolledMfaFactors.collectAsStateWithLifecycle()
    val pendingSecret by securityViewModel.pendingTotpSecret.collectAsStateWithLifecycle()
    val pendingQrUri by securityViewModel.pendingTotpQrUri.collectAsStateWithLifecycle()
    val smsMfaVerId by securityViewModel.smsMfaVerificationId.collectAsStateWithLifecycle()
    val userPrivate by securityViewModel.userPrivate.collectAsStateWithLifecycle()
    val isLoading by securityViewModel.isLoading.collectAsStateWithLifecycle()
    val errorMessage by securityViewModel.errorMessage.collectAsStateWithLifecycle()
    val successMessage by securityViewModel.successMessage.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var totpCode by remember { mutableStateOf("") }
    var smsPhoneInput by remember(userPrivate) { mutableStateOf(userPrivate?.phoneE164.orEmpty()) }
    var smsMfaCode by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("two_factor_auth_screen")
    ) {
        BaddelhaTopAppBar(
            title = if (isArabic) "التحقق بخطوتين" else "Two-Factor Authentication",
            onBack = onBack
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (userPrivate?.adminMfaRequired == true || userPrivate?.isAdmin == true) {
                Surface(color = BaddelhaAccentContainer, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (isArabic) "حساب مشرف: التحقق بخطوتين إلزامي لحماية صلاحيات الإدارة." else "Admin account: 2FA is mandatory for admin privileges.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BaddelhaOnAccent,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            FeedbackBanner(errorMessage = errorMessage, successMessage = successMessage)

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isArabic) "وسائل التحقق المفعّلة" else "Enrolled 2FA Factors",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    if (enrolledFactors.isEmpty()) {
                        Text(
                            text = if (isArabic) "لم يتم تفعيل أي وسيلة تحقق بخطوتين بعد." else "No second factor enrolled yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        enrolledFactors.forEach { factor ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(factor.displayName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                    Text(factor.factorId, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                OutlinedButton(onClick = { securityViewModel.removeMfaFactor(factor.uid) }) {
                                    Text(if (isArabic) "إزالة" else "Remove", color = StatusDanger)
                                }
                            }
                        }
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isArabic) "إضافة تطبيق المصادقة (TOTP)" else "Enroll Authenticator App (TOTP)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isArabic) {
                            "استخدم Google Authenticator أو Authy لتوليد رموز تحقق مؤقتة عبر Firebase Identity Platform MFA."
                        } else {
                            "Use Google Authenticator or Authy to generate time-based one-time codes via Firebase Identity Platform MFA."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    val activeTotpSecret = pendingSecret
                    if (activeTotpSecret == null) {
                        Button(
                            onClick = { securityViewModel.startTotpMfaSetup() },
                            enabled = !isLoading,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("mfa_start_totp_button")
                        ) {
                            if (isLoading) CircularProgressIndicator(Modifier.size(20.dp), color = BaddelhaWhite, strokeWidth = 2.dp)
                            else Text(if (isArabic) "إنشاء مفتاح المصادقة الآن" else "Generate TOTP Secret", color = BaddelhaWhite)
                        }
                    } else {
                        val keyText = activeTotpSecret.sharedSecretKey
                        val qrBitmap = remember(pendingQrUri) {
                            pendingQrUri?.let { QrCodeGenerator.generateQrBitmap(it, 420) }
                        }
                        if (qrBitmap != null) {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    color = BaddelhaWhite,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, BaddelhaPrimary.copy(alpha = 0.25f))
                                ) {
                                    Image(
                                        bitmap = qrBitmap.asImageBitmap(),
                                        contentDescription = if (isArabic) "رمز QR لتطبيق المصادقة" else "Authenticator QR Code",
                                        modifier = Modifier
                                            .size(196.dp)
                                            .padding(10.dp)
                                            .testTag("mfa_totp_qr_image")
                                    )
                                }
                            }
                        }
                        Surface(color = BaddelhaPrimaryContainer.copy(alpha = 0.5f), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(if (isArabic) "مفتاح الإعداد اليدوي:" else "Setup Secret Key:", style = MaterialTheme.typography.labelSmall)
                                    Text(keyText, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                }
                                IconButton(onClick = { clipboard.setText(AnnotatedString(keyText)) }) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy key")
                                }
                            }
                        }
                        OutlinedTextField(
                            value = totpCode,
                            onValueChange = { totpCode = EgyptianPhoneValidator.extractSixDigitOtp(it) },
                            label = { Text(if (isArabic) "أدخل الرمز المكون من 6 أرقام من التطبيق" else "Enter 6-digit code from app") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("mfa_totp_code_input")
                        )
                        Button(
                            onClick = { securityViewModel.finalizeTotpMfaSetup(totpCode) },
                            enabled = totpCode.length == 6 && !isLoading,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("mfa_finalize_totp_button")
                        ) {
                            Text(if (isArabic) "تفعيل التحقق بخطوتين" else "Activate 2FA", color = BaddelhaWhite)
                        }
                    }
                }
            }

        }
    }
}

/**
 * Screen 10: الأجهزة المتصلة (Privacy-preserving device registry & remote server-enforced revocation)
 */
@Composable
fun ConnectedDevicesScreen(
    securityViewModel: SecurityViewModel,
    isArabic: Boolean,
    onBack: () -> Unit
) {
    val devices by securityViewModel.trustedDevices.collectAsStateWithLifecycle()
    val sessions by securityViewModel.activeSessions.collectAsStateWithLifecycle()
    val currentDeviceId by securityViewModel.currentDeviceId.collectAsStateWithLifecycle()
    val isLoading by securityViewModel.isLoading.collectAsStateWithLifecycle()
    val errorMessage by securityViewModel.errorMessage.collectAsStateWithLifecycle()
    val successMessage by securityViewModel.successMessage.collectAsStateWithLifecycle()
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy · HH:mm", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("connected_devices_screen")
    ) {
        BaddelhaTopAppBar(
            title = if (isArabic) "الأجهزة المتصلة" else "Connected Devices",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                FeedbackBanner(errorMessage = errorMessage, successMessage = successMessage)
                Text(
                    text = if (isArabic) {
                        "تُعرَّف أجهزتك بمعرّف تثبيت عشوائي آمن لحماية خصوصيتك (بدون استخدام IMEI). يمكنك إنهاء أي جلسة عن بُعد فوراً من الخادم."
                    } else {
                        "Devices use a privacy-preserving random installation UUID (never IMEI). Revoking a session is enforced server-side."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (sessions.isNotEmpty()) {
                items(sessions, key = { it.id }) { session ->
                    val isCurrent = session.deviceId == currentDeviceId
                    val isActive = session.status == "ACTIVE"
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, if (isCurrent) BaddelhaPrimary.copy(alpha = 0.45f) else Color.Transparent)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = session.deviceName.ifBlank { "Android Device" },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    color = if (isActive) DonationBackground else StatusDanger.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = when {
                                            isCurrent && isActive -> if (isArabic) "هذا الجهاز" else "This Device"
                                            isActive -> if (isArabic) "نشط" else "Active"
                                            else -> if (isArabic) "منتهي" else "Revoked"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isActive) StatusSuccess else StatusDanger,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${session.androidVersion} · ${session.approximateRegion}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val lastActive = session.lastActiveAt?.toDate()?.let { dateFmt.format(it) } ?: "—"
                            Text(
                                text = if (isArabic) "آخر نشاط: $lastActive" else "Last active: $lastActive",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (isActive && !isCurrent) {
                                OutlinedButton(
                                    onClick = { securityViewModel.revokeRemoteSession(session.id, session.deviceId) },
                                    enabled = !isLoading,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("revoke_session_${session.id}")
                                ) {
                                    Text(if (isArabic) "إنهاء الجلسة عن بُعد" else "Revoke Session Remotely", color = StatusDanger)
                                }
                            }
                        }
                    }
                }
            } else if (devices.isNotEmpty()) {
                items(devices, key = { it.id }) { dev ->
                    val isCurrent = dev.deviceId == currentDeviceId
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = dev.deviceModel.ifBlank { dev.deviceName } + if (isCurrent) (if (isArabic) " (هذا الجهاز)" else " (This Device)") else "",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text("${dev.androidVersion} · ${dev.approximateRegion}", style = MaterialTheme.typography.bodySmall)
                            val seen = dev.lastActiveAt?.toDate()?.let { dateFmt.format(it) } ?: dateFmt.format(Date())
                            Text(if (isArabic) "آخر نشاط: $seen" else "Last active: $seen", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            } else {
                item {
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Text(
                            text = if (isArabic) "جهازك الحالي هو الجهاز الوحيد المتصل بحسابك." else "This device is currently the only connected session.",
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VerificationBadgeChip(
    label: String,
    verified: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (verified) StatusSuccess.copy(alpha = 0.5f) else StatusWarning.copy(alpha = 0.5f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = if (verified) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                contentDescription = null,
                tint = if (verified) StatusSuccess else StatusWarning,
                modifier = Modifier.size(16.dp)
            )
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        }
    }
}

@Composable
private fun SecurityMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    statusColor: Color = BaddelhaPrimary,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BaddelhaIconBadge(
                icon = icon,
                tint = statusColor,
                size = 38.dp,
                iconSize = 20.dp,
                cornerRadius = 12.dp
            )
            Column {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
