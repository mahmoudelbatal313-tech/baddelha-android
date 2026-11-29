package com.example.ui.screens

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.security.EgyptianPhoneValidator
import com.example.ui.SecurityViewModel
import com.example.ui.components.BaddelhaTopAppBar
import com.example.ui.theme.BaddelhaAccentContainer
import com.example.ui.theme.BaddelhaPrimary
import com.example.ui.theme.BaddelhaWhite
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Screen 11: سجل النشاط الأمني (Real-time server-appended security_events feed)
 */
@Composable
fun SecurityActivityLogScreen(
    securityViewModel: SecurityViewModel,
    isArabic: Boolean,
    onBack: () -> Unit
) {
    val events by securityViewModel.securityEvents.collectAsStateWithLifecycle()
    val dateFmt = remember(isArabic) {
        SimpleDateFormat("dd MMM yyyy · HH:mm", if (isArabic) Locale.forLanguageTag("ar-EG") else Locale.US)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("security_activity_log_screen")
    ) {
        BaddelhaTopAppBar(
            title = if (isArabic) "سجل النشاط الأمني" else "Security Activity Log",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (events.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Security, contentDescription = null, tint = BaddelhaPrimary, modifier = Modifier.size(40.dp))
                            Text(
                                text = if (isArabic) "لا توجد أحداث أمنية مسجّلة بعد." else "No security events recorded yet.",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isArabic) {
                                    "تُوثّق جميع عمليات تسجيل الدخول وتأكيد الهوية وإنهاء الجلسات تلقائياً من الخادم."
                                } else {
                                    "Logins, verifications, password updates, and revocations are recorded server-side automatically."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(events, key = { it.id }) { ev ->
                    val severityColor = when (ev.severity.uppercase()) {
                        "CRITICAL" -> StatusDanger
                        "WARNING" -> StatusWarning
                        else -> BaddelhaPrimary
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, severityColor.copy(alpha = 0.25f))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = if (ev.severity == "INFO") Icons.Rounded.Info else Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = severityColor,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = if (isArabic) ev.titleAr.ifBlank { ev.eventType } else ev.titleEn.ifBlank { ev.eventType },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isArabic) ev.detailsAr else ev.detailsEn,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val ts = ev.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "—"
                                Text(
                                    text = "$ts · ${ev.approximateRegion}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Screen 12: تغيير كلمة المرور (Fresh reauthentication + 12+ char strong password + email notification)
 */
@Composable
fun ChangePasswordScreen(
    securityViewModel: SecurityViewModel,
    isArabic: Boolean,
    onBack: () -> Unit
) {
    val isLoading by securityViewModel.isLoading.collectAsStateWithLifecycle()
    val errorMessage by securityViewModel.errorMessage.collectAsStateWithLifecycle()
    val successMessage by securityViewModel.successMessage.collectAsStateWithLifecycle()

    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPasswords by remember { mutableStateOf(false) }
    var revokeOthers by remember { mutableStateOf(true) }

    val pwEval = remember(newPassword) { EgyptianPhoneValidator.evaluatePassword(newPassword) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("change_password_screen")
    ) {
        BaddelhaTopAppBar(
            title = if (isArabic) "تغيير كلمة المرور" else "Change Password",
            onBack = onBack
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FeedbackBanner(errorMessage = errorMessage, successMessage = successMessage)

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (isArabic) "يتطلب تحديث كلمة المرور إعادة تأكيد كلمة مرورك الحالية أولاً، وسيتم إرسال تنبيه إلى بريدك الإلكتروني." else "Requires fresh reauthentication with your current password. An email notification will be sent.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    PasswordField(
                        value = currentPassword,
                        onValueChange = { currentPassword = it },
                        label = if (isArabic) "كلمة المرور الحالية" else "Current Password",
                        visible = showPasswords,
                        onToggleVisible = { showPasswords = !showPasswords },
                        testTag = "change_pw_current_input"
                    )
                    PasswordField(
                        value = newPassword,
                        onValueChange = { newPassword = it },
                        label = if (isArabic) "كلمة المرور الجديدة (12 حرفاً على الأقل)" else "New Password (min 12 chars)",
                        visible = showPasswords,
                        onToggleVisible = { showPasswords = !showPasswords },
                        testTag = "change_pw_new_input"
                    )
                    if (newPassword.isNotEmpty()) {
                        LinearProgressIndicator(
                            progress = { pwEval.score / 4f },
                            color = if (pwEval.isValid) StatusSuccess else StatusWarning,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                        )
                    }
                    PasswordField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it },
                        label = if (isArabic) "تأكيد كلمة المرور الجديدة" else "Confirm New Password",
                        visible = showPasswords,
                        onToggleVisible = { showPasswords = !showPasswords },
                        testTag = "change_pw_confirm_input"
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = revokeOthers, onCheckedChange = { revokeOthers = it })
                        Text(
                            text = if (isArabic) "إنهاء جميع الجلسات الأخرى بعد التغيير" else "Revoke all other active sessions",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Button(
                        onClick = {
                            securityViewModel.changePassword(
                                currentPassword = currentPassword,
                                newPassword = newPassword,
                                confirmPassword = confirmPassword,
                                revokeOthers = revokeOthers,
                                isArabic = isArabic,
                                onChanged = {
                                    currentPassword = ""
                                    newPassword = ""
                                    confirmPassword = ""
                                }
                            )
                        },
                        enabled = !isLoading,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("change_pw_submit_button")
                    ) {
                        if (isLoading) CircularProgressIndicator(Modifier.size(20.dp), color = BaddelhaWhite, strokeWidth = 2.dp)
                        else Text(if (isArabic) "تحديث كلمة المرور" else "Update Password", color = BaddelhaWhite)
                    }
                }
            }
        }
    }
}

/**
 * Screen 13: تسجيل الخروج من جميع الأجهزة (Global Firebase refresh token revocation + Keystore wipe)
 */
@Composable
fun LogoutAllDevicesScreen(
    securityViewModel: SecurityViewModel,
    isArabic: Boolean,
    onBack: () -> Unit,
    onSignedOut: () -> Unit
) {
    val isLoading by securityViewModel.isLoading.collectAsStateWithLifecycle()
    val errorMessage by securityViewModel.errorMessage.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("logout_all_devices_screen")
    ) {
        BaddelhaTopAppBar(
            title = if (isArabic) "تسجيل الخروج من جميع الأجهزة" else "Log Out From All Devices",
            onBack = onBack
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            FeedbackBanner(errorMessage = errorMessage, successMessage = null)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(56.dp))
                    Text(
                        text = if (isArabic) "إلغاء جميع الجلسات فوراً" else "Revoke All Sessions Immediately",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isArabic) {
                            "سيقوم هذا الإجراء بإلغاء جميع رموز الجلسات (Firebase Refresh Tokens) على كل أجهزتك المتصلة، ومسح مفتاح البصمة المحلي، وتوجيهك لتسجيل الدخول مجدداً."
                        } else {
                            "This revokes all Firebase refresh tokens across all connected devices, wipes the local biometric Keystore key, and signs you out."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = { securityViewModel.logoutAllDevices(onSignedOut) },
                        enabled = !isLoading,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StatusDanger),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("confirm_logout_all_button")
                    ) {
                        if (isLoading) CircularProgressIndicator(Modifier.size(20.dp), color = BaddelhaWhite, strokeWidth = 2.dp)
                        else Text(if (isArabic) "تأكيد الخروج من جميع الأجهزة" else "Confirm Global Sign Out", color = BaddelhaWhite)
                    }
                }
            }
        }
    }
}

/**
 * Screen 14: حذف الحساب (Requires fresh reauthentication + wipes local Keystore keys)
 */
@Composable
fun DeleteAccountSecurityScreen(
    securityViewModel: SecurityViewModel,
    isArabic: Boolean,
    onBack: () -> Unit,
    onAccountDeleted: () -> Unit
) {
    val isLoading by securityViewModel.isLoading.collectAsStateWithLifecycle()
    val errorMessage by securityViewModel.errorMessage.collectAsStateWithLifecycle()
    var password by remember { mutableStateOf("") }
    var showPw by remember { mutableStateOf(false) }
    var confirmedIrreversible by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("delete_account_security_screen")
    ) {
        BaddelhaTopAppBar(
            title = if (isArabic) "حذف الحساب" else "Delete Account",
            onBack = onBack
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            FeedbackBanner(errorMessage = errorMessage, successMessage = null)

            Surface(
                color = StatusDanger.copy(alpha = 0.1f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = StatusDanger)
                    Text(
                        text = if (isArabic) {
                            "تحذير: حذف الحساب إجراء نهائي لا يمكن التراجع عنه. سيتم إلغاء جميع جلساتك ومسح مفتاح البصمة وإزالة حسابك من بدّلها."
                        } else {
                            "Warning: Deleting your account is permanent and irreversible. All sessions and biometric keys will be revoked."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusDanger
                    )
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (isArabic) "أعد تأكيد هويتك لإتمام الحذف" else "Reauthenticate to Confirm Deletion",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    PasswordField(
                        value = password,
                        onValueChange = { password = it },
                        label = if (isArabic) "كلمة المرور (إن كنت مسجلاً بالبريد)" else "Password (if email-registered)",
                        visible = showPw,
                        onToggleVisible = { showPw = !showPw },
                        testTag = "delete_account_password_input"
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = confirmedIrreversible,
                            onCheckedChange = { confirmedIrreversible = it },
                            modifier = Modifier.testTag("delete_account_confirm_checkbox")
                        )
                        Text(
                            text = if (isArabic) "أفهم أن حذف الحساب نهائي ولا يمكن استعادته." else "I understand this action is permanent.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Button(
                        onClick = {
                            securityViewModel.deleteAccountSecurely(
                                currentPassword = password.ifBlank { null },
                                onDeleted = onAccountDeleted
                            )
                        },
                        enabled = confirmedIrreversible && !isLoading,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StatusDanger),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("delete_account_confirm_button")
                    ) {
                        if (isLoading) CircularProgressIndicator(Modifier.size(20.dp), color = BaddelhaWhite, strokeWidth = 2.dp)
                        else Text(if (isArabic) "حذف حسابي نهائياً" else "Permanently Delete Account", color = BaddelhaWhite)
                    }
                }
            }
        }
    }
}

/**
 * Screen 15: تغيير البريد الإلكتروني أو رقم الهاتف
 * Requires fresh reauthentication, verifies the new channel before replacing, and notifies the previous verified channel.
 */
@Composable
fun ChangeContactScreen(
    securityViewModel: SecurityViewModel,
    isArabic: Boolean,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val isLoading by securityViewModel.isLoading.collectAsStateWithLifecycle()
    val errorMessage by securityViewModel.errorMessage.collectAsStateWithLifecycle()
    val successMessage by securityViewModel.successMessage.collectAsStateWithLifecycle()
    val otpSession by securityViewModel.otpSession.collectAsStateWithLifecycle()
    val phoneVerId by securityViewModel.phoneVerificationId.collectAsStateWithLifecycle()
    val phoneResendSec by securityViewModel.phoneResendSeconds.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Email, 1 = Phone
    var currentPassword by remember { mutableStateOf("") }
    var showPw by remember { mutableStateOf(false) }
    var newEmail by remember { mutableStateOf("") }
    var emailOtp by remember { mutableStateOf("") }
    var newPhone by remember { mutableStateOf("") }
    var phoneSmsCode by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("change_contact_screen")
    ) {
        BaddelhaTopAppBar(
            title = if (isArabic) "تغيير البريد أو الهاتف" else "Change Email or Phone",
            onBack = onBack
        )
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0; securityViewModel.clearFeedback() },
                text = { Text(if (isArabic) "تغيير البريد الإلكتروني" else "Change Email") }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1; securityViewModel.clearFeedback() },
                text = { Text(if (isArabic) "تغيير رقم الهاتف" else "Change Phone") }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FeedbackBanner(errorMessage = errorMessage, successMessage = successMessage)

            if (selectedTab == 0) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = if (isArabic) {
                                "يتطلب تغيير البريد الإلكتروني تأكيد كلمة المرور الحالية والتحقق من البريد الجديد برمز 6 أرقام، مع إرسال إشعار أمان للبريد السابق."
                            } else {
                                "Requires password reauthentication and 6-digit OTP verification on the new email. Your previous email will be notified."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        PasswordField(
                            value = currentPassword,
                            onValueChange = { currentPassword = it },
                            label = if (isArabic) "كلمة المرور الحالية *" else "Current Password *",
                            visible = showPw,
                            onToggleVisible = { showPw = !showPw },
                            testTag = "change_email_pw_input"
                        )
                        OutlinedTextField(
                            value = newEmail,
                            onValueChange = { newEmail = it },
                            label = { Text(if (isArabic) "البريد الإلكتروني الجديد" else "New Email Address") },
                            leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("change_email_new_input")
                        )
                        Button(
                            onClick = {
                                securityViewModel.requestEmailChangeWithReauth(currentPassword, newEmail, isArabic)
                            },
                            enabled = !isLoading && currentPassword.isNotBlank() && newEmail.isNotBlank(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("change_email_send_otp_button")
                        ) {
                            if (isLoading) CircularProgressIndicator(Modifier.size(20.dp), color = BaddelhaWhite, strokeWidth = 2.dp)
                            else Text(if (isArabic) "إرسال رمز التأكيد للبريد الجديد" else "Send OTP to New Email", color = BaddelhaWhite)
                        }

                        if (otpSession != null) {
                            OutlinedTextField(
                                value = emailOtp,
                                onValueChange = { emailOtp = EgyptianPhoneValidator.extractSixDigitOtp(it) },
                                label = { Text(if (isArabic) "رمز التحقق المكون من 6 أرقام" else "6-digit Verification Code") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("change_email_otp_input")
                            )
                            Button(
                                onClick = {
                                    securityViewModel.submitEmailOtpCode(emailOtp) {
                                        currentPassword = ""
                                        newEmail = ""
                                        emailOtp = ""
                                    }
                                },
                                enabled = emailOtp.length == 6 && !isLoading,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("change_email_confirm_button")
                            ) {
                                Text(if (isArabic) "تأكيد وحفظ البريد الجديد" else "Confirm & Save New Email", color = BaddelhaWhite)
                            }
                        }
                    }
                }
            } else {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = if (isArabic) {
                                "أدخل رقم التواصل الجديد. استخدم كلمة المرور لتأكيد هويتك أو سجل الدخول مجدداً."
                            } else {
                                "Save a new contact number after recent sign-in or password reauthentication."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        PasswordField(
                            value = currentPassword,
                            onValueChange = { currentPassword = it },
                            label = if (isArabic) "كلمة المرور الحالية (إن وُجدت)" else "Current Password (if email account)",
                            visible = showPw,
                            onToggleVisible = { showPw = !showPw },
                            testTag = "change_phone_pw_input"
                        )
                        OutlinedTextField(
                            value = newPhone,
                            onValueChange = { newPhone = it },
                            label = { Text(if (isArabic) "رقم الهاتف المصري الجديد (01xxxxxxxxx)" else "New Egyptian Phone (+201...)") },
                            leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("change_phone_new_input")
                        )
                        Button(onClick = { securityViewModel.saveContactPhone(newPhone, currentPassword, isArabic) { currentPassword = ""; newPhone = "" } }, enabled = !isLoading && newPhone.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text(if (isArabic) "حفظ رقم التواصل" else "Save contact phone") }
                    }
                }
            }
        }
    }
}

