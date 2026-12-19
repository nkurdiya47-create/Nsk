package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiPassportService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class AiPassportService {

    private val biodataSchema = Schema.obj(
        properties = mapOf(
            "bio" to Schema.string(description = "Crisp 2 to 3 sentence annual builder biodata summary."),
            "archetype" to Schema.string(description = "Memorable 2 to 3 word builder archetype title."),
            "motto" to Schema.string(description = "Short inspiring passport motto under 10 words."),
            "highlights" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 punchy highlight bullets from the year."
            ),
            "topSkills" to Schema.array(
                items = Schema.string(),
                description = "3 to 8 concise skill or technology tags."
            ),
            "nextYearVision" to Schema.string(description = "One concise motivating sentence for next year.")
        )
    )

    private val milestoneSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Concise title of the achievement or project (under 8 words)."),
            "description" to Schema.string(description = "Clear 1 to 2 sentence summary of what was accomplished."),
            "category" to Schema.enumeration(
                values = listOf("SHIPPED", "LEARNING", "MILESTONE", "COLLAB", "IMPACT"),
                description = "Closest matching stamp category."
            ),
            "month" to Schema.integer(description = "Month number from 1 (January) to 12 (December)."),
            "impactMetric" to Schema.string(description = "Short measurable outcome or impact note if mentioned, else empty string."),
            "skills" to Schema.array(
                items = Schema.string(),
                description = "Up to 6 concise skill/tool names mentioned or implied."
            )
        )
    )

    private fun biodataConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = biodataSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun milestoneConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = milestoneSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryBiodataModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = biodataConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackBiodataModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = biodataConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primaryMilestoneModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = milestoneConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackMilestoneModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = milestoneConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateAnnualBiodata(
        passport: BuilderPassport,
        milestones: List<MilestoneStamp>,
        language: String
    ): AiBiodataResult {
        val languageInstruction = if (language == "hinglish") {
            "Write bio, motto, highlights, and nextYearVision in natural, crisp Hinglish (Roman Hindi + English tech terms, dignified passport tone). Keep archetype and topSkills concise in English."
        } else {
            "Write every field in crisp, dignified, modern English suitable for an official annual Builder Passport biodata card."
        }

        val stampsSummary = milestones.sortedBy { it.month }.joinToString("\n") { stamp ->
            val skillsText = if (stamp.skills.isNotEmpty()) " [Skills: ${stamp.skills.joinToString(", ")}]" else ""
            val impactText = if (stamp.impactMetric.isNotBlank()) " [Impact: ${stamp.impactMetric}]" else ""
            "- ${monthShortName(stamp.month)} ${stamp.year} | ${stamp.parsedCategory.displayLabel} | ${stamp.title}: ${stamp.description}$impactText$skillsText"
        }

        val prompt = """
            You are the official chronicler for the "Builder Passport" app.
            Synthesize this builder's entire year into a polished, authentic annual biodata profile.
            $languageInstruction

            Builder Details:
            - Name: ${passport.fullName.ifBlank { "Builder" }}
            - Role: ${passport.roleTitle.ifBlank { "Creator & Builder" }}
            - Location: ${passport.location.ifBlank { "Global" }}
            - Passport Year: ${passport.year}
            - Total Logged Stamps: ${milestones.size}

            Logged Achievements / Passport Stamps:
            $stampsSummary

            Constraints:
            - Ground every claim strictly in the provided stamps. Do not invent fake metrics or projects.
            - Keep bio under 420 characters so it fits beautifully inside a passport biodata card.
            - Provide 3 to 5 concise highlights and 3 to 8 concise topSkills.
        """.trimIndent()

        val jsonText = runWithFallback(primaryBiodataModel, fallbackBiodataModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("AI returned an empty biodata response.")
        }

        val json = JSONObject(jsonText)
        val highlightsArray = json.optJSONArray("highlights")
        val highlights = buildList {
            if (highlightsArray != null) {
                for (i in 0 until highlightsArray.length()) {
                    val value = highlightsArray.optString(i).trim()
                    if (value.isNotEmpty()) add(value)
                }
            }
        }
        val skillsArray = json.optJSONArray("topSkills")
        val skills = buildList {
            if (skillsArray != null) {
                for (i in 0 until skillsArray.length()) {
                    val value = skillsArray.optString(i).trim()
                    if (value.isNotEmpty()) add(value)
                }
            }
        }

        return AiBiodataResult(
            bio = json.optString("bio").trim(),
            archetype = json.optString("archetype").trim().ifBlank { "Dedicated Builder" },
            motto = json.optString("motto").trim(),
            highlights = highlights.take(6),
            topSkills = skills.distinct().take(10),
            nextYearVision = json.optString("nextYearVision").trim()
        )
    }

    suspend fun parseMilestoneFromNote(
        rawNote: String,
        year: Int,
        currentMonth: Int
    ): AiParsedMilestone {
        val prompt = """
            Extract a structured Builder Passport stamp from this user note (which may be in Hinglish, Hindi, or English).
            Default month to $currentMonth if no month is mentioned.
            Year context: $year.
            Choose the best category from: SHIPPED, LEARNING, MILESTONE, COLLAB, IMPACT.
            Keep title crisp and clean (max 8 words). Keep impactMetric short (or empty string if none).

            User Note:
            "$rawNote"
        """.trimIndent()

        val jsonText = runWithFallback(primaryMilestoneModel, fallbackMilestoneModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("AI could not parse that note. Please try again.")
        }

        val json = JSONObject(jsonText)
        val skillsArray = json.optJSONArray("skills")
        val skills = buildList {
            if (skillsArray != null) {
                for (i in 0 until skillsArray.length()) {
                    val value = skillsArray.optString(i).trim()
                    if (value.isNotEmpty()) add(value)
                }
            }
        }

        return AiParsedMilestone(
            title = json.optString("title").trim().ifBlank { rawNote.trim().take(60) },
            description = json.optString("description").trim(),
            category = StampCategory.fromRaw(json.optString("category")),
            month = json.optInt("month", currentMonth).coerceIn(1, 12),
            impactMetric = json.optString("impactMetric").trim(),
            skills = skills.distinct().take(6)
        )
    }
}
