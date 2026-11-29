package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.data.AppRemoteConfig
import com.example.data.LegalPoliciesDoc
import com.example.data.SupportTicketStatus
import com.example.data.SupportTicketType
import com.example.ui.AdminViewModel
import com.example.ui.components.BaddelhaCurvedTopBar
import com.example.ui.components.StatusPill
import com.example.ui.theme.BaddelhaAccent
import com.example.ui.theme.BaddelhaAccentContainer
import com.example.ui.theme.BaddelhaOnAccent
import com.example.ui.theme.BaddelhaPrimary
import com.example.ui.theme.BaddelhaPrimaryContainer
import com.example.ui.theme.BaddelhaWhite
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer

/**
 * Play-Policy-Compliant App Maintenance & Version Gate.
 * - Blocks regular users when Maintenance Mode is enabled (Super Admin retains access).
 * - Blocks outdated clients when `minSupportedVersionCode > BuildConfig.VERSION_CODE` and opens Google Play Store URL ONLY (never downloads APKs).
 * - Displays dismissible optional update & global admin alert banners.
 */
@Composable
fun AppMaintenanceAndUpdateGate(
    config: AppRemoteConfig,
    isVerifiedSuperAdmin: Boolean,
    isArabic: Boolean,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val currentVersionCode = BuildConfig.VERSION_CODE
    var optionalUpdateDismissed by remember(config.latestVersionCode) { mutableStateOf(false) }

    val openPlayStore: () -> Unit = {
        val url = config.playStoreUrl.takeIf { it.startsWith("https://") }
            ?: "https://play.google.com/store/apps/details?id=${BuildConfig.APPLICATION_ID}"
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    if (config.maintenanceMode && !isVerifiedSuperAdmin) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(28.dp)
                .testTag("maintenance_blocker_screen"),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(Icons.Rounded.Build, contentDescription = null, tint = BaddelhaPrimary, modifier = Modifier.size(64.dp))
                Text(
                    text = if (isArabic) "التطبيق في وضع الصيانة" else "Under Maintenance",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (isArabic) config.maintenanceMessageAr else config.maintenanceMessageEn,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    if (config.requiresForceUpdate(currentVersionCode) && !isVerifiedSuperAdmin) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(28.dp)
                .testTag("force_update_blocker_screen"),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = BaddelhaPrimary, modifier = Modifier.size(64.dp))
                Text(
                    text = if (isArabic) "تحديث إجباري مطلوب" else "Required Update Available",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (isArabic) config.updateNotesAr else config.updateNotesEn,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = openPlayStore,
                    colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("force_update_store_button")
                ) {
                    Text(if (isArabic) "التحديث عبر Google Play" else "Update on Google Play", fontWeight = FontWeight.Bold)
                }
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        val globalAlert = if (isArabic) config.globalAlertAr else config.globalAlertEn
        if (globalAlert.isNotBlank()) {
            Surface(color = BaddelhaAccentContainer, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = BaddelhaOnAccent, modifier = Modifier.size(18.dp))
                    Text(globalAlert, style = MaterialTheme.typography.labelMedium, color = BaddelhaOnAccent)
                }
            }
        }
        if (config.hasOptionalUpdate(currentVersionCode) && !optionalUpdateDismissed) {
            Surface(color = BaddelhaPrimaryContainer, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isArabic) "يتوفر إصدار أحدث (${config.latestVersionName}) على Google Play" else "Version ${config.latestVersionName} available on Google Play",
                        style = MaterialTheme.typography.labelMedium,
                        color = BaddelhaPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = openPlayStore) { Text(if (isArabic) "تحديث" else "Update") }
                    TextButton(onClick = { optionalUpdateDismissed = true }) { Text("✕") }
                }
            }
        }
        Box(modifier = Modifier.weight(1f)) {
            content()
        }
    }
}

@Composable
fun SupportCenterScreen(
    adminViewModel: AdminViewModel,
    userName: String,
    userEmail: String,
    isArabic: Boolean,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val config by adminViewModel.appConfig.collectAsStateWithLifecycle()
    val myTickets by adminViewModel.myTickets.collectAsStateWithLifecycle()
    val statusMsg by adminViewModel.statusMessage.collectAsStateWithLifecycle()

    var selectedType by remember { mutableStateOf(SupportTicketType.CONTACT_ADMIN) }
    var subject by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var expandedFaq by remember { mutableIntStateOf(-1) }

    val faqs = remember(isArabic) {
        if (isArabic) {
            listOf(
                "كيف أقدم عرض شراء على إعلان مخصص للتبديل؟" to "إذا فعّل المعلن خيار «السماح بعروض الشراء» سيظهر لك زر «تقديم عرض شراء» في صفحة تفاصيل الإعلان، ويمكنك إدخال السعر المقترح والتفاوض عبر العروض المضادة.",
                "هل تأكيد التسليم للسيارات والعقارات ينقل الملكية قانونياً؟" to "لا. تطبيق بدّلها منصة وساطة للتواصل فقط. يجب دائماً فحص المركبة أو العقار فنياً وإتمام العقود الرسمية ونقل الملكية في المرور أو الشهر العقاري.",
                "هل تطبيق بدّلها يطلب دفعاً إلكترونياً داخل التطبيق؟" to "لا، جميع التعاملات المالية والمقايضات تتم بالمعاينة المباشرة بين الطرفين في مكان عام آمن دون تحويل عربون مسبق.",
                "كيف أحذف حسابي وبياناتي؟" to "من شاشة الملف الشخصي -> الإعدادات والخصوصية -> طلب حذف الحساب، كما يمكنك التواصل عبر تذكرة دعم هنا."
            )
        } else {
            listOf(
                "How do I submit a purchase offer on a barter listing?" to "When the listing owner enables cash purchase offers, the 'Submit Purchase Offer' button appears on the listing page with counteroffer support.",
                "Does in-app handover legally transfer vehicle or property ownership?" to "No. Baddelha is a listing & communication platform only. Official title transfers must be completed at Traffic Dept or Notary.",
                "Does Baddelha process advance online payments?" to "No. All barters, purchases, and donations are inspected and completed safely in person at public locations.",
                "How do I request account & data deletion?" to "Go to Profile -> Privacy & Account Settings -> Request Account Deletion, or submit a support ticket here."
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("support_center_screen")
    ) {
        BaddelhaCurvedTopBar(
            title = if (isArabic) "مركز الدعم والمساعدة" else "Help & Support Center",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            statusMsg?.let { msg ->
                item {
                    Surface(color = StatusSuccessContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = StatusSuccess, modifier = Modifier.padding(12.dp))
                    }
                }
            }

            // Direct Support Contact Channels from Remote Config
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.SupportAgent, contentDescription = null, tint = BaddelhaPrimary)
                            Text(if (isArabic) "قنوات التواصل الرسمية" else "Official Support Channels", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (config.supportEmail.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${config.supportEmail}")))
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isArabic) "البريد" else "Email")
                                }
                            }
                            if (config.supportPhone.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${config.supportPhone}")))
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Phone, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isArabic) "اتصال" else "Call")
                                }
                            }
                        }
                    }
                }
            }

            // Submit Support Ticket Form
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(if (isArabic) "إرسال تذكرة دعم أو شكوى للإدارة" else "Submit a Support Ticket", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(SupportTicketType.entries, key = { it.name }) { type ->
                                FilterChip(
                                    selected = selectedType == type,
                                    onClick = { selectedType = type },
                                    label = { Text(type.label(isArabic)) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = BaddelhaPrimary, selectedLabelColor = BaddelhaWhite)
                                )
                            }
                        }
                        OutlinedTextField(
                            value = subject,
                            onValueChange = { subject = it.take(120) },
                            label = { Text(if (isArabic) "عنوان الرسالة *" else "Subject *") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("support_subject_input")
                        )
                        OutlinedTextField(
                            value = message,
                            onValueChange = { message = it.take(1500) },
                            label = { Text(if (isArabic) "تفاصيل المشكلة أو الاقتراح *" else "Details *") },
                            minLines = 3,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("support_message_input")
                        )
                        Button(
                            onClick = {
                                adminViewModel.submitSupportTicket(
                                    type = selectedType,
                                    subject = subject,
                                    message = message,
                                    userName = userName,
                                    userEmail = userEmail,
                                    isArabic = isArabic,
                                    onDone = {
                                        subject = ""
                                        message = ""
                                    }
                                )
                            },
                            enabled = subject.trim().length >= 3 && message.trim().length >= 5,
                            colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary),
                            modifier = Modifier.fillMaxWidth().testTag("support_submit_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isArabic) "إرسال التذكرة" else "Submit Ticket")
                        }
                    }
                }
            }

            // My Support Tickets Status Tracker
            if (myTickets.isNotEmpty()) {
                item {
                    Text(
                        text = if (isArabic) "تذاكري السابقة (${myTickets.size})" else "My Tickets (${myTickets.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(myTickets, key = { it.id }) { ticket ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(ticket.subject, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                StatusPill(
                                    label = ticket.parsedStatus.label(isArabic),
                                    containerColor = if (ticket.parsedStatus == SupportTicketStatus.RESOLVED) StatusSuccessContainer else StatusWarningContainer,
                                    contentColor = if (ticket.parsedStatus == SupportTicketStatus.RESOLVED) StatusSuccess else StatusWarning
                                )
                            }
                            Text(ticket.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (ticket.adminReply.isNotBlank()) {
                                Surface(color = StatusSuccessContainer, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = (if (isArabic) "رد الإدارة: " else "Admin Reply: ") + ticket.adminReply,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = StatusSuccess,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // FAQs Accordion
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null, tint = BaddelhaPrimary)
                    Text(if (isArabic) "الأسئلة الشائعة" else "Frequently Asked Questions", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }
            items(faqs.indices.toList(), key = { "faq_$it" }) { idx ->
                val (q, a) = faqs[idx]
                val isOpen = expandedFaq == idx
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { expandedFaq = if (isOpen) -1 else idx },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(q, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Icon(if (isOpen) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null)
                        }
                        if (isOpen) {
                            Text(a, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LegalPoliciesScreen(
    policies: LegalPoliciesDoc,
    isArabic: Boolean,
    onBack: () -> Unit
) {
    val sections = remember(policies, isArabic) {
        if (isArabic) {
            listOf(
                "سياسة الخصوصية" to policies.privacyPolicyAr.ifBlank {
                    "يلتزم تطبيق بدّلها بحماية بياناتك الشخصية وفقاً لسياسات Google Play وقوانين حماية البيانات المصرية. نجمع فقط البيانات الضرورية لتشغيل الحساب والإعلانات والتواصل الآمن، ولا نبيع بيانات المستخدمين لطرف ثالث. المحادثات الخاصة مقصورة على أطرافها فقط."
                },
                "شروط الاستخدام" to policies.termsOfUseAr.ifBlank {
                    "تطبيق بدّلها منصة مجتمعية للتواصل بين الأفراد بغرض التبادل أو البيع أو التبرع المجاني. يلتزم كل مستخدم بدقة أوصاف إعلاناته وملكيته القانونية لما يعرضه، ويتحمل الطرفان كامل مسؤولية المعاينة والاتفاق المباشر."
                },
                "سياسة المحتوى والسلع المحظورة" to policies.prohibitedItemsAr.ifBlank {
                    "يُحظر تماماً عرض الأسلحة أو الذخائر أو المواد المخدرة أو الأدوية غير المصرح بها أو المستندات المزورة أو الآثار أو السلع المسروقة أو أي محتوى يخالف القانون المصري وسياسات Google Play."
                },
                "سياسة التبادل والبيع والتبرع (بما في ذلك السيارات والعقارات)" to policies.tradingPolicyAr.ifBlank {
                    "التبرع في قسم «خيرك لغيرك» مجاني بالكامل (0 ج.م). في الإعلانات عالية القيمة مثل السيارات والعقارات، لا يُعد تأكيد التسليم داخل التطبيق نقل ملكية قانوني، ويجب إتمام الفحص الفني والعقود الرسمية في المرور أو الشهر العقاري."
                },
                "قواعد الأمان ومنع الاحتيال" to policies.safetyRulesAr.ifBlank {
                    "قابل الطرف الآخر دائماً في مكان عام ومزدحم، افحص الغرض بنفسك قبل الاستلام، لا تشارك أرقام بطاقاتك البنكية أو أكواد OTP، ولا تحوّل أي عربون قبل المعاينة الفعلية، ولا ترفع صور البطاقة أو رخصة السيارة علناً."
                },
                "سياسة حذف الحساب والبيانات" to policies.accountDeletionPolicyAr.ifBlank {
                    "يمكنك في أي وقت طلب حذف حسابك وبياناتك من داخل شاشة الملف الشخصي أو عبر مركز الدعم. تتم مراجعة الطلب وإزالة بياناتك الشخصية وفق المتطلبات القانونية والتشغيلية."
                }
            )
        } else {
            listOf(
                "Privacy Policy" to policies.privacyPolicyEn.ifBlank {
                    "Baddelha protects your personal data in accordance with Google Play policies and applicable Egyptian data protection laws. We collect only the minimum data needed for authentication, listings, and safe messaging. Private chats are restricted strictly to participants."
                },
                "Terms of Use" to policies.termsOfUseEn.ifBlank {
                    "Baddelha is a peer-to-peer marketplace platform connecting users for bartering, buying/selling, and free donations. Users are solely responsible for accurate item descriptions, lawful ownership, and in-person inspection."
                },
                "Prohibited Items Policy" to policies.prohibitedItemsEn.ifBlank {
                    "Weapons, firearms, narcotics, counterfeit goods, stolen items, antiquities, forged documents, and any items violating Egyptian law or Google Play policies are strictly prohibited."
                },
                "Barter, Sale, Donation, Cars & Real Estate Policy" to policies.tradingPolicyEn.ifBlank {
                    "Donations in 'Kheirak Le Gheirak' are strictly 0 EGP. For vehicles and real estate, in-app handover confirmation does NOT legally transfer ownership; official contracts must be executed at Traffic Dept or Notary."
                },
                "Community Safety & Anti-Fraud Rules" to policies.safetyRulesEn.ifBlank {
                    "Always meet in busy public places, inspect items in person, never share bank cards or OTP codes, never wire advance deposits, and never upload National ID or vehicle license photos publicly."
                },
                "Account & Data Deletion Policy" to policies.accountDeletionPolicyEn.ifBlank {
                    "You may request deletion of your account and personal data anytime from Profile -> Account Settings or via Support Center."
                }
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("legal_policies_screen")
    ) {
        BaddelhaCurvedTopBar(
            title = if (isArabic) "السياسات والخصوصية" else "Legal Policies & Privacy",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(color = BaddelhaAccentContainer.copy(alpha = 0.55f), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Gavel, contentDescription = null, tint = BaddelhaOnAccent, modifier = Modifier.size(18.dp))
                        Text(
                            text = if (isArabic) "مسودة قانونية جاهزة للمراجعة والاعتماد الرسمي (${policies.lastReviewedLabel})" else policies.lastReviewedLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = BaddelhaOnAccent
                        )
                    }
                }
            }
            items(sections) { (title, body) ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = BaddelhaPrimary)
                        Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}
