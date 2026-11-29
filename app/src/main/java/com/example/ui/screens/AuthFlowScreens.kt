package com.example.ui.screens

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.onGoogleSignInClicked
import com.google.firebase.auth.PhoneMultiFactorInfo
import com.google.firebase.auth.TotpMultiFactorInfo
import com.example.security.EgyptianPhoneValidator
import com.example.security.LoginMethodTab
import com.example.security.OtpPurpose
import com.example.security.RegistrationInput
import com.example.ui.SecurityViewModel
import com.example.ui.components.BaddelhaEgyptianHeroBanner
import com.example.ui.components.BaddelhaTopAppBar
import com.example.ui.theme.BaddelhaAccent
import com.example.ui.theme.BaddelhaBackground
import com.example.ui.theme.BaddelhaPrimary
import com.example.ui.theme.BaddelhaPrimaryContainer
import com.example.ui.theme.BaddelhaSecondary
import com.example.ui.theme.BaddelhaWhite
import com.example.ui.theme.DonationBackground
import com.example.ui.theme.DonationOnContainer
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning

private enum class AuthSubScreen {
    LOGIN,
    REGISTER,
    FORGOT_PASSWORD,
    ACCOUNT_RECOVERY
}

/**
 * Production pre-authentication host covering:
 * - تسجيل الدخول (Email+Password, Phone+Password, Phone OTP, Google Sign-In)
 * - إنشاء حساب (Full name, Egyptian phone E.164, Email, 12+ char strong password, Terms, 18+)
 * - نسيت كلمة المرور
 * - استعادة الحساب
 * - Identity Platform MFA challenge resolution dialog
 */
@Composable
fun AuthEntryHost(
    securityViewModel: SecurityViewModel,
    isArabic: Boolean,
    smsOtpEnabled: Boolean = false,
    onToggleLanguage: () -> Unit,
    onBrowseAsGuest: () -> Unit = {},
    onAuthSuccess: () -> Unit
) {
    var currentScreen by remember { mutableStateOf(AuthSubScreen.LOGIN) }
    val isLoading by securityViewModel.isLoading.collectAsStateWithLifecycle()
    val errorMessage by securityViewModel.errorMessage.collectAsStateWithLifecycle()
    val successMessage by securityViewModel.successMessage.collectAsStateWithLifecycle()
    val cooldownSeconds by securityViewModel.cooldownSeconds.collectAsStateWithLifecycle()
    val mfaResolver by securityViewModel.pendingMfaResolver.collectAsStateWithLifecycle()

    if (currentScreen != AuthSubScreen.LOGIN) {
        BackHandler {
            securityViewModel.clearFeedback()
            currentScreen = AuthSubScreen.LOGIN
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(MaterialTheme.colorScheme.surface, BaddelhaBackground, DonationBackground.copy(alpha = 0.55f))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (currentScreen != AuthSubScreen.LOGIN) {
                    IconButton(
                        onClick = {
                            securityViewModel.clearFeedback()
                            currentScreen = AuthSubScreen.LOGIN
                        },
                        modifier = Modifier.testTag("auth_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = if (isArabic) "رجوع" else "Back",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                } else {
                    Spacer(Modifier.size(48.dp))
                }
                OutlinedButton(
                    onClick = onToggleLanguage,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.testTag("auth_language_toggle")
                ) {
                    Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isArabic) "English" else "العربية")
                }
            }

            // Signature BADDELHA Emerald Hero Banner with Egyptian Skyline Silhouette
            BaddelhaEgyptianHeroBanner(
                isArabic = isArabic,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(14.dp))

            FeedbackBanner(errorMessage = errorMessage, successMessage = successMessage)

            if (cooldownSeconds > 0L) {
                Surface(
                    color = StatusWarning.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                ) {
                    Text(
                        text = if (isArabic) {
                            "تم تفعيل التهدئة الأمنية مؤقتاً. يمكنك المحاولة بعد $cooldownSeconds ثانية."
                        } else {
                            "Security cooldown active. Try again in ${cooldownSeconds}s."
                        },
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            when (currentScreen) {
                AuthSubScreen.LOGIN -> LoginCardContent(
                    securityViewModel = securityViewModel,
                    isArabic = isArabic,
                    smsOtpEnabled = smsOtpEnabled,
                    isLoading = isLoading,
                    cooldownSeconds = cooldownSeconds,
                    onGoRegister = {
                        securityViewModel.clearFeedback()
                        currentScreen = AuthSubScreen.REGISTER
                    },
                    onGoForgotPassword = {
                        securityViewModel.clearFeedback()
                        currentScreen = AuthSubScreen.FORGOT_PASSWORD
                    },
                    onGoAccountRecovery = {
                        securityViewModel.clearFeedback()
                        currentScreen = AuthSubScreen.ACCOUNT_RECOVERY
                    },
                    onBrowseAsGuest = onBrowseAsGuest,
                    onAuthSuccess = onAuthSuccess
                )

                AuthSubScreen.REGISTER -> RegisterCardContent(
                    securityViewModel = securityViewModel,
                    isArabic = isArabic,
                    isLoading = isLoading,
                    onGoLogin = {
                        securityViewModel.clearFeedback()
                        currentScreen = AuthSubScreen.LOGIN
                    },
                    onRegistered = onAuthSuccess
                )

                AuthSubScreen.FORGOT_PASSWORD -> ForgotPasswordCardContent(
                    securityViewModel = securityViewModel,
                    isArabic = isArabic,
                    isLoading = isLoading,
                    onGoRecovery = {
                        securityViewModel.clearFeedback()
                        currentScreen = AuthSubScreen.ACCOUNT_RECOVERY
                    }
                )

                AuthSubScreen.ACCOUNT_RECOVERY -> AccountRecoveryCardContent(
                    securityViewModel = securityViewModel,
                    isArabic = isArabic,
                    isLoading = isLoading
                )
            }

            Spacer(Modifier.height(14.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = BaddelhaPrimary, modifier = Modifier.size(16.dp))
                Text(
                    text = if (isArabic) "تشفير ومصادقة آمنة · بدّل · اشتري · اتبرّع" else "Secure authentication · Barter · Buy · Donate",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    // Only TOTP is accepted for MFA. Legacy SMS-only accounts must use support migration.
    val resolver = mfaResolver
    if (resolver != null) {
        var mfaCode by remember(resolver) { mutableStateOf("") }
        val totpHint = resolver.hints.filterIsInstance<TotpMultiFactorInfo>().firstOrNull()
        AlertDialog(
            onDismissRequest = { securityViewModel.dismissMfaChallenge() },
            title = { Text(if (isArabic) "التحقق بخطوتين" else "Two-Factor Verification") },
            text = {
                if (totpHint == null) Text(if (isArabic) "الحساب يستخدم طريقة قديمة. تواصل مع الدعم لاستعادة الوصول بأمان." else "Legacy factor. Contact support for safe migration.")
                else OutlinedTextField(value = mfaCode, onValueChange = { mfaCode = EgyptianPhoneValidator.extractSixDigitOtp(it) }, label = { Text(if (isArabic) "رمز تطبيق المصادقة" else "Authenticator code") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
            },
            confirmButton = {
                Button(onClick = { totpHint?.let { securityViewModel.resolveMfaTotpChallenge(it.uid, mfaCode, isArabic, onAuthSuccess) } }, enabled = totpHint != null && mfaCode.length == 6 && !isLoading) { Text(if (isArabic) "تأكيد" else "Verify") }
            },
            dismissButton = { TextButton(onClick = { securityViewModel.dismissMfaChallenge() }) { Text(if (isArabic) "إلغاء" else "Cancel") } }
        )
    }
}

@Composable
private fun LoginCardContent(
    securityViewModel: SecurityViewModel,
    isArabic: Boolean,
    smsOtpEnabled: Boolean,
    isLoading: Boolean,
    cooldownSeconds: Long,
    onGoRegister: () -> Unit,
    onGoForgotPassword: () -> Unit,
    onGoAccountRecovery: () -> Unit,
    onBrowseAsGuest: () -> Unit,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var googleLoading by remember { mutableStateOf(false) }


    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("login_screen"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (isArabic) "تسجيل الدخول" else "Sign In",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )

            // Primary Recommended One-Tap Google Sign-In
            Button(
                onClick = {
                    googleLoading = true
                    securityViewModel.clearFeedback()
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            googleLoading = false
                            securityViewModel.onGoogleSignInCompleted()
                            onAuthSuccess()
                        },
                        onAuthError = { msg ->
                            googleLoading = false
                            securityViewModel.reportExternalError(
                                msg.ifBlank {
                                    if (isArabic) "تعذر تسجيل الدخول بحساب جوجل. حاول مرة أخرى." else "Google Sign-In failed. Please try again."
                                }
                            )
                        },
                        scope = scope,
                        onAuthCancelled = { googleLoading = false }
                    )
                },
                enabled = !googleLoading && !isLoading,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BaddelhaPrimary,
                    contentColor = BaddelhaWhite
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("google_sign_in_button")
            ) {
                if (googleLoading) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = BaddelhaWhite, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isArabic) "المتابعة بحساب جوجل (الأسرع)" else "Continue with Google (Recommended)",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f))
                Text(
                    text = if (isArabic) "أو بطرق أخرى" else "or other methods",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider(modifier = Modifier.weight(1f))
            }

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text(if (isArabic) "البريد الإلكتروني" else "Email address") },
                        leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_email_input")
                    )
                    PasswordField(
                        value = password,
                        onValueChange = { password = it },
                        label = if (isArabic) "كلمة المرور" else "Password",
                        visible = showPassword,
                        onToggleVisible = { showPassword = !showPassword },
                        testTag = "login_password_input"
                    )
                    Button(
                        onClick = { securityViewModel.loginWithEmailPassword(email, password, isArabic, onAuthSuccess) },
                        enabled = !isLoading && cooldownSeconds == 0L,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("login_submit_button")
                    ) {
                        if (isLoading) CircularProgressIndicator(Modifier.size(20.dp), color = BaddelhaWhite, strokeWidth = 2.dp)
                        else Text(if (isArabic) "تسجيل الدخول" else "Sign In", color = BaddelhaWhite)
                    }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(
                    onClick = onGoForgotPassword,
                    modifier = Modifier.testTag("go_forgot_password_button")
                ) {
                    Text(if (isArabic) "نسيت كلمة المرور؟" else "Forgot password?", color = BaddelhaPrimary)
                }
                TextButton(
                    onClick = onGoAccountRecovery,
                    modifier = Modifier.testTag("go_account_recovery_button")
                ) {
                    Text(if (isArabic) "استعادة الحساب" else "Account recovery", color = MaterialTheme.colorScheme.onSurface)
                }
            }

            HorizontalDivider()

            TextButton(
                onClick = onBrowseAsGuest,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("browse_as_guest_button")
            ) {
                Text(
                    text = if (isArabic) "تصفح السوق كضيف أولاً ←" else "Browse Marketplace as Guest →",
                    color = BaddelhaPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (isArabic) "مستخدم جديد في بدّلها؟" else "New to BADDELHA?", style = MaterialTheme.typography.bodyMedium)
                TextButton(
                    onClick = onGoRegister,
                    modifier = Modifier.testTag("go_register_button")
                ) {
                    Text(if (isArabic) "إنشاء حساب" else "Create Account", fontWeight = FontWeight.Bold, color = BaddelhaPrimary)
                }
            }
        }
    }
}

@Composable
private fun RegisterCardContent(
    securityViewModel: SecurityViewModel,
    isArabic: Boolean,
    isLoading: Boolean,
    onGoLogin: () -> Unit,
    onRegistered: () -> Unit
) {
    var fullName by remember { mutableStateOf("") }
    var phoneRaw by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPw by remember { mutableStateOf(false) }
    var acceptedTerms by remember { mutableStateOf(false) }
    var confirmedAge by remember { mutableStateOf(false) }

    val normalizedPhone = remember(phoneRaw) { EgyptianPhoneValidator.normalizeToE164(phoneRaw) }
    val pwEval = remember(password) { EgyptianPhoneValidator.evaluatePassword(password) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("register_screen"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (isArabic) "إنشاء حساب" else "Create Account",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it },
                label = { Text(if (isArabic) "الاسم الكامل" else "Full Name") },
                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("register_fullname_input")
            )

            OutlinedTextField(
                value = phoneRaw,
                onValueChange = { phoneRaw = it },
                label = { Text(if (isArabic) "رقم الهاتف المحمول المصري" else "Egyptian Mobile Number") },
                placeholder = { Text("010xxxxxxxx") },
                leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, contentDescription = null) },
                supportingText = {
                    if (phoneRaw.isNotBlank()) {
                        Text(
                            text = if (normalizedPhone != null) {
                                if (isArabic) "الصيغة الدولية: $normalizedPhone ✓" else "E.164: $normalizedPhone ✓"
                            } else {
                                if (isArabic) "أدخل رقم محمول مصري صحيح (010 / 011 / 012 / 015)" else "Invalid Egyptian mobile number"
                            },
                            color = if (normalizedPhone != null) StatusSuccess else StatusDanger
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("register_phone_input")
            )

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text(if (isArabic) "البريد الإلكتروني" else "Email Address") },
                leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("register_email_input")
            )

            // Supports password managers and pasting natively
            PasswordField(
                value = password,
                onValueChange = { password = it },
                label = if (isArabic) "كلمة المرور (12 حرفاً على الأقل)" else "Password (min 12 chars)",
                visible = showPw,
                onToggleVisible = { showPw = !showPw },
                testTag = "register_password_input"
            )

            if (password.isNotEmpty()) {
                LinearProgressIndicator(
                    progress = { pwEval.score / 4f },
                    color = when (pwEval.score) {
                        4 -> StatusSuccess
                        3 -> BaddelhaPrimary
                        2 -> StatusWarning
                        else -> StatusDanger
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                )
                Text(
                    text = if (isArabic) {
                        "الشروط: 12+ حرف · أحرف كبيرة وصغيرة · أرقام · رموز (يُسمح باللصق ومديري كلمات المرور)"
                    } else {
                        "Min 12 chars · upper/lower · digit · symbol (paste & password managers allowed)"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (pwEval.isValid) StatusSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            PasswordField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it },
                label = if (isArabic) "تأكيد كلمة المرور" else "Confirm Password",
                visible = showPw,
                onToggleVisible = { showPw = !showPw },
                testTag = "register_confirm_password_input"
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = acceptedTerms,
                    onCheckedChange = { acceptedTerms = it },
                    modifier = Modifier.testTag("register_terms_checkbox")
                )
                Text(
                    text = if (isArabic) "أوافق على الشروط والأحكام وسياسة الخصوصية في بدّلها" else "I accept BADDELHA Terms & Privacy Policy",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = confirmedAge,
                    onCheckedChange = { confirmedAge = it },
                    modifier = Modifier.testTag("register_age_checkbox")
                )
                Text(
                    text = if (isArabic) "أؤكد أن عمري 18 عاماً أو أكثر" else "I confirm that I am 18 years or older",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Button(
                onClick = {
                    securityViewModel.registerAccount(
                        input = RegistrationInput(
                            fullName = fullName,
                            phoneRaw = phoneRaw,
                            emailRaw = email,
                            password = password,
                            confirmPassword = confirmPassword,
                            acceptedTerms = acceptedTerms,
                            confirmedAge18Plus = confirmedAge
                        ),
                        isArabic = isArabic,
                        onRegistered = onRegistered
                    )
                },
                enabled = !isLoading,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("register_submit_button")
            ) {
                if (isLoading) CircularProgressIndicator(Modifier.size(20.dp), color = BaddelhaWhite, strokeWidth = 2.dp)
                else Text(if (isArabic) "إنشاء الحساب والمتابعة للتأكيد" else "Create Account & Verify", color = BaddelhaWhite)
            }

            TextButton(
                onClick = onGoLogin,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text(if (isArabic) "لديك حساب بالفعل؟ تسجيل الدخول" else "Already have an account? Sign In", color = BaddelhaPrimary)
            }
        }
    }
}

@Composable
private fun ForgotPasswordCardContent(
    securityViewModel: SecurityViewModel,
    isArabic: Boolean,
    isLoading: Boolean,
    onGoRecovery: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("forgot_password_screen"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = if (isArabic) "نسيت كلمة المرور" else "Forgot Password",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (isArabic) {
                    "أدخل بريدك الإلكتروني المسجّل وسنرسل لك رابطاً آمناً لإعادة تعيين كلمة المرور."
                } else {
                    "Enter your registered email to receive a secure password reset link."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text(if (isArabic) "البريد الإلكتروني" else "Email Address") },
                leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("forgot_email_input")
            )
            Button(
                onClick = { securityViewModel.sendForgotPasswordEmail(email, isArabic) },
                enabled = !isLoading,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("forgot_submit_button")
            ) {
                if (isLoading) CircularProgressIndicator(Modifier.size(20.dp), color = BaddelhaWhite, strokeWidth = 2.dp)
                else Text(if (isArabic) "إرسال رابط إعادة التعيين" else "Send Reset Link", color = BaddelhaWhite)
            }
            TextButton(onClick = onGoRecovery, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(if (isArabic) "تشتبه في اختراق حسابك؟ استعادة الحساب" else "Suspect compromise? Account Recovery", color = StatusDanger)
            }
        }
    }
}

@Composable
private fun AccountRecoveryCardContent(
    securityViewModel: SecurityViewModel,
    isArabic: Boolean,
    isLoading: Boolean
) {
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("account_recovery_screen"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = if (isArabic) "استعادة الحساب" else "Account Recovery",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (isArabic) {
                    "عند إرسال طلب الاستعادة، سيقوم الخادم فوراً بإلغاء جميع الجلسات النشطة احترازياً وإرسال تعليمات الاستعادة عبر بريدك الموثّق (بدون أسئلة أمان ضعيفة)."
                } else {
                    "Submitting recovery immediately revokes active sessions and sends verified channel instructions (no insecure security questions)."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text(if (isArabic) "البريد الإلكتروني المرتبط بالحساب" else "Account Email") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("recovery_email_input")
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text(if (isArabic) "رقم الهاتف المصري المسجّل (اختياري)" else "Registered Egyptian Phone (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it },
                label = { Text(if (isArabic) "سبب الاستعادة (مثلاً: فقدان الجهاز أو اشتباه اختراق)" else "Reason (e.g., lost device or suspected compromise)") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { securityViewModel.submitAccountRecovery(email, phone, reason.ifBlank { "compromise_or_locked" }, isArabic) },
                enabled = !isLoading,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BaddelhaSecondary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("recovery_submit_button")
            ) {
                if (isLoading) CircularProgressIndicator(Modifier.size(20.dp), color = BaddelhaWhite, strokeWidth = 2.dp)
                else Text(if (isArabic) "إيقاف الجلسات وطلب الاستعادة" else "Revoke Sessions & Request Recovery", color = BaddelhaWhite)
            }
        }
    }
}

/**
 * Screen 3: تأكيد البريد الإلكتروني (6-digit OTP via Cloud Functions + Secret Manager)
 * Supports auto-submit on 6th digit, clipboard paste button, 60-second resend countdown, and error states.
 */
@Composable
fun EmailOtpVerificationScreen(
    securityViewModel: SecurityViewModel,
    isArabic: Boolean,
    onBack: () -> Unit,
    onVerified: () -> Unit
) {
    val otpSession by securityViewModel.otpSession.collectAsStateWithLifecycle()
    val resendSeconds by securityViewModel.otpResendSeconds.collectAsStateWithLifecycle()
    val isLoading by securityViewModel.isLoading.collectAsStateWithLifecycle()
    val errorMessage by securityViewModel.errorMessage.collectAsStateWithLifecycle()
    val successMessage by securityViewModel.successMessage.collectAsStateWithLifecycle()
    val userPrivate by securityViewModel.userPrivate.collectAsStateWithLifecycle()

    var otpValue by remember { mutableStateOf("") }
    val clipboardManager = LocalClipboardManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("email_otp_verification_screen")
    ) {
        BaddelhaTopAppBar(
            title = if (isArabic) "تأكيد البريد الإلكتروني" else "Verify Email",
            onBack = onBack
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.MarkEmailRead,
                contentDescription = null,
                tint = BaddelhaPrimary,
                modifier = Modifier.size(64.dp)
            )
            Text(
                text = if (isArabic) "أدخل رمز التحقق المكون من 6 أرقام" else "Enter 6-Digit Verification Code",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (isArabic) {
                    "سنرسل رمزاً سرياً صالحاً لمدة 5 دقائق (للاستخدام مرة واحدة، بحد أقصى 5 محاولات) إلى بريدك: ${otpSession?.emailMasked ?: EgyptianPhoneValidator.maskEmail(userPrivate?.email.orEmpty())}"
                } else {
                    "We send a single-use 6-digit code valid for 5 minutes (max 5 attempts) to ${otpSession?.emailMasked ?: userPrivate?.email.orEmpty()}"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            FeedbackBanner(errorMessage = errorMessage, successMessage = successMessage)

            if (userPrivate?.emailVerified == true) {
                Surface(color = DonationBackground, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StatusSuccess)
                        Text(if (isArabic) "بريدك الإلكتروني مؤكد وموثّق بالكامل." else "Your email is verified.", color = DonationOnContainer)
                    }
                }
            }

            // Force LTR for 6-digit numeric OTP boxes so digits always read left-to-right
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    repeat(6) { idx ->
                        val ch = otpValue.getOrNull(idx)?.toString() ?: ""
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (idx == otpValue.length) 2.dp else 1.dp,
                                color = if (idx < otpValue.length) BaddelhaPrimary else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier.size(width = 46.dp, height = 54.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = ch,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = otpValue,
                onValueChange = { raw ->
                    val clean = EgyptianPhoneValidator.extractSixDigitOtp(raw)
                    otpValue = clean
                    if (clean.length == 6 && otpSession != null && !isLoading) {
                        securityViewModel.submitEmailOtpCode(clean, onVerified = onVerified)
                    }
                },
                label = { Text(if (isArabic) "رمز التحقق (يتم الإرسال تلقائياً بعد 6 أرقام)" else "6-digit code (auto-submits)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                trailingIcon = {
                    IconButton(
                        onClick = {
                            val pasted = clipboardManager.getText()?.text.orEmpty()
                            val clean = EgyptianPhoneValidator.extractSixDigitOtp(pasted)
                            if (clean.isNotEmpty()) {
                                otpValue = clean
                                if (clean.length == 6 && otpSession != null) {
                                    securityViewModel.submitEmailOtpCode(clean, onVerified = onVerified)
                                }
                            }
                        },
                        modifier = Modifier.testTag("otp_paste_button")
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = if (isArabic) "لصق الرمز" else "Paste code")
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("email_otp_input")
            )

            otpSession?.let { activeSession ->
                Text(
                    text = if (isArabic) "المحاولات المتبقية: ${activeSession.attemptsRemaining} من 5" else "Attempts remaining: ${activeSession.attemptsRemaining}/5",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Button(
                onClick = { securityViewModel.submitEmailOtpCode(otpValue, onVerified = onVerified) },
                enabled = otpValue.length == 6 && !isLoading,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("email_otp_verify_button")
            ) {
                if (isLoading) CircularProgressIndicator(Modifier.size(20.dp), color = BaddelhaWhite, strokeWidth = 2.dp)
                else Text(if (isArabic) "تأكيد الرمز" else "Verify Code", color = BaddelhaWhite)
            }

            OutlinedButton(
                onClick = {
                    otpValue = ""
                    securityViewModel.sendEmailOtpChallenge(OtpPurpose.EMAIL_VERIFICATION)
                },
                enabled = !isLoading && resendSeconds == 0L,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("email_otp_resend_button")
            ) {
                Text(
                    text = if (resendSeconds > 0L) {
                        if (isArabic) "إعادة إرسال الرمز بعد $resendSeconds ثانية" else "Resend in ${resendSeconds}s"
                    } else if (otpSession == null) {
                        if (isArabic) "إرسال رمز التحقق الآن" else "Send Verification Code"
                    } else {
                        if (isArabic) "إعادة إرسال رمز جديد" else "Resend New Code"
                    }
                )
            }
        }
    }
}

/** Contact number, not an authentication factor. */
@Composable
fun PhoneVerificationScreen(
    securityViewModel: SecurityViewModel,
    isArabic: Boolean,
    onBack: () -> Unit,
    onVerified: () -> Unit
) {
    val userPrivate by securityViewModel.userPrivate.collectAsStateWithLifecycle()
    val isLoading by securityViewModel.isLoading.collectAsStateWithLifecycle()
    val errorMessage by securityViewModel.errorMessage.collectAsStateWithLifecycle()
    val successMessage by securityViewModel.successMessage.collectAsStateWithLifecycle()
    var phone by remember(userPrivate?.phoneE164) { mutableStateOf(userPrivate?.phoneE164.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        BaddelhaTopAppBar(title = if (isArabic) "رقم التواصل" else "Contact phone", onBack = onBack)
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (isArabic) "رقم للتواصل فقط، لا يتم توثيقه برسالة. إذا انتهت جلسة التأكيد، سجّل الدخول مجدداً." else "Contact number only. No phone verification. If your session is not recent, sign in again.")
            FeedbackBanner(errorMessage, successMessage)
            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(if (isArabic) "رقم الهاتف المصري" else "Egyptian mobile") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
            PasswordField(value = password, onValueChange = { password = it }, label = if (isArabic) "كلمة المرور (اختياري للجلسة الحديثة)" else "Password (optional for recent session)", visible = visible, onToggleVisible = { visible = !visible }, testTag = "contact_phone_password")
            Button(onClick = { securityViewModel.saveContactPhone(phone, password, isArabic, onVerified) }, enabled = !isLoading && phone.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text(if (isArabic) "حفظ رقم التواصل" else "Save contact number") }
        }
    }
}

/**
 * Trusted-device Biometric Lock Gate: unlocks local session using native Android BiometricPrompt + CryptoObject.
 */
@Composable
fun BiometricLockGateScreen(
    securityViewModel: SecurityViewModel,
    isArabic: Boolean,
    onFallbackPasswordSignOut: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val errorMessage by securityViewModel.errorMessage.collectAsStateWithLifecycle()

    LaunchedEffect(activity) {
        if (activity != null) {
            securityViewModel.triggerBiometricUnlock(activity, isArabic, onFallbackPasswordSignOut)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BaddelhaBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
            .testTag("biometric_lock_gate_screen"),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.widthIn(max = 460.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = BaddelhaPrimary, modifier = Modifier.size(72.dp))
                Text(
                    text = if (isArabic) "جلستك محمية بالبصمة" else "Session Locked with Biometrics",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (isArabic) {
                        "استخدم بصمة جهازك لفتح جلستك الموثوقة في بدّلها بأمان."
                    } else {
                        "Authenticate with your device biometrics to unlock your trusted BADDELHA session."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                FeedbackBanner(errorMessage = errorMessage, successMessage = null)
                Button(
                    onClick = {
                        if (activity != null) {
                            securityViewModel.triggerBiometricUnlock(activity, isArabic, onFallbackPasswordSignOut)
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("biometric_unlock_retry_button")
                ) {
                    Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = BaddelhaWhite)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isArabic) "فتح بالبصمة الآن" else "Unlock with Biometrics", color = BaddelhaWhite)
                }
                OutlinedButton(
                    onClick = onFallbackPasswordSignOut,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("biometric_fallback_password_button")
                ) {
                    Text(if (isArabic) "استخدام كلمة المرور بدلاً من البصمة" else "Use Password Instead")
                }
            }
        }
    }
}

@Composable
internal fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    visible: Boolean,
    onToggleVisible: () -> Unit,
    testTag: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
        trailingIcon = {
            IconButton(onClick = onToggleVisible) {
                Icon(
                    imageVector = if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = if (visible) "Hide password" else "Show password"
                )
            }
        },
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    )
}

@Composable
internal fun FeedbackBanner(errorMessage: String?, successMessage: String?) {
    if (!errorMessage.isNullOrBlank()) {
        Surface(
            color = StatusDanger.copy(alpha = 0.12f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        ) {
            Text(
                text = errorMessage,
                color = StatusDanger,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
    if (!successMessage.isNullOrBlank()) {
        Surface(
            color = DonationBackground,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        ) {
            Text(
                text = successMessage,
                color = StatusSuccess,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}
