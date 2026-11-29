package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdminAuditEntry
import com.example.data.AdminDashboardMetrics
import com.example.data.AdminNotificationCampaign
import com.example.data.AdminNotificationTarget
import com.example.data.AdminRepository
import com.example.data.AdminUserRow
import com.example.data.AppRemoteConfig
import com.example.data.LegalPoliciesDoc
import com.example.data.Listing
import com.example.data.LocationRequestRecord
import com.example.data.ManagedCategory
import com.example.data.SafetyReport
import com.example.data.SupportTicket
import com.example.data.SupportTicketStatus
import com.example.data.SupportTicketType
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AdminViewModel(
    private val adminRepo: AdminRepository
) : ViewModel() {

    constructor(appContext: Context) : this(AdminRepository(appContext))

    val appConfig: StateFlow<AppRemoteConfig> = adminRepo.observeAppRemoteConfig()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppRemoteConfig())

    val legalPolicies: StateFlow<LegalPoliciesDoc> = adminRepo.observeLegalPolicies()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LegalPoliciesDoc())

    val managedCategories: StateFlow<List<ManagedCategory>> = adminRepo.observeManagedCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _isVerifiedSuperAdmin = MutableStateFlow(false)
    val isVerifiedSuperAdmin: StateFlow<Boolean> = _isVerifiedSuperAdmin.asStateFlow()

    private val _metrics = MutableStateFlow(AdminDashboardMetrics())
    val metrics: StateFlow<AdminDashboardMetrics> = _metrics.asStateFlow()

    private val _users = MutableStateFlow<List<AdminUserRow>>(emptyList())
    val users: StateFlow<List<AdminUserRow>> = _users.asStateFlow()

    private val _allListings = MutableStateFlow<List<Listing>>(emptyList())
    val allListings: StateFlow<List<Listing>> = _allListings.asStateFlow()

    private val _allReports = MutableStateFlow<List<SafetyReport>>(emptyList())
    val allReports: StateFlow<List<SafetyReport>> = _allReports.asStateFlow()

    private val _allTickets = MutableStateFlow<List<SupportTicket>>(emptyList())
    val allTickets: StateFlow<List<SupportTicket>> = _allTickets.asStateFlow()

    private val _myTickets = MutableStateFlow<List<SupportTicket>>(emptyList())
    val myTickets: StateFlow<List<SupportTicket>> = _myTickets.asStateFlow()

    private val _auditLogs = MutableStateFlow<List<AdminAuditEntry>>(emptyList())
    val auditLogs: StateFlow<List<AdminAuditEntry>> = _auditLogs.asStateFlow()

    private val _notificationCampaigns = MutableStateFlow<List<AdminNotificationCampaign>>(emptyList())
    val notificationCampaigns: StateFlow<List<AdminNotificationCampaign>> = _notificationCampaigns.asStateFlow()

    private val _locationRequests = MutableStateFlow<List<LocationRequestRecord>>(emptyList())
    val locationRequests: StateFlow<List<LocationRequestRecord>> = _locationRequests.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private var adminObserverJobs: List<Job> = emptyList()
    private var myTicketsJob: Job? = null

    fun clearMessages() {
        _statusMessage.value = null
        _errorMessage.value = null
    }

    fun bindUserSession(uid: String?) {
        myTicketsJob?.cancel()
        adminObserverJobs.forEach { it.cancel() }
        adminObserverJobs = emptyList()
        _isVerifiedSuperAdmin.value = false
        if (uid.isNullOrBlank()) {
            _myTickets.value = emptyList()
            return
        }
        myTicketsJob = viewModelScope.launch {
            adminRepo.observeMySupportTickets(uid).collect { _myTickets.value = it }
        }
        viewModelScope.launch {
            val res = adminRepo.bootstrapSuperAdminClaims()
            val verified = res.getOrDefault(false) && adminRepo.isVerifiedExclusiveSuperAdmin()
            _isVerifiedSuperAdmin.value = verified
            if (verified) {
                startAdminStreams()
                refreshAdminAnalyticsAndUsers()
            }
        }
    }

    private fun startAdminStreams() {
        adminObserverJobs.forEach { it.cancel() }
        adminObserverJobs = listOf(
            viewModelScope.launch { adminRepo.observeAdminListings().collect { _allListings.value = it } },
            viewModelScope.launch { adminRepo.observeAdminReports().collect { _allReports.value = it } },
            viewModelScope.launch { adminRepo.observeAllSupportTickets().collect { _allTickets.value = it } },
            viewModelScope.launch { adminRepo.observeAdminAuditLogs().collect { _auditLogs.value = it } },
            viewModelScope.launch { adminRepo.observeNotificationCampaigns().collect { _notificationCampaigns.value = it } },
            viewModelScope.launch { adminRepo.observeLocationRequests().collect { _locationRequests.value = it } }
        )
    }

    fun refreshAdminAnalyticsAndUsers() {
        if (!_isVerifiedSuperAdmin.value) return
        viewModelScope.launch {
            _busy.value = true
            adminRepo.computeLiveDashboardMetrics()
                .onSuccess { _metrics.value = it }
                .onFailure { _errorMessage.value = it.localizedMessage }
            adminRepo.loadAdminUsers()
                .onSuccess { _users.value = it }
                .onFailure { _errorMessage.value = it.localizedMessage }
            _busy.value = false
        }
    }

    fun submitSupportTicket(
        type: SupportTicketType,
        subject: String,
        message: String,
        userName: String,
        userEmail: String,
        isArabic: Boolean,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            adminRepo.createSupportTicket(type, subject, message, userName, userEmail)
                .onSuccess {
                    _statusMessage.value = if (isArabic) "تم إرسال تذكرتك بنجاح ويمكنك متابعتها هنا" else "Support ticket submitted successfully"
                    onDone()
                }
                .onFailure { _errorMessage.value = it.localizedMessage }
            _busy.value = false
        }
    }

    fun manageUser(targetUid: String, action: String, reason: String = "", banDays: Int = 7, isArabic: Boolean = true) {
        if (!_isVerifiedSuperAdmin.value) return
        viewModelScope.launch {
            _busy.value = true
            adminRepo.manageUser(targetUid, action, reason, banDays)
                .onSuccess {
                    _statusMessage.value = if (isArabic) "تم تنفيذ الإجراء بنجاح وتسجيله في سجل التدقيق" else "User action applied and logged"
                    refreshAdminAnalyticsAndUsers()
                }
                .onFailure { _errorMessage.value = it.localizedMessage }
            _busy.value = false
        }
    }

    fun moderateListing(listingId: String, action: String, reason: String = "", isArabic: Boolean = true) {
        if (!_isVerifiedSuperAdmin.value) return
        viewModelScope.launch {
            _busy.value = true
            adminRepo.moderateListing(listingId, action, reason)
                .onSuccess {
                    _statusMessage.value = if (isArabic) "تم تحديث حالة الإعلان بنجاح" else "Listing moderation updated"
                    refreshAdminAnalyticsAndUsers()
                }
                .onFailure { _errorMessage.value = it.localizedMessage }
            _busy.value = false
        }
    }

    fun upsertCategory(category: ManagedCategory, isArabic: Boolean = true) {
        if (!_isVerifiedSuperAdmin.value) return
        viewModelScope.launch {
            _busy.value = true
            adminRepo.upsertManagedCategory(category)
                .onSuccess {
                    _statusMessage.value = if (isArabic) "تم حفظ القسم بنجاح" else "Category saved"
                }
                .onFailure { _errorMessage.value = it.localizedMessage }
            _busy.value = false
        }
    }

    fun saveAppSettings(config: AppRemoteConfig, isArabic: Boolean = true) {
        if (!_isVerifiedSuperAdmin.value) return
        viewModelScope.launch {
            _busy.value = true
            adminRepo.updateAppRemoteConfig(config)
                .onSuccess {
                    _statusMessage.value = if (isArabic) "تم حفظ إعدادات التطبيق عن بُعد" else "Remote app settings saved"
                }
                .onFailure { _errorMessage.value = it.localizedMessage }
            _busy.value = false
        }
    }

    fun saveLegalPolicies(policies: LegalPoliciesDoc, isArabic: Boolean = true) {
        if (!_isVerifiedSuperAdmin.value) return
        viewModelScope.launch {
            _busy.value = true
            adminRepo.updateLegalPolicies(policies)
                .onSuccess {
                    _statusMessage.value = if (isArabic) "تم تحديث الصفحات القانونية والسياسات" else "Legal policies updated"
                }
                .onFailure { _errorMessage.value = it.localizedMessage }
            _busy.value = false
        }
    }

    fun sendNotificationCampaign(
        target: AdminNotificationTarget,
        targetValue: String,
        titleAr: String,
        titleEn: String,
        bodyAr: String,
        bodyEn: String,
        imageUrl: String,
        deepLinkRoute: String,
        isArabic: Boolean = true
    ) {
        if (!_isVerifiedSuperAdmin.value) return
        viewModelScope.launch {
            _busy.value = true
            adminRepo.sendAdminNotification(
                target = target,
                targetValue = targetValue,
                titleAr = titleAr,
                titleEn = titleEn,
                bodyAr = bodyAr,
                bodyEn = bodyEn,
                imageUrl = imageUrl,
                deepLinkRoute = deepLinkRoute
            ).onSuccess { count ->
                _statusMessage.value = if (isArabic) "تم إرسال الإشعار إلى $count مستخدم" else "Notification sent to $count users"
            }.onFailure {
                _errorMessage.value = it.localizedMessage
            }
            _busy.value = false
        }
    }

    fun resolveReport(reportId: String, status: String, priority: String, adminNote: String, actionTaken: String, isArabic: Boolean = true) {
        if (!_isVerifiedSuperAdmin.value) return
        viewModelScope.launch {
            _busy.value = true
            adminRepo.resolveReport(reportId, status, priority, adminNote, actionTaken)
                .onSuccess {
                    _statusMessage.value = if (isArabic) "تم تحديث حالة البلاغ وتسجيل الإجراء" else "Report updated"
                }
                .onFailure { _errorMessage.value = it.localizedMessage }
            _busy.value = false
        }
    }

    fun resolveSupportTicket(ticketId: String, status: SupportTicketStatus, adminReply: String, isArabic: Boolean = true) {
        if (!_isVerifiedSuperAdmin.value) return
        viewModelScope.launch {
            _busy.value = true
            adminRepo.resolveSupportTicket(ticketId, status, adminReply)
                .onSuccess {
                    _statusMessage.value = if (isArabic) "تم إرسال الرد وتحديث تذكرة الدعم" else "Support ticket updated"
                }
                .onFailure { _errorMessage.value = it.localizedMessage }
            _busy.value = false
        }
    }

    fun reviewLocationRequest(
        request: LocationRequestRecord,
        approve: Boolean,
        adminNote: String = "",
        isArabic: Boolean = true
    ) {
        if (!_isVerifiedSuperAdmin.value) return
        viewModelScope.launch {
            _busy.value = true
            adminRepo.reviewLocationRequest(request, approve, adminNote)
                .onSuccess {
                    _statusMessage.value = if (approve) {
                        if (isArabic) "تم اعتماد المنطقة ونشرها لجميع المستخدمين" else "Area approved and published"
                    } else {
                        if (isArabic) "تم رفض طلب المنطقة وتسجيله" else "Area request rejected"
                    }
                }
                .onFailure { _errorMessage.value = it.localizedMessage }
            _busy.value = false
        }
    }
}
