package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.TheaterComedy
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.CatBooks
import com.example.ui.theme.CatFilm
import com.example.ui.theme.CatGaming
import com.example.ui.theme.CatMusic
import com.example.ui.theme.CatPersonal
import com.example.ui.theme.CatPhilosophy
import com.example.ui.theme.CatQuickfire
import com.example.ui.theme.CatTheatre
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class StoryCategory(
    val displayName: String,
    val shortName: String,
    val description: String,
    val icon: ImageVector,
    val accent: Color
) {
    GAMING(
        displayName = "Gaming",
        shortName = "Gaming",
        description = "Worlds explored, late-night co-ops, and games that stayed with you.",
        icon = Icons.Outlined.SportsEsports,
        accent = CatGaming
    ),
    MUSIC(
        displayName = "Music",
        shortName = "Music",
        description = "Songs that anchor a decade, concerts, playlists, and quiet melodies.",
        icon = Icons.Outlined.MusicNote,
        accent = CatMusic
    ),
    MUSICALS_THEATRE(
        displayName = "Musicals & Theatre",
        shortName = "Theatre",
        description = "Opening curtains, cast albums, stage lights, and unforgettable scenes.",
        icon = Icons.Outlined.TheaterComedy,
        accent = CatTheatre
    ),
    BOOKS_READING(
        displayName = "Books & Reading",
        shortName = "Books",
        description = "Dog-eared pages, characters you loved, and lines you never forgot.",
        icon = Icons.Outlined.AutoStories,
        accent = CatBooks
    ),
    FILM_TV(
        displayName = "Film & Television",
        shortName = "Film & TV",
        description = "Comfort rewatches, theatre chills, series finales, and lines you quote.",
        icon = Icons.Outlined.Movie,
        accent = CatFilm
    ),
    PERSONAL_LIFE(
        displayName = "Personal Life",
        shortName = "Personal",
        description = "Homes, friendships, turning points, family traditions, and everyday grace.",
        icon = Icons.Outlined.FavoriteBorder,
        accent = CatPersonal
    ),
    REFLECTION_PHILOSOPHY(
        displayName = "Reflection & Philosophy",
        shortName = "Reflection",
        description = "Beliefs that evolved, hard-earned wisdom, and questions about who you are.",
        icon = Icons.Outlined.AutoAwesome,
        accent = CatPhilosophy
    ),
    QUICKFIRE_FUN(
        displayName = "Quickfire & Fun",
        shortName = "Quickfire",
        description = "Lighthearted sparks, playful hypotheticals, and joyful little opinions.",
        icon = Icons.Outlined.Bolt,
        accent = CatQuickfire
    );

    companion object {
        fun fromRaw(raw: String?): StoryCategory =
            entries.firstOrNull { it.name == raw } ?: PERSONAL_LIFE
    }
}

enum class IdentityMode(val label: String, val subtitle: String) {
    REAL_NAME("Real Name", "Show your chosen name on published stories"),
    PEN_NAME("Pen Name", "Write under a literary pseudonym"),
    ANONYMOUS("Anonymous", "Share reflections as Anonymous Storyteller");

    companion object {
        fun fromRaw(raw: String?): IdentityMode =
            entries.firstOrNull { it.name == raw } ?: REAL_NAME
    }
}

enum class JournalThemeId(val label: String, val subtitle: String) {
    PARCHMENT("Parchment", "Warm antique paper & terracotta ink"),
    MIDNIGHT_INK("Midnight Ink", "Deep fountain slate & burnished gold"),
    BOTANICAL_SAGE("Botanical Sage", "Eucalyptus paper & forest moss"),
    DUSK_VELVET("Dusk Velvet", "Warm plum charcoal & rosewood");

    companion object {
        fun fromRaw(raw: String?): JournalThemeId =
            entries.firstOrNull { it.name == raw } ?: PARCHMENT
    }
}

enum class StoryVisibility(val label: String) {
    PRIVATE("Private"),
    PUBLIC("Published");

    companion object {
        fun fromRaw(raw: String?): StoryVisibility =
            entries.firstOrNull { it.name == raw } ?: PRIVATE
    }
}

enum class CommentPolicy(val label: String, val subtitle: String) {
    NOBODY("Comments off", "Only you can add reflections"),
    ANYONE("Open comments", "Readers may leave gentle notes");

    companion object {
        fun fromRaw(raw: String?): CommentPolicy =
            entries.firstOrNull { it.name == raw } ?: NOBODY
    }
}

data class Question(
    val id: String,
    val category: StoryCategory,
    val text: String,
    val isCustom: Boolean = false
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val identityMode: String = IdentityMode.REAL_NAME.name,
    val realName: String = "",
    val penName: String = "",
    val bio: String = "",
    val themeId: String = JournalThemeId.PARCHMENT.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolveDisplayName(fallbackEmailName: String = "Storyteller"): String {
        return when (IdentityMode.fromRaw(identityMode)) {
            IdentityMode.REAL_NAME -> realName.trim().ifEmpty { fallbackEmailName }.take(60)
            IdentityMode.PEN_NAME -> penName.trim().ifEmpty { "Quiet Scribe" }.take(60)
            IdentityMode.ANONYMOUS -> "Anonymous Storyteller"
        }
    }
}

@Keep
@IgnoreExtraProperties
data class Story(
    @DocumentId val id: String = "",
    val userId: String = "",
    val questionId: String = "",
    val questionText: String = "",
    val category: String = StoryCategory.PERSONAL_LIFE.name,
    val title: String = "",
    val body: String = "",
    val mood: String = "",
    val lifeStage: String = "",
    val visibility: String = StoryVisibility.PRIVATE.name,
    val commentPolicy: String = CommentPolicy.NOBODY.name,
    val authorDisplayName: String = "Storyteller",
    val mediaUris: List<String> = emptyList(),
    val mediaTypes: List<String> = emptyList(),
    val shareMedia: Boolean = false,
    val reflectionCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Reflection(
    @DocumentId val id: String = "",
    val userId: String = "",
    val storyId: String = "",
    val body: String = "",
    val perspectiveTag: String = "",
    val mood: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Milestone(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val note: String = "",
    val year: Long = 2026L,
    val month: Long = 1L,
    val category: String = StoryCategory.PERSONAL_LIFE.name,
    val linkedStoryId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicStory(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorDisplayName: String = "Storyteller",
    val identityMode: String = IdentityMode.ANONYMOUS.name,
    val questionId: String = "",
    val questionText: String = "",
    val category: String = StoryCategory.PERSONAL_LIFE.name,
    val title: String = "",
    val body: String = "",
    val mood: String = "",
    val visibility: String = StoryVisibility.PUBLIC.name,
    val commentPolicy: String = CommentPolicy.NOBODY.name,
    val mediaUrls: List<String> = emptyList(),
    val mediaTypes: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StoryComment(
    @DocumentId val id: String = "",
    val storyId: String = "",
    val authorId: String = "",
    val authorDisplayName: String = "Storyteller",
    val body: String = "",
    val visibility: String = StoryVisibility.PUBLIC.name,
    @ServerTimestamp val createdAt: Timestamp? = null
)

val SuggestedMoods = listOf(
    "Nostalgic", "Grateful", "Joyful", "Tender", "Curious", "Reflective", "Hopeful", "Bittersweet", "Peaceful", "Wry"
)

val PerspectiveTags = listOf(
    "Looking back", "One year later", "Changed my mind", "Still true", "New gratitude", "Clearer now", "A softer view"
)

@Keep
@IgnoreExtraProperties
data class CustomQuestion(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = StoryCategory.PERSONAL_LIFE.name,
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toQuestion(): Question = Question(
        id = "custom_$id",
        category = StoryCategory.fromRaw(category),
        text = text,
        isCustom = true
    )
}

@Keep
@IgnoreExtraProperties
data class MutedAuthor(
    @DocumentId val id: String = "",
    val userId: String = "",
    val mutedAuthorId: String = "",
    val mutedDisplayName: String = "Storyteller",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class UploadProgressState(
    val current: Int,
    val total: Int,
    val fraction: Float
)

data class StoryDraft(
    val questionId: String,
    val title: String,
    val body: String,
    val mood: String,
    val lifeStage: String
) {
    fun hasContent(): Boolean =
        title.isNotBlank() || body.isNotBlank() || mood.isNotBlank() || lifeStage.isNotBlank()
}
