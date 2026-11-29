package com.example.data

import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.example.R

/**
 * Clean environment separation (Development / Staging / Production) without adding Gradle productFlavors.
 *
 * Includes a fail-closed Staging Isolation Guard that blocks Debug/UAT builds from ever connecting
 * to a Production Firebase project by mistake.
 */
enum class RuntimeEnvironment(
    val envKey: String,
    val labelAr: String,
    val labelEn: String,
    val crashlyticsEnabledByDefault: Boolean,
    val appCheckEnforced: Boolean,
    val publicWebOriginPlaceholder: String
) {
    DEVELOPMENT(
        envKey = "development",
        labelAr = "بيئة التطوير (Development)",
        labelEn = "Development",
        crashlyticsEnabledByDefault = false,
        appCheckEnforced = false,
        publicWebOriginPlaceholder = "https://dev.YOUR_VERIFIED_DOMAIN"
    ),
    STAGING(
        envKey = "staging",
        labelAr = "بيئة الاختبار (Staging)",
        labelEn = "Staging",
        crashlyticsEnabledByDefault = true,
        appCheckEnforced = true,
        publicWebOriginPlaceholder = "https://staging.YOUR_VERIFIED_DOMAIN"
    ),
    PRODUCTION(
        envKey = "production",
        labelAr = "بيئة الإنتاج (Production)",
        labelEn = "Production",
        crashlyticsEnabledByDefault = true,
        appCheckEnforced = true,
        publicWebOriginPlaceholder = "https://YOUR_VERIFIED_DOMAIN"
    )
}

data class EnvironmentIsolationResult(
    val allowed: Boolean,
    val resolvedEnvironment: RuntimeEnvironment,
    val projectId: String,
    val reasonAr: String = "",
    val reasonEn: String = ""
)

object AppEnvironment {
    private fun configuredProjects(): Map<String, RuntimeEnvironment> = runCatching {
        val res = FirebaseApp.getInstance().applicationContext.resources
        val entries = listOf(
            res.getString(R.string.firebase_development_project_id).trim() to RuntimeEnvironment.DEVELOPMENT,
            res.getString(R.string.firebase_staging_project_id).trim() to RuntimeEnvironment.STAGING,
            res.getString(R.string.firebase_production_project_id).trim() to RuntimeEnvironment.PRODUCTION
        ).filter { it.first.isNotBlank() }
        if (entries.map { it.first }.distinct().size != entries.size) emptyMap() else entries.toMap()
    }.getOrDefault(emptyMap())

    fun resolveEnvironmentForProjectId(projectId: String?, isDebug: Boolean = BuildConfig.DEBUG): RuntimeEnvironment =
        configuredProjects()[projectId?.trim().orEmpty()] ?: RuntimeEnvironment.PRODUCTION

    fun validateProjectIsolation(projectId: String?, isDebug: Boolean = BuildConfig.DEBUG, allowedProjects: Map<String, RuntimeEnvironment> = configuredProjects()): EnvironmentIsolationResult {
        val id = projectId?.trim().orEmpty()
        val env = allowedProjects[id]
        val allowed = id.isNotBlank() && env != null && (if (isDebug) env != RuntimeEnvironment.PRODUCTION else env != RuntimeEnvironment.DEVELOPMENT)
        return EnvironmentIsolationResult(allowed, env ?: RuntimeEnvironment.PRODUCTION, id,
            if (allowed) "" else "تم حظر مشروع Firebase غير المعتمد ($id). اضبط معرفات البيئة في firebase_applet_config.xml.",
            if (allowed) "" else "Blocked unapproved Firebase project ($id). Configure explicit environment IDs in firebase_applet_config.xml.")
    }

    fun currentFirebaseProjectId(): String {
        return runCatching { FirebaseApp.getInstance().options.projectId.orEmpty() }
            .getOrDefault("")
    }

    fun validateCurrentFirebaseIsolation(): EnvironmentIsolationResult =
        validateProjectIsolation(currentFirebaseProjectId(), BuildConfig.DEBUG)

    val current: RuntimeEnvironment
        get() = resolveEnvironmentForProjectId(currentFirebaseProjectId(), BuildConfig.DEBUG)

    val isDevelopment: Boolean
        get() = current == RuntimeEnvironment.DEVELOPMENT
}
