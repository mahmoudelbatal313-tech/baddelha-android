package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Curated professional color themes for BADDELHA (بدّلها).
 * Each theme provides a balanced Light and Dark palette while keeping
 * BADDELHA_EMERALD (#087D70 / #172D40 / #F5B942) as the signature default.
 */
enum class BaddelhaThemePreset(
    val titleAr: String,
    val titleEn: String,
    val subtitleAr: String,
    val subtitleEn: String,
    val previewPrimary: Color,
    val previewSecondary: Color,
    val previewAccent: Color
) {
    BADDELHA_EMERALD(
        titleAr = "زمرد بدّلها",
        titleEn = "Baddelha Emerald",
        subtitleAr = "الهوية الأصلية",
        subtitleEn = "Signature Brand",
        previewPrimary = Color(0xFF087D70),
        previewSecondary = Color(0xFF172D40),
        previewAccent = Color(0xFFF5B942)
    ),
    ROYAL_NILE(
        titleAr = "النيل الملكي",
        titleEn = "Royal Nile",
        subtitleAr = "أزرق ملكي وذهبي",
        subtitleEn = "Deep Sapphire & Gold",
        previewPrimary = Color(0xFF1B4D7E),
        previewSecondary = Color(0xFF0F253E),
        previewAccent = Color(0xFFE9A825)
    ),
    DESERT_AMBER(
        titleAr = "رمال الصحراء",
        titleEn = "Desert Amber",
        subtitleAr = "تيراكوتا دافئ وكهرمان",
        subtitleEn = "Warm Terracotta",
        previewPrimary = Color(0xFFB55239),
        previewSecondary = Color(0xFF2E221E),
        previewAccent = Color(0xFFE09F24)
    ),
    ALEXANDRIA_AZURE(
        titleAr = "بحر الإسكندرية",
        titleEn = "Alexandria Azure",
        subtitleAr = "أزرق متوسطي وفيروزي",
        subtitleEn = "Mediterranean Cobalt",
        previewPrimary = Color(0xFF1E56A0),
        previewSecondary = Color(0xFF152C5B),
        previewAccent = Color(0xFF1CA7A0)
    ),
    CAIRO_NOIR(
        titleAr = "كلاسيك كايرو",
        titleEn = "Cairo Luxury",
        subtitleAr = "أوبسيديان وذهب فخم",
        subtitleEn = "Obsidian & Champagne",
        previewPrimary = Color(0xFF2B3A4A),
        previewSecondary = Color(0xFF121922),
        previewAccent = Color(0xFFD4AF37)
    );

    fun title(isArabic: Boolean): String = if (isArabic) titleAr else titleEn
    fun subtitle(isArabic: Boolean): String = if (isArabic) subtitleAr else subtitleEn

    companion object {
        fun fromRaw(raw: String?): BaddelhaThemePreset =
            entries.firstOrNull { it.name == raw } ?: BADDELHA_EMERALD
    }
}

@Immutable
data class BaddelhaPalette(
    val isDark: Boolean,
    val primary: Color,
    val primaryDark: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val accent: Color,
    val accentContainer: Color,
    val onAccent: Color,
    val onAccentSolid: Color = Color(0xFF1F1500),
    val donationBackground: Color,
    val donationAccent: Color,
    val donationOnContainer: Color,
    val donationRose: Color = if (isDark) Color(0xFFFB7185) else Color(0xFFB82D49),
    val donationRoseContainer: Color = if (isDark) Color(0xFF3A1A22) else Color(0xFFFCE8EC),
    val headerGradientStart: Color,
    val headerGradientEnd: Color,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val outline: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val statusSuccess: Color,
    val statusSuccessContainer: Color,
    val statusWarning: Color,
    val statusWarningContainer: Color,
    val statusDanger: Color,
    val statusDangerContainer: Color
)

/**
 * Official BADDELHA signature brand colors:
 * - Primary Emerald Teal: #087D70
 * - Secondary Deep Navy: #172D40
 * - Accent Warm Gold: #F5B942
 * - Soft Mint Surface/Container: #E8F5EE
 */
val BaddelhaBrandPrimary = Color(0xFF087D70)
val BaddelhaBrandSecondary = Color(0xFF172D40)
val BaddelhaBrandAccent = Color(0xFFF5B942)
val BaddelhaBrandSoftMint = Color(0xFFE8F5EE)

fun paletteFor(preset: BaddelhaThemePreset, darkTheme: Boolean): BaddelhaPalette {
    return when (preset) {
        BaddelhaThemePreset.BADDELHA_EMERALD -> if (!darkTheme) {
            BaddelhaPalette(
                isDark = false,
                primary = BaddelhaBrandPrimary,
                primaryDark = Color(0xFF055A50),
                onPrimary = Color(0xFFFFFFFF),
                primaryContainer = BaddelhaBrandSoftMint,
                onPrimaryContainer = Color(0xFF053B34),
                secondary = BaddelhaBrandSecondary,
                onSecondary = Color(0xFFFFFFFF),
                secondaryContainer = Color(0xFFD6E3F0),
                onSecondaryContainer = Color(0xFF0A1B29),
                accent = BaddelhaBrandAccent,
                accentContainer = Color(0xFFFFF1CE),
                onAccent = Color(0xFF2B1D00),
                donationBackground = BaddelhaBrandSoftMint,
                donationAccent = Color(0xFF1B8A5A),
                donationOnContainer = Color(0xFF0B3D26),
                headerGradientStart = Color(0xFF0A9384),
                headerGradientEnd = Color(0xFF065E54),
                background = Color(0xFFF5F7FA),
                surface = Color(0xFFFFFFFF),
                surfaceVariant = Color(0xFFE9EEF2),
                outline = Color(0xFFCFD8DF),
                textPrimary = BaddelhaBrandSecondary,
                textSecondary = Color(0xFF546878),
                statusSuccess = Color(0xFF15803D),
                statusSuccessContainer = Color(0xFFDCFCE7),
                statusWarning = Color(0xFFD97706),
                statusWarningContainer = Color(0xFFFEF3C7),
                statusDanger = Color(0xFFDC2626),
                statusDangerContainer = Color(0xFFFEE2E2)
            )
        } else {
            BaddelhaPalette(
                isDark = true,
                primary = Color(0xFF2EC4B6),
                primaryDark = Color(0xFF0A665C),
                onPrimary = Color(0xFF00201C),
                primaryContainer = Color(0xFF103A36),
                onPrimaryContainer = Color(0xFFB8F2EA),
                secondary = Color(0xFF1F3B54),
                onSecondary = Color(0xFFFFFFFF),
                secondaryContainer = Color(0xFF1D3347),
                onSecondaryContainer = Color(0xFFD9E8F6),
                accent = Color(0xFFF7C55A),
                accentContainer = Color(0xFF3E3012),
                onAccent = Color(0xFFFFE7A8),
                donationBackground = Color(0xFF102A22),
                donationAccent = Color(0xFF34D399),
                donationOnContainer = Color(0xFFA7F3D0),
                headerGradientStart = Color(0xFF0B6E63),
                headerGradientEnd = Color(0xFF093B3B),
                background = Color(0xFF0B141C),
                surface = Color(0xFF12202C),
                surfaceVariant = Color(0xFF1B2E3E),
                outline = Color(0xFF2D465C),
                textPrimary = Color(0xFFF1F6FA),
                textSecondary = Color(0xFFA8BAC9),
                statusSuccess = Color(0xFF4ADE80),
                statusSuccessContainer = Color(0xFF113522),
                statusWarning = Color(0xFFFBBF24),
                statusWarningContainer = Color(0xFF3C2B0C),
                statusDanger = Color(0xFFF87171),
                statusDangerContainer = Color(0xFF3E1518)
            )
        }

        BaddelhaThemePreset.ROYAL_NILE -> if (!darkTheme) {
            BaddelhaPalette(
                isDark = false,
                primary = Color(0xFF1B4D7E),
                primaryDark = Color(0xFF123559),
                onPrimary = Color(0xFFFFFFFF),
                primaryContainer = Color(0xFFD4E6FA),
                onPrimaryContainer = Color(0xFF08223C),
                secondary = Color(0xFF0F253E),
                onSecondary = Color(0xFFFFFFFF),
                secondaryContainer = Color(0xFFD8E4F2),
                onSecondaryContainer = Color(0xFF091A2E),
                accent = Color(0xFFE9A825),
                accentContainer = Color(0xFFFFF0C7),
                onAccent = Color(0xFF2B1C00),
                donationBackground = Color(0xFFE7F5EF),
                donationAccent = Color(0xFF178556),
                donationOnContainer = Color(0xFF0A3A24),
                headerGradientStart = Color(0xFF235F99),
                headerGradientEnd = Color(0xFF113358),
                background = Color(0xFFF4F7FB),
                surface = Color(0xFFFFFFFF),
                surfaceVariant = Color(0xFFE7EDF5),
                outline = Color(0xFFCBD6E4),
                textPrimary = Color(0xFF0F253E),
                textSecondary = Color(0xFF4F6278),
                statusSuccess = Color(0xFF15803D),
                statusSuccessContainer = Color(0xFFDCFCE7),
                statusWarning = Color(0xFFD97706),
                statusWarningContainer = Color(0xFFFEF3C7),
                statusDanger = Color(0xFFDC2626),
                statusDangerContainer = Color(0xFFFEE2E2)
            )
        } else {
            BaddelhaPalette(
                isDark = true,
                primary = Color(0xFF5FA8E6),
                primaryDark = Color(0xFF1A4B7A),
                onPrimary = Color(0xFF041C33),
                primaryContainer = Color(0xFF143150),
                onPrimaryContainer = Color(0xFFCDE5FF),
                secondary = Color(0xFF1C3554),
                onSecondary = Color(0xFFFFFFFF),
                secondaryContainer = Color(0xFF1A2D46),
                onSecondaryContainer = Color(0xFFD6E6FA),
                accent = Color(0xFFF4BE49),
                accentContainer = Color(0xFF3E2F10),
                onAccent = Color(0xFFFFE5A1),
                donationBackground = Color(0xFF102A22),
                donationAccent = Color(0xFF34D399),
                donationOnContainer = Color(0xFFA7F3D0),
                headerGradientStart = Color(0xFF1B4C7D),
                headerGradientEnd = Color(0xFF0E2644),
                background = Color(0xFF0A121D),
                surface = Color(0xFF111D2D),
                surfaceVariant = Color(0xFF1A2B41),
                outline = Color(0xFF2B4361),
                textPrimary = Color(0xFFF0F5FC),
                textSecondary = Color(0xFFA5B8CE),
                statusSuccess = Color(0xFF4ADE80),
                statusSuccessContainer = Color(0xFF113522),
                statusWarning = Color(0xFFFBBF24),
                statusWarningContainer = Color(0xFF3C2B0C),
                statusDanger = Color(0xFFF87171),
                statusDangerContainer = Color(0xFF3E1518)
            )
        }

        BaddelhaThemePreset.DESERT_AMBER -> if (!darkTheme) {
            BaddelhaPalette(
                isDark = false,
                primary = Color(0xFFB55239),
                primaryDark = Color(0xFF8A3925),
                onPrimary = Color(0xFFFFFFFF),
                primaryContainer = Color(0xFFFBE0D8),
                onPrimaryContainer = Color(0xFF3D1308),
                secondary = Color(0xFF2E221E),
                onSecondary = Color(0xFFFFFFFF),
                secondaryContainer = Color(0xFFEBE0DC),
                onSecondaryContainer = Color(0xFF241915),
                accent = Color(0xFFE09F24),
                accentContainer = Color(0xFFFFF0C8),
                onAccent = Color(0xFF2D1D00),
                donationBackground = Color(0xFFE9F5EC),
                donationAccent = Color(0xFF237A4B),
                donationOnContainer = Color(0xFF0E3820),
                headerGradientStart = Color(0xFFC86045),
                headerGradientEnd = Color(0xFF8C3924),
                background = Color(0xFFFAF6F2),
                surface = Color(0xFFFFFFFF),
                surfaceVariant = Color(0xFFF1E9E2),
                outline = Color(0xFFDDD0C6),
                textPrimary = Color(0xFF2E221E),
                textSecondary = Color(0xFF6B5A53),
                statusSuccess = Color(0xFF15803D),
                statusSuccessContainer = Color(0xFFDCFCE7),
                statusWarning = Color(0xFFD97706),
                statusWarningContainer = Color(0xFFFEF3C7),
                statusDanger = Color(0xFFDC2626),
                statusDangerContainer = Color(0xFFFEE2E2)
            )
        } else {
            BaddelhaPalette(
                isDark = true,
                primary = Color(0xFFEA8A71),
                primaryDark = Color(0xFF913E29),
                onPrimary = Color(0xFF381006),
                primaryContainer = Color(0xFF4A2117),
                onPrimaryContainer = Color(0xFFFFDCD2),
                secondary = Color(0xFF43322B),
                onSecondary = Color(0xFFFFFFFF),
                secondaryContainer = Color(0xFF352722),
                onSecondaryContainer = Color(0xFFF2E4DE),
                accent = Color(0xFFF2B94B),
                accentContainer = Color(0xFF402F0E),
                onAccent = Color(0xFFFFE5A6),
                donationBackground = Color(0xFF122B1F),
                donationAccent = Color(0xFF4ADE80),
                donationOnContainer = Color(0xFFBBF7D0),
                headerGradientStart = Color(0xFF9C422B),
                headerGradientEnd = Color(0xFF542216),
                background = Color(0xFF15100E),
                surface = Color(0xFF1F1815),
                surfaceVariant = Color(0xFF2C221E),
                outline = Color(0xFF4A3A33),
                textPrimary = Color(0xFFFAF3EE),
                textSecondary = Color(0xFFC6B5AC),
                statusSuccess = Color(0xFF4ADE80),
                statusSuccessContainer = Color(0xFF113522),
                statusWarning = Color(0xFFFBBF24),
                statusWarningContainer = Color(0xFF3C2B0C),
                statusDanger = Color(0xFFF87171),
                statusDangerContainer = Color(0xFF3E1518)
            )
        }

        BaddelhaThemePreset.ALEXANDRIA_AZURE -> if (!darkTheme) {
            BaddelhaPalette(
                isDark = false,
                primary = Color(0xFF1E56A0),
                primaryDark = Color(0xFF133B73),
                onPrimary = Color(0xFFFFFFFF),
                primaryContainer = Color(0xFFD6E6FF),
                onPrimaryContainer = Color(0xFF072146),
                secondary = Color(0xFF152C5B),
                onSecondary = Color(0xFFFFFFFF),
                secondaryContainer = Color(0xFFD9E3F5),
                onSecondaryContainer = Color(0xFF0A1A3A),
                accent = Color(0xFF1CA7A0),
                accentContainer = Color(0xFFD1F5F2),
                onAccent = Color(0xFF042D2B),
                onAccentSolid = Color(0xFF042D2B),
                donationBackground = Color(0xFFE7F6F0),
                donationAccent = Color(0xFF158A5E),
                donationOnContainer = Color(0xFF093E2A),
                headerGradientStart = Color(0xFF2567BE),
                headerGradientEnd = Color(0xFF143C77),
                background = Color(0xFFF3F7FC),
                surface = Color(0xFFFFFFFF),
                surfaceVariant = Color(0xFFE6EEF8),
                outline = Color(0xFFC9D6EA),
                textPrimary = Color(0xFF152C5B),
                textSecondary = Color(0xFF4E6282),
                statusSuccess = Color(0xFF15803D),
                statusSuccessContainer = Color(0xFFDCFCE7),
                statusWarning = Color(0xFFD97706),
                statusWarningContainer = Color(0xFFFEF3C7),
                statusDanger = Color(0xFFDC2626),
                statusDangerContainer = Color(0xFFFEE2E2)
            )
        } else {
            BaddelhaPalette(
                isDark = true,
                primary = Color(0xFF6DA7F5),
                primaryDark = Color(0xFF1C4F94),
                onPrimary = Color(0xFF041C3D),
                primaryContainer = Color(0xFF16325C),
                onPrimaryContainer = Color(0xFFD4E6FF),
                secondary = Color(0xFF20386B),
                onSecondary = Color(0xFFFFFFFF),
                secondaryContainer = Color(0xFF1B2E54),
                onSecondaryContainer = Color(0xFFD8E5FF),
                accent = Color(0xFF45D2CA),
                accentContainer = Color(0xFF103C3A),
                onAccent = Color(0xFFB9F7F3),
                onAccentSolid = Color(0xFF042D2B),
                donationBackground = Color(0xFF0F2B23),
                donationAccent = Color(0xFF34D399),
                donationOnContainer = Color(0xFFA7F3D0),
                headerGradientStart = Color(0xFF1F549B),
                headerGradientEnd = Color(0xFF102A54),
                background = Color(0xFF0A111F),
                surface = Color(0xFF111C30),
                surfaceVariant = Color(0xFF1A2945),
                outline = Color(0xFF2B416B),
                textPrimary = Color(0xFFEEF4FF),
                textSecondary = Color(0xFFA2B5D4),
                statusSuccess = Color(0xFF4ADE80),
                statusSuccessContainer = Color(0xFF113522),
                statusWarning = Color(0xFFFBBF24),
                statusWarningContainer = Color(0xFF3C2B0C),
                statusDanger = Color(0xFFF87171),
                statusDangerContainer = Color(0xFF3E1518)
            )
        }

        BaddelhaThemePreset.CAIRO_NOIR -> if (!darkTheme) {
            BaddelhaPalette(
                isDark = false,
                primary = Color(0xFF2B3A4A),
                primaryDark = Color(0xFF18222D),
                onPrimary = Color(0xFFFFFFFF),
                primaryContainer = Color(0xFFDFE5EC),
                onPrimaryContainer = Color(0xFF121A23),
                secondary = Color(0xFF121922),
                onSecondary = Color(0xFFFFFFFF),
                secondaryContainer = Color(0xFFE2E6EB),
                onSecondaryContainer = Color(0xFF0F141B),
                accent = Color(0xFFD4AF37),
                accentContainer = Color(0xFFFAF0CE),
                onAccent = Color(0xFF2D2300),
                donationBackground = Color(0xFFE9F4EE),
                donationAccent = Color(0xFF1C7E54),
                donationOnContainer = Color(0xFF0B3A25),
                headerGradientStart = Color(0xFF354759),
                headerGradientEnd = Color(0xFF161F29),
                background = Color(0xFFF6F6F4),
                surface = Color(0xFFFFFFFF),
                surfaceVariant = Color(0xFFECECE8),
                outline = Color(0xFFD4D7DC),
                textPrimary = Color(0xFF151E28),
                textSecondary = Color(0xFF566270),
                statusSuccess = Color(0xFF15803D),
                statusSuccessContainer = Color(0xFFDCFCE7),
                statusWarning = Color(0xFFD97706),
                statusWarningContainer = Color(0xFFFEF3C7),
                statusDanger = Color(0xFFDC2626),
                statusDangerContainer = Color(0xFFFEE2E2)
            )
        } else {
            BaddelhaPalette(
                isDark = true,
                primary = Color(0xFFE3C059),
                primaryDark = Color(0xFF8C7120),
                onPrimary = Color(0xFF1E1600),
                primaryContainer = Color(0xFF382E14),
                onPrimaryContainer = Color(0xFFFFEAB0),
                secondary = Color(0xFF232E3B),
                onSecondary = Color(0xFFFFFFFF),
                secondaryContainer = Color(0xFF1D2530),
                onSecondaryContainer = Color(0xFFE3E8EE),
                accent = Color(0xFFE3C059),
                accentContainer = Color(0xFF3B3014),
                onAccent = Color(0xFFFFEBB5),
                donationBackground = Color(0xFF122820),
                donationAccent = Color(0xFF34D399),
                donationOnContainer = Color(0xFFA7F3D0),
                headerGradientStart = Color(0xFF273340),
                headerGradientEnd = Color(0xFF121820),
                background = Color(0xFF0C0F14),
                surface = Color(0xFF141921),
                surfaceVariant = Color(0xFF1E2530),
                outline = Color(0xFF323D4D),
                textPrimary = Color(0xFFF4F6F8),
                textSecondary = Color(0xFFAAB4C0),
                statusSuccess = Color(0xFF4ADE80),
                statusSuccessContainer = Color(0xFF113522),
                statusWarning = Color(0xFFFBBF24),
                statusWarningContainer = Color(0xFF3C2B0C),
                statusDanger = Color(0xFFF87171),
                statusDangerContainer = Color(0xFF3E1518)
            )
        }
    }
}

val LocalBaddelhaPalette = staticCompositionLocalOf {
    paletteFor(BaddelhaThemePreset.BADDELHA_EMERALD, darkTheme = false)
}

// Always-crisp pure white for text/icons placed on saturated brand containers
val BaddelhaWhite = Color(0xFFFFFFFF)

// Reactive Theme-Aware Semantic Tokens (automatically update across all 16 UI screens
// whenever the user switches between any of the 5 themes or toggles Dark/Light mode!)
val BaddelhaPrimary: Color
    @Composable @ReadOnlyComposable get() = LocalBaddelhaPalette.current.primary

val BaddelhaPrimaryDark: Color
    @Composable @ReadOnlyComposable get() = LocalBaddelhaPalette.current.primaryDark

val BaddelhaPrimaryContainer: Color
    @Composable @ReadOnlyComposable get() = LocalBaddelhaPalette.current.primaryContainer

val BaddelhaOnPrimaryContainer: Color
    @Composable @ReadOnlyComposable get() = LocalBaddelhaPalette.current.onPrimaryContainer

val BaddelhaSecondary: Color
    @Composable @ReadOnlyComposable get() = LocalBaddelhaPalette.current.secondary

val BaddelhaSecondaryContainer: Color
    @Composable @ReadOnlyComposable get() = LocalBaddelhaPalette.current.secondaryContainer

val BaddelhaOnSecondaryContainer: Color
    @Composable @ReadOnlyComposable get() = LocalBaddelhaPalette.current.onSecondaryContainer

val BaddelhaAccent: Color
    @Composable @ReadOnlyComposable get() = LocalBaddelhaPalette.current.accent

val BaddelhaAccentContainer: Color
    @Composable @ReadOnlyComposable get() = LocalBaddelhaPalette.current.accentContainer

val BaddelhaOnAccent: Color
    @Composable @ReadOnlyComposable get() = LocalBaddelhaPalette.current.onAccent

val BaddelhaOnAccentSolid: Color
    @Composable @ReadOnlyComposable get() = LocalBaddelhaPalette.current.onAccentSolid

val DonationBackground: Color
    @Composable @ReadOnlyComposable get() = LocalBaddelhaPalette.current.donationBackground

val DonationAccent: Color
    @Composable @ReadOnlyComposable get() = LocalBaddelhaPalette.current.donationAccent

val DonationOnContainer: Color
    @Composable @ReadOnlyComposable get() = LocalBaddelhaPalette.current.donationOnContainer

val BaddelhaRose: Color
    @Composable @ReadOnlyComposable get() = LocalBaddelhaPalette.current.donationRose

val BaddelhaRoseContainer: Color
    @Composable @ReadOnlyComposable get() = LocalBaddelhaPalette.current.donationRoseContainer

val BaddelhaHeaderStart: Color
    @Composable @ReadOnlyComposable get() = LocalBaddelhaPalette.current.headerGradientStart

val BaddelhaHeaderEnd: Color
    @Composable @ReadOnlyComposable get() = LocalBaddelhaPalette.current.headerGradientEnd

val BaddelhaBackground: Color
    @Composable @ReadOnlyComposable get() = LocalBaddelhaPalette.current.background

val BaddelhaSurfaceVariant: Color
    @Composable @ReadOnlyComposable get() = LocalBaddelhaPalette.current.surfaceVariant

val BaddelhaOutline: Color
    @Composable @ReadOnlyComposable get() = LocalBaddelhaPalette.current.outline

val BaddelhaTextPrimary: Color
    @Composable @ReadOnlyComposable get() = LocalBaddelhaPalette.current.textPrimary

val BaddelhaTextSecondary: Color
    @Composable @ReadOnlyComposable get() = LocalBaddelhaPalette.current.textSecondary

val StatusSuccess: Color
    @Composable @ReadOnlyComposable get() = LocalBaddelhaPalette.current.statusSuccess

val StatusSuccessContainer: Color
    @Composable @ReadOnlyComposable get() = LocalBaddelhaPalette.current.statusSuccessContainer

val StatusWarning: Color
    @Composable @ReadOnlyComposable get() = LocalBaddelhaPalette.current.statusWarning

val StatusWarningContainer: Color
    @Composable @ReadOnlyComposable get() = LocalBaddelhaPalette.current.statusWarningContainer

val StatusDanger: Color
    @Composable @ReadOnlyComposable get() = LocalBaddelhaPalette.current.statusDanger

val StatusDangerContainer: Color
    @Composable @ReadOnlyComposable get() = LocalBaddelhaPalette.current.statusDangerContainer
