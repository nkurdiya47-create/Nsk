package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class StampCategory(
    val displayLabel: String,
    val stampCode: String,
    val hinglishLabel: String
) {
    SHIPPED("Shipped", "SHP", "Banaya / Ship"),
    LEARNING("Learning", "LRN", "Seekha"),
    MILESTONE("Milestone", "MLS", "Achievement"),
    COLLAB("Collab", "CLB", "Team / Collab"),
    IMPACT("Impact", "IMP", "Asar / Impact");

    companion object {
        fun fromRaw(raw: String?): StampCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MILESTONE
    }
}

val MONTH_SHORT_NAMES = listOf(
    "JAN", "FEB", "MAR", "APR", "MAY", "JUN",
    "JUL", "AUG", "SEP", "OCT", "NOV", "DEC"
)

fun monthShortName(month: Int): String =
    MONTH_SHORT_NAMES.getOrElse((month - 1).coerceIn(0, 11)) { "JAN" }

@Keep
@IgnoreExtraProperties
data class BuilderPassport(
    @DocumentId val id: String = "",
    val userId: String = "",
    val year: Int = 2026,
    val fullName: String = "",
    val roleTitle: String = "",
    val location: String = "",
    val passportNumber: String = "",
    val language: String = "hinglish",
    val aiBio: String = "",
    val aiArchetype: String = "",
    val aiMotto: String = "",
    val aiHighlights: List<String> = emptyList(),
    val aiSkills: List<String> = emptyList(),
    val aiNextYearVision: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun hasAiBiodata(): Boolean = aiBio.isNotBlank() || aiArchetype.isNotBlank()
}

@Keep
@IgnoreExtraProperties
data class MilestoneStamp(
    @DocumentId val id: String = "",
    val userId: String = "",
    val year: Int = 2026,
    val title: String = "",
    val description: String = "",
    val category: String = StampCategory.SHIPPED.name,
    val month: Int = 1,
    val impactMetric: String = "",
    val skills: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedCategory: StampCategory
        get() = StampCategory.fromRaw(category)
}

data class AiBiodataResult(
    val bio: String,
    val archetype: String,
    val motto: String,
    val highlights: List<String>,
    val topSkills: List<String>,
    val nextYearVision: String
)

data class AiParsedMilestone(
    val title: String,
    val description: String,
    val category: StampCategory,
    val month: Int,
    val impactMetric: String,
    val skills: List<String>
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiTaskState {
    data object Idle : AiTaskState
    data object Working : AiTaskState
    data class Success(val message: String) : AiTaskState
    data class Error(val message: String) : AiTaskState
}

fun buildPassportNumber(year: Int, uid: String): String {
    val suffix = uid.filter { it.isLetterOrDigit() }.uppercase().take(6).padEnd(6, '0')
    return "BP-$year-$suffix"
}

fun buildMrzLines(passport: BuilderPassport, milestoneCount: Int): Pair<String, String> {
    val cleanName = passport.fullName
        .uppercase()
        .replace(Regex("[^A-Z ]"), "")
        .trim()
        .replace(Regex("\\s+"), "<")
        .ifBlank { "BUILDER" }
    val line1 = ("P<BLD$cleanName").padEnd(36, '<').take(36)

    val serial = passport.passportNumber
        .uppercase()
        .replace(Regex("[^A-Z0-9]"), "")
        .padEnd(10, '0')
        .take(10)
    val countCode = milestoneCount.coerceIn(0, 999).toString().padStart(3, '0')
    val roleCode = passport.roleTitle
        .uppercase()
        .replace(Regex("[^A-Z]"), "")
        .take(4)
        .padEnd(4, '<')
    val line2 = "${serial}BLD${passport.year}S${countCode}${roleCode}".padEnd(36, '<').take(36)
    return line1 to line2
}
