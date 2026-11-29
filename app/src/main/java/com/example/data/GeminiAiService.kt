package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class AiListingSuggestion(
    val suggestedCategoryId: String,
    val improvedTitle: String,
    val improvedDescription: String,
    val suggestedExchangeIdeas: List<String>,
    val advisoryDisclaimer: String,
    val suggestedCondition: ItemCondition? = null
)

data class AiMatchAdvice(
    val summary: String,
    val negotiationTips: List<String>,
    val advisoryDisclaimer: String
)

data class AiFairTradeEvaluation(
    val fairnessScore: Int,
    val verdictLabel: String,
    val reasoning: String,
    val bridgeSuggestion: String,
    val advisoryDisclaimer: String
)

data class AiModerationResult(
    val allowed: Boolean,
    val containsPrivateContactInfo: Boolean,
    val warningMessage: String
)

/**
 * Runtime cost-control guard for Gemini AI calls:
 * - Respects Admin Remote Config toggle (`aiAssistantEnabled`)
 * - Enforces per-user cooldown (`aiCooldownSeconds`) and daily call cap (`aiDailyLimitPerUser`)
 *   to prevent accidental or abusive external AI spend.
 */
object AiCostController {
    private const val DAY_WINDOW_MS = 24L * 60L * 60L * 1000L

    @Volatile
    var aiEnabled: Boolean = true
        private set

    @Volatile
    var dailyLimit: Int = 10
        private set

    @Volatile
    var cooldownSeconds: Int = 10
        private set

    private var windowStartMs: Long = 0L
    private var usedInWindow: Int = 0
    private var lastCallMs: Long = 0L

    fun updateFromConfig(config: AppRemoteConfig) {
        aiEnabled = config.aiAssistantEnabled
        dailyLimit = config.aiDailyLimitPerUser.coerceIn(0, 50)
        cooldownSeconds = config.aiCooldownSeconds.coerceIn(3, 120)
    }

    @Synchronized
    fun configureForTesting(enabled: Boolean, dailyLimit: Int, cooldownSeconds: Int) {
        this.aiEnabled = enabled
        this.dailyLimit = dailyLimit.coerceIn(0, 50)
        this.cooldownSeconds = cooldownSeconds.coerceIn(0, 120)
        this.windowStartMs = 0L
        this.usedInWindow = 0
        this.lastCallMs = 0L
    }

    @Synchronized
    fun tryConsumeQuota(nowMs: Long = System.currentTimeMillis(), isArabic: Boolean = true): String? {
        if (!aiEnabled || dailyLimit <= 0) {
            return if (isArabic) {
                "المساعد الذكي متوقف مؤقتاً لتوفير تكاليف التشغيل. يمكنك المتابعة يدوياً بكل سهولة."
            } else {
                "AI assistant is temporarily paused to control operating costs. You can continue manually."
            }
        }
        if (windowStartMs == 0L || (nowMs - windowStartMs) >= DAY_WINDOW_MS) {
            windowStartMs = nowMs
            usedInWindow = 0
        }
        if (usedInWindow >= dailyLimit) {
            return if (isArabic) {
                "وصلت إلى الحد اليومي لاستخدام المساعد الذكي ($dailyLimit طلبات/يوم). يمكنك المتابعة يدوياً."
            } else {
                "You reached today's AI assistant limit ($dailyLimit requests/day). You can continue manually."
            }
        }
        val cooldownMs = cooldownSeconds * 1000L
        if (lastCallMs > 0L && (nowMs - lastCallMs) < cooldownMs) {
            val waitSec = ((cooldownMs - (nowMs - lastCallMs) + 999L) / 1000L).coerceAtLeast(1L)
            return if (isArabic) {
                "يرجى الانتظار $waitSec ثانية قبل إرسال طلب جديد للمساعد الذكي."
            } else {
                "Please wait ${waitSec}s before sending another AI request."
            }
        }
        usedInWindow += 1
        lastCallMs = nowMs
        return null
    }

    @Synchronized
    fun canRunBackgroundModeration(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!aiEnabled || dailyLimit <= 0) return false
        if (windowStartMs == 0L || (nowMs - windowStartMs) >= DAY_WINDOW_MS) {
            windowStartMs = nowMs
            usedInWindow = 0
        }
        if (usedInWindow >= dailyLimit) return false
        usedInWindow += 1
        return true
    }
}

class GeminiAiService {
    companion object {
        private const val TAG = "GeminiAiService"
        private const val MODEL_NAME = "gemini-3.8-flash"
        private const val TIMEOUT_MS = 60_000L
    }

    private val listingAssistSchema = Schema.obj(
        properties = mapOf(
            "suggestedCategoryId" to Schema.enumeration(
                values = MarketplaceCategories.activeCategories.map { it.id },
                description = "Best matching Baddelha active category ID"
            ),
            "suggestedCondition" to Schema.enumeration(
                values = ItemCondition.entries.map { it.name },
                description = "Estimated item condition"
            ),
            "improvedTitle" to Schema.string(description = "Clear concise marketplace title"),
            "improvedDescription" to Schema.string(description = "Helpful structured item description without exposing private address or phone"),
            "suggestedExchangeIdeas" to Schema.array(
                items = Schema.string(),
                description = "2 to 4 realistic barter swap ideas in the requested language"
            )
        )
    )

    private val listingAssistModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                maxOutputTokens = 1024
                responseMimeType = "application/json"
                responseSchema = listingAssistSchema
            }
        )
    }

    private val matchAdviceSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(description = "Short friendly barter or purchase-offer strategy advice"),
            "negotiationTips" to Schema.array(
                items = Schema.string(),
                description = "3 practical safe Egyptian marketplace negotiation and meetup tips"
            )
        )
    )

    private val matchAdviceModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                maxOutputTokens = 1024
                responseMimeType = "application/json"
                responseSchema = matchAdviceSchema
            }
        )
    }

    private val fairTradeSchema = Schema.obj(
        properties = mapOf(
            "fairnessScore" to Schema.integer(description = "0 to 100 barter fairness score"),
            "verdictLabel" to Schema.string(description = "Short 2-4 word verdict label"),
            "reasoning" to Schema.string(description = "Concise 2-sentence explanation comparing item values and utility in Egypt"),
            "bridgeSuggestion" to Schema.string(description = "Optional small item or condition tip to balance the swap fairly")
        )
    )

    private val fairTradeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                maxOutputTokens = 1024
                responseMimeType = "application/json"
                responseSchema = fairTradeSchema
            }
        )
    }

    private val moderationSchema = Schema.obj(
        properties = mapOf(
            "allowed" to Schema.boolean(description = "False if listing involves weapons, drugs, illegal items, explicit scams, or prohibited goods"),
            "containsPrivateContactInfo" to Schema.boolean(description = "True if phone number, WhatsApp, personal email, or exact home address is exposed"),
            "warningMessage" to Schema.string(description = "Short friendly explanation in requested language if blocked or warning needed, empty if clean")
        )
    )

    private val moderationModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                maxOutputTokens = 1024
                responseMimeType = "application/json"
                responseSchema = moderationSchema
            }
        )
    }

    suspend fun assistListingCreation(
        rawTitle: String,
        rawNotes: String,
        mode: ListingMode,
        isArabic: Boolean
    ): Result<AiListingSuggestion> {
        AiCostController.tryConsumeQuota(isArabic = isArabic)?.let { msg ->
            return Result.failure(IllegalStateException(msg))
        }
        val langPrompt = if (isArabic) "Egyptian Arabic" else "English"
        val prompt = """
            You are an assistant for Baddelha (بدّلها), an Egyptian barter, buyer-offer, and donation marketplace.
            Respond strictly in $langPrompt.
            Analyze the user's draft item and return:
            - suggestedCategoryId (must be one of the active allowed categories including real_estate; never cars)
            - suggestedCondition (NEW, LIKE_NEW, GOOD, or FAIR)
            - improvedTitle (clear, honest, max 90 chars)
            - improvedDescription (concise, polite, highlights condition and completeness, never includes home addresses or phone numbers)
            - suggestedExchangeIdeas (3 fair barter ideas suitable for Egypt; if mode is FREE_DONATION, suggest who could benefit most)
            Never present any monetary figure as a certified or guaranteed valuation.

            Draft Title: $rawTitle
            Draft Notes: $rawNotes
            Listing Mode: ${mode.name}
        """.trimIndent()

        return try {
            val response = withTimeout(TIMEOUT_MS) {
                listingAssistModel.generateContent(prompt)
            }
            parseListingSuggestion(response.text, rawTitle, rawNotes, isArabic)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI listing assistance timed out", e)
            Result.failure(
                Exception(
                    if (isArabic) "انتهت مهلة المساعد الذكي، يرجى المحاولة مرة أخرى."
                    else "AI assistant timed out after 60 seconds. Please try again."
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI listing assistance failed", e)
            Result.failure(e)
        }
    }

    /**
     * Multimodal Gemini Vision photo analyzer: inspects an uploaded item photo and
     * automatically drafts the title, description, category, condition, and barter ideas.
     */
    suspend fun analyzePhotoForListing(
        bitmap: Bitmap,
        mode: ListingMode,
        isArabic: Boolean
    ): Result<AiListingSuggestion> {
        AiCostController.tryConsumeQuota(isArabic = isArabic)?.let { msg ->
            return Result.failure(IllegalStateException(msg))
        }
        val langPrompt = if (isArabic) "Egyptian Arabic" else "English"
        val promptText = """
            You are a visual marketplace assistant for Baddelha (بدّلها) in Egypt.
            Respond strictly in $langPrompt.
            Inspect the attached item photo carefully and produce:
            - suggestedCategoryId (choose best active category including real_estate; never cars)
            - suggestedCondition (NEW, LIKE_NEW, GOOD, or FAIR based on visible wear)
            - improvedTitle (clear, accurate, concise title max 80 chars describing the visible product)
            - improvedDescription (honest 2-3 sentence description highlighting visible features, color, and condition without inventing accessories not shown)
            - suggestedExchangeIdeas (3 realistic barter ideas in Egypt; or if FREE_DONATION, who benefits most)
            Never claim any monetary price as certified.
            Listing Mode: ${mode.name}
        """.trimIndent()

        return try {
            val inputContent = content {
                image(bitmap)
                text(promptText)
            }
            val response = withTimeout(TIMEOUT_MS) {
                listingAssistModel.generateContent(inputContent)
            }
            parseListingSuggestion(response.text, "", "", isArabic)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI photo analysis timed out", e)
            Result.failure(
                Exception(
                    if (isArabic) "انتهت مهلة تحليل الصورة، حاول مرة أخرى."
                    else "Photo analysis timed out. Please try again."
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI photo analysis failed", e)
            Result.failure(e)
        }
    }

    private fun parseListingSuggestion(
        jsonText: String?,
        fallbackTitle: String,
        fallbackDescription: String,
        isArabic: Boolean
    ): Result<AiListingSuggestion> {
        if (jsonText.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Empty AI response"))
        }
        val json = JSONObject(jsonText)
        val categoryId = json.optString("suggestedCategoryId", "mobile_phones")
        val validCat = MarketplaceCategories.activeCategories.firstOrNull { it.id == categoryId }?.id
            ?: "mobile_phones"
        val rawCond = json.optString("suggestedCondition", "")
        val cond = ItemCondition.entries.firstOrNull { it.name == rawCond }
        val ideasArray = json.optJSONArray("suggestedExchangeIdeas")
        val ideas = buildList {
            if (ideasArray != null) {
                for (i in 0 until ideasArray.length()) {
                    val item = ideasArray.optString(i)
                    if (item.isNotBlank()) add(item)
                }
            }
        }
        val disclaimer = if (isArabic) {
            "تنبيه: اقتراحات الذكاء الاصطناعي استرشادية فقط ولا تُعد تقييماً أو سعراً معتمداً."
        } else {
            "Note: AI suggestions are advisory only and do not represent a certified valuation or price."
        }
        return Result.success(
            AiListingSuggestion(
                suggestedCategoryId = validCat,
                improvedTitle = json.optString("improvedTitle", fallbackTitle),
                improvedDescription = json.optString("improvedDescription", fallbackDescription),
                suggestedExchangeIdeas = ideas,
                advisoryDisclaimer = disclaimer,
                suggestedCondition = cond
            )
        )
    }

    suspend fun getSmartMatchAdvice(
        userWishSummary: String,
        targetListingTitle: String,
        targetListingMode: ListingMode,
        governorateName: String,
        isArabic: Boolean
    ): Result<AiMatchAdvice> {
        AiCostController.tryConsumeQuota(isArabic = isArabic)?.let { msg ->
            return Result.failure(IllegalStateException(msg))
        }
        val langPrompt = if (isArabic) "Egyptian Arabic" else "English"
        val prompt = """
            You are a smart matching helper for Baddelha (بدّلها) in Egypt.
            Respond strictly in $langPrompt.
            Give brief, practical barter or offer advice for this match.
            Never claim any price is certified. Emphasize public safe handover in $governorateName and inspecting items before confirming handover.
            Remember: Baddelha v1 has NO electronic payments and donations are 100% free.

            User needs/offers: $userWishSummary
            Target listing: $targetListingTitle
            Target mode: ${targetListingMode.name}
        """.trimIndent()

        return try {
            val response = withTimeout(TIMEOUT_MS) {
                matchAdviceModel.generateContent(prompt)
            }
            val jsonText = response.text ?: return Result.failure(IllegalStateException("Empty AI response"))
            val json = JSONObject(jsonText)
            val tipsArray = json.optJSONArray("negotiationTips")
            val tips = buildList {
                if (tipsArray != null) {
                    for (i in 0 until tipsArray.length()) {
                        val tip = tipsArray.optString(i)
                        if (tip.isNotBlank()) add(tip)
                    }
                }
            }
            val disclaimer = if (isArabic) {
                "اقتراحات الذكاء الاصطناعي استرشادية للتوفيق بين الاحتياجات وليست تسعيراً رسمياً."
            } else {
                "AI matching guidance is advisory only and is not an official price appraisal."
            }
            Result.success(
                AiMatchAdvice(
                    summary = json.optString("summary", ""),
                    negotiationTips = tips,
                    advisoryDisclaimer = disclaimer
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI match advice timed out", e)
            Result.failure(
                Exception(
                    if (isArabic) "انتهت مهلة الذكاء الاصطناعي، حاول مجدداً."
                    else "AI request timed out. Please try again."
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI match advice failed", e)
            Result.failure(e)
        }
    }

    /**
     * Evaluates how fair a proposed barter trade is between a target listing and offered items.
     */
    suspend fun evaluateFairTradeOffer(
        targetListing: Listing,
        offeredItemsSummary: String,
        offeredApproxEgp: Double,
        isArabic: Boolean
    ): Result<AiFairTradeEvaluation> {
        AiCostController.tryConsumeQuota(isArabic = isArabic)?.let { msg ->
            return Result.failure(IllegalStateException(msg))
        }
        val langPrompt = if (isArabic) "Egyptian Arabic" else "English"
        val prompt = """
            You are a neutral Fair-Trade Barter Coach for Baddelha (بدّلها) in Egypt.
            Respond strictly in $langPrompt.
            Compare the target item and the proposed barter offer:
            - Target Item: ${targetListing.title} (${targetListing.parsedCondition.name}, approx ${targetListing.approximateValueEgp.toLong()} EGP)
            - Target Owner Wants: ${targetListing.wantedInExchange.orEmpty().ifBlank { "Open to fair swaps" }}
            - Proposed Offer: $offeredItemsSummary (approx ${offeredApproxEgp.toLong()} EGP)
            Return:
            - fairnessScore (integer 0..100 where 80+ is very balanced, 55-79 is negotiable, <55 is lopsided)
            - verdictLabel (short label like "تبادل متكافئ جداً" or "يحتاج موازنة بسيطة")
            - reasoning (honest 2-sentence explanation)
            - bridgeSuggestion (practical tip to make the trade win-win without guaranteeing any certified valuation)
        """.trimIndent()

        return try {
            val response = withTimeout(TIMEOUT_MS) {
                fairTradeModel.generateContent(prompt)
            }
            val jsonText = response.text ?: return Result.failure(IllegalStateException("Empty AI response"))
            val json = JSONObject(jsonText)
            val disclaimer = if (isArabic) {
                "تنبيه: مؤشر عدالة التبادل استرشادي فقط وليس تقييماً مالياً رسمياً."
            } else {
                "Note: Fair-Trade score is advisory only and not an official appraisal."
            }
            Result.success(
                AiFairTradeEvaluation(
                    fairnessScore = json.optInt("fairnessScore", 70).coerceIn(0, 100),
                    verdictLabel = json.optString("verdictLabel", if (isArabic) "تبادل قابل للتفاوض" else "Negotiable Swap"),
                    reasoning = json.optString("reasoning", ""),
                    bridgeSuggestion = json.optString("bridgeSuggestion", ""),
                    advisoryDisclaimer = disclaimer
                )
            )
        } catch (e: TimeoutCancellationException) {
            Result.failure(
                Exception(
                    if (isArabic) "انتهت مهلة تقييم عدالة التبادل، حاول مرة أخرى."
                    else "Fair-trade check timed out. Please try again."
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI fair-trade evaluation failed", e)
            Result.failure(e)
        }
    }

    /**
     * Hybrid instant deterministic + Gemini AI listing safety moderation.
     * Detects exposed Egyptian mobile numbers / WhatsApp / prohibited goods before publish.
     */
    suspend fun moderateListingContent(
        title: String,
        description: String,
        isArabic: Boolean
    ): AiModerationResult {
        val combined = "$title\n$description"
        val localCheck = runLocalSafetyPrecheck(combined, isArabic)
        if (!localCheck.allowed || localCheck.containsPrivateContactInfo) {
            return localCheck
        }
        if (!AiCostController.canRunBackgroundModeration() || AiCostController.tryConsumeQuota(isArabic = isArabic) != null) {
            return AiModerationResult(allowed = true, containsPrivateContactInfo = false, warningMessage = "")
        }

        val langPrompt = if (isArabic) "Egyptian Arabic" else "English"
        val prompt = """
            You are a marketplace trust & safety moderator for Baddelha (بدّلها) in Egypt.
            Respond strictly in $langPrompt.
            Inspect this listing title and description for:
            1) Prohibited items: weapons, firearms, ammunition, illegal drugs, prescription meds, stolen goods, counterfeit currency, explicit adult content, or obvious financial scams.
            2) Exposed private contact details (phone numbers, WhatsApp, personal emails, or full street/apartment home addresses).
            Title: $title
            Description: $description
        """.trimIndent()

        return try {
            val response = withTimeout(12_000L) {
                moderationModel.generateContent(prompt)
            }
            val jsonText = response.text ?: return AiModerationResult(true, false, "")
            val json = JSONObject(jsonText)
            val allowed = json.optBoolean("allowed", true)
            val hasContact = json.optBoolean("containsPrivateContactInfo", false)
            val warning = json.optString("warningMessage", "")
            AiModerationResult(
                allowed = allowed,
                containsPrivateContactInfo = hasContact,
                warningMessage = warning.ifBlank {
                    when {
                        !allowed -> if (isArabic) "هذا الإعلان يخالف سياسات الأمان في بدّلها ولا يمكن نشره."
                        else "This listing violates Baddelha safety policies and cannot be published."
                        hasContact -> if (isArabic) "يُفضّل عدم كتابة رقم هاتفك أو عنوان منزلك في الوصف؛ استخدم المحادثة الآمنة داخل التطبيق."
                        else "Avoid sharing your phone number or home address in the description; use in-app chat."
                        else -> ""
                    }
                }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Do not block legitimate listings if AI moderation times out offline; local regex already ran
            AiModerationResult(allowed = true, containsPrivateContactInfo = false, warningMessage = "")
        }
    }

    fun runLocalSafetyPrecheck(text: String, isArabic: Boolean): AiModerationResult {
        val normalized = com.example.security.EgyptianPhoneValidator
            .normalizeDigits(text)
            .replace(Regex("[\\s\\-.]"), "")
        val egyptPhoneRegex = Regex("(?:\\+?20)?0?1[0125][0-9]{8}")
        val emailRegex = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
        val prohibitedKeywords = listOf(
            "مسدس", "بندقية", "سلاح ناري", "ذخيرة", "مخدرات", "حشيش", "ترامادول",
            "عملة مزورة", "firearm", "gun for sale", "cocaine", "tramadol", "counterfeit cash"
        )
        val lower = text.lowercase()
        if (prohibitedKeywords.any { lower.contains(it) }) {
            return AiModerationResult(
                allowed = false,
                containsPrivateContactInfo = false,
                warningMessage = if (isArabic) {
                    "ممنوع عرض الأسلحة أو المواد المحظورة أو المخالفة للقانون على بدّلها."
                } else {
                    "Weapons, illegal substances, and prohibited items are not permitted on Baddelha."
                }
            )
        }
        if (egyptPhoneRegex.containsMatchIn(normalized) || emailRegex.containsMatchIn(text)) {
            return AiModerationResult(
                allowed = true,
                containsPrivateContactInfo = true,
                warningMessage = if (isArabic) {
                    "لحماية خصوصيتك، اكتشفنا رقم هاتف أو بريد إلكتروني في النص. ننصح بحذفه والتواصل عبر محادثة بدّلها الآمنة."
                } else {
                    "For your privacy, we detected a phone number or email in your listing. Consider removing it and using in-app chat."
                }
            )
        }
        return AiModerationResult(allowed = true, containsPrivateContactInfo = false, warningMessage = "")
    }
}
