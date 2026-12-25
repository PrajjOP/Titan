package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class Subject(val label: String, val shortLabel: String) {
    MATHS("Maths", "M"),
    PHYSICS("Physics", "P"),
    CHEMISTRY("Chemistry", "C"),
    GENERAL("General", "G");

    companion object {
        val jeeSubjects: List<Subject> = listOf(MATHS, PHYSICS, CHEMISTRY)
        fun fromRaw(raw: String?): Subject =
            entries.firstOrNull { it.name == raw } ?: GENERAL
        fun jeeFromRaw(raw: String?): Subject =
            jeeSubjects.firstOrNull { it.name == raw } ?: MATHS
    }
}

enum class PaperStyle(val label: String) {
    BLANK("Blank"),
    RULED("Ruled"),
    GRID("Grid"),
    GRAPH("Axes Grid"),
    DOTTED("Dotted");

    companion object {
        fun fromRaw(raw: String?): PaperStyle =
            entries.firstOrNull { it.name == raw } ?: GRID
    }
}

enum class QuestionSource(val label: String) {
    JEE_MAIN("JEE Main"),
    JEE_ADV("JEE Adv"),
    PYQ("PYQ"),
    MODULE("Module"),
    MOCK("Mock Test"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String?): QuestionSource =
            entries.firstOrNull { it.name == raw } ?: PYQ
    }
}

enum class Difficulty(val label: String) {
    EASY("Easy"),
    MEDIUM("Medium"),
    HARD("Hard");

    companion object {
        fun fromRaw(raw: String?): Difficulty =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class QuestionStatus(val label: String) {
    SOLVED("Solved"),
    NEEDS_REVISION("Needs Revision"),
    UNSOLVED("Unsolved");

    companion object {
        fun fromRaw(raw: String?): QuestionStatus =
            entries.firstOrNull { it.name == raw } ?: UNSOLVED
    }
}

enum class MistakeType(val label: String) {
    NONE("No Mistake"),
    CONCEPTUAL("Conceptual"),
    CALCULATION("Calculation"),
    SILLY_ERROR("Silly Error"),
    TIME_PRESSURE("Time Pressure"),
    FORGOT_FORMULA("Forgot Formula");

    companion object {
        fun fromRaw(raw: String?): MistakeType =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class MediaType(val label: String) {
    NONE("Sketch"),
    PHOTO("Photo"),
    PDF("PDF");

    companion object {
        fun fromRaw(raw: String?): MediaType =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

@Keep
@IgnoreExtraProperties
data class StudyNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val subject: String = Subject.MATHS.name,
    val chapter: String = "",
    val tags: List<String> = emptyList(),
    val pinned: Boolean = false,
    val paperStyle: String = PaperStyle.RULED.name,
    val sketchFileId: String? = null,
    val sketchStrokeCount: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val subjectEnum: Subject get() = Subject.fromRaw(subject)
    val paperStyleEnum: PaperStyle get() = PaperStyle.fromRaw(paperStyle)
}

@Keep
@IgnoreExtraProperties
data class JeeQuestion(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = Subject.MATHS.name,
    val chapter: String = "",
    val title: String = "",
    val prompt: String = "",
    val source: String = QuestionSource.PYQ.name,
    val difficulty: String = Difficulty.MEDIUM.name,
    val status: String = QuestionStatus.UNSOLVED.name,
    val mistakeType: String = MistakeType.NONE.name,
    val timeMinutes: Long = 0L,
    val solutionNotes: String = "",
    val bookmarked: Boolean = false,
    val sketchFileId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val subjectEnum: Subject get() = Subject.jeeFromRaw(subject)
    val sourceEnum: QuestionSource get() = QuestionSource.fromRaw(source)
    val difficultyEnum: Difficulty get() = Difficulty.fromRaw(difficulty)
    val statusEnum: QuestionStatus get() = QuestionStatus.fromRaw(status)
    val mistakeTypeEnum: MistakeType get() = MistakeType.fromRaw(mistakeType)
}

@Keep
@IgnoreExtraProperties
data class SketchRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subject: String = Subject.GENERAL.name,
    val paperStyle: String = PaperStyle.GRID.name,
    val localFileName: String = "",
    val hasBackgroundMedia: Boolean = false,
    val mediaType: String = MediaType.NONE.name,
    val strokeCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val subjectEnum: Subject get() = Subject.fromRaw(subject)
    val paperStyleEnum: PaperStyle get() = PaperStyle.fromRaw(paperStyle)
    val mediaTypeEnum: MediaType get() = MediaType.fromRaw(mediaType)
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
