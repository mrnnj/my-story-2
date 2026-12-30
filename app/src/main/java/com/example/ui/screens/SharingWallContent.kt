package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CommentsDisabled
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.OutlinedFlag
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.CommentPolicy
import com.example.data.model.PublicStory
import com.example.data.model.Question
import com.example.data.model.StoryCategory
import com.example.data.model.MutedAuthor
import com.example.data.model.StoryComment
import com.example.data.model.UiState
import com.example.data.questions.QuestionBank
import com.example.ui.components.CategoryBadge
import com.example.ui.components.MediaViewerDialog
import com.example.ui.components.ViewerMediaItem
import com.example.ui.components.formatJournalDate
import com.example.ui.theme.JournalTheme

internal enum class WallViewMode(val label: String) {
    BY_QUESTION("By Question"),
    LATEST("Latest"),
    MY_SHARED("My Shared")
}

internal data class QuestionWallGroup(
    val questionId: String,
    val questionText: String,
    val category: StoryCategory,
    val responses: List<PublicStory>
) {
    fun toQuestion(): Question =
        QuestionBank.byId(questionId) ?: Question(
            id = questionId,
            category = category,
            text = questionText
        )
}

private val ReportReasons = listOf(
    "Spam or self-promotion",
    "Harassment or unkind content",
    "Shares personal or private info",
    "Inappropriate content"
)

internal fun LazyListScope.sharingWallItems(
    currentUserId: String,
    publicStoriesState: UiState<List<PublicStory>>,
    mutedAuthors: List<MutedAuthor> = emptyList(),
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedCategory: StoryCategory?,
    onSelectCategory: (StoryCategory?) -> Unit,
    viewMode: WallViewMode,
    onViewModeChange: (WallViewMode) -> Unit,
    onOpenQuestionGroup: (QuestionWallGroup) -> Unit,
    onOpenStory: (PublicStory) -> Unit,
    onAnswerQuestion: (Question) -> Unit,
    onReportStory: (PublicStory) -> Unit,
    onMuteAuthor: (PublicStory) -> Unit = {},
    onOpenMutedDialog: () -> Unit = {},
    onQuickToggleComments: (storyId: String, allowComments: Boolean) -> Unit = { _, _ -> },
    onQuickUnpublish: (PublicStory) -> Unit = {}
) {
    item(key = "wall_intro_banner") {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Public,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Voluntary stories shared side by side. No likes, follower counts, or competition.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    item(key = "wall_controls") {
        val extra = JournalTheme.extra
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Search questions, stories, or authors...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Clear search"
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedBorderColor = extra.hairline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wall_search_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { onSelectCategory(null) },
                    label = { Text("All") },
                    modifier = Modifier.testTag("wall_filter_all")
                )
                StoryCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = {
                            onSelectCategory(if (selectedCategory == cat) null else cat)
                        },
                        label = { Text(cat.shortName) },
                        modifier = Modifier.testTag("wall_filter_${cat.name.lowercase()}")
                    )
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                WallViewMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = viewMode == mode,
                        onClick = { onViewModeChange(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index, WallViewMode.entries.size),
                        modifier = Modifier.testTag("wall_mode_${mode.name.lowercase()}")
                    ) {
                        Text(mode.label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            }

            if (mutedAuthors.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    FilterChip(
                        selected = false,
                        onClick = onOpenMutedDialog,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.VisibilityOff,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("${mutedAuthors.size} muted · Manage") },
                        modifier = Modifier.testTag("manage_muted_authors_chip")
                    )
                }
            }
        }
    }

    when (publicStoriesState) {
        is UiState.Loading -> item(key = "wall_loading") { WallCenterSpinner() }
        is UiState.Error -> item(key = "wall_error") { WallErrorNotice(publicStoriesState.message) }
        is UiState.Success -> {
            val mutedIds = mutedAuthors.map { it.mutedAuthorId }.toSet()
            val allStories = publicStoriesState.data
            val q = searchQuery.trim().lowercase()
            val visibleStories = if (viewMode == WallViewMode.MY_SHARED) {
                allStories.filter { it.authorId == currentUserId }
            } else {
                allStories.filter { it.authorId !in mutedIds }
            }
            val filtered = visibleStories.filter { story ->
                val matchesCat = selectedCategory == null ||
                    StoryCategory.fromRaw(story.category) == selectedCategory
                val matchesQuery = q.isEmpty() ||
                    story.questionText.lowercase().contains(q) ||
                    story.title.lowercase().contains(q) ||
                    story.body.lowercase().contains(q) ||
                    story.authorDisplayName.lowercase().contains(q)
                matchesCat && matchesQuery
            }

            if (viewMode == WallViewMode.MY_SHARED && visibleStories.isEmpty()) {
                item(key = "wall_my_empty") {
                    WallEmptyCard(
                        "Nothing shared publicly yet",
                        "Every story starts private. Whenever you choose to publish one from the editor, you can manage or unpublish it right here."
                    )
                }
            } else if (allStories.isEmpty()) {
                item(key = "wall_empty") {
                    WallEmptyCard(
                        "A quiet sharing wall",
                        "When anyone chooses to publish a story from the editor, it appears here grouped by question under their chosen identity."
                    )
                }
            } else if (filtered.isEmpty()) {
                item(key = "wall_no_matches") {
                    WallEmptyCard(
                        "No matching stories",
                        "Try another category or clear your search to explore more shared answers."
                    )
                }
            } else if (viewMode == WallViewMode.BY_QUESTION) {
                val groups = filtered
                    .groupBy { it.questionId }
                    .map { (qid, items) ->
                        val sorted = items.sortedByDescending { it.createdAt?.seconds ?: 0L }
                        val first = sorted.first()
                        QuestionWallGroup(
                            questionId = qid,
                            questionText = first.questionText,
                            category = StoryCategory.fromRaw(first.category),
                            responses = sorted
                        )
                    }
                    .sortedWith(
                        compareByDescending<QuestionWallGroup> { it.responses.size }
                            .thenByDescending { it.responses.firstOrNull()?.createdAt?.seconds ?: 0L }
                    )

                items(groups, key = { "qgroup_${it.questionId}" }) { group ->
                    QuestionWallCard(
                        group = group,
                        onReadAll = { onOpenQuestionGroup(group) },
                        onAddAnswer = { onAnswerQuestion(group.toQuestion()) }
                    )
                }
            } else {
                items(filtered, key = { "pub_${it.id}" }) { pub ->
                    LatestWallStoryCard(
                        currentUserId = currentUserId,
                        story = pub,
                        showAuthorControls = viewMode == WallViewMode.MY_SHARED && pub.authorId == currentUserId,
                        onOpen = { onOpenStory(pub) },
                        onReport = { onReportStory(pub) },
                        onMuteAuthor = { onMuteAuthor(pub) },
                        onToggleComments = { allow -> onQuickToggleComments(pub.id, allow) },
                        onUnpublish = { onQuickUnpublish(pub) }
                    )
                }
            }
        }
    }
}

@Composable
private fun QuestionWallCard(
    group: QuestionWallGroup,
    onReadAll: () -> Unit,
    onAddAnswer: () -> Unit
) {
    val extra = JournalTheme.extra
    val latest = group.responses.first()
    val count = group.responses.size
    val countLabel = if (count == 1) "1 voice" else "$count voices"

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, extra.hairline),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onReadAll)
            .testTag("question_wall_card_${group.questionId}")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CategoryBadge(category = group.category)
                Surface(
                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = countLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "“${group.questionText}”",
                style = MaterialTheme.typography.headlineSmall.copy(fontStyle = FontStyle.Italic),
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = latest.body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "— ${latest.authorDisplayName} · ${formatJournalDate(latest.createdAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val groupMedia = remember(group.responses) {
                        group.responses.flatMap { extractSharedMedia(it.mediaUrls, it.mediaTypes) }
                    }
                    if (groupMedia.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        SharedMediaBadge(items = groupMedia)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onReadAll,
                    modifier = Modifier.testTag("read_question_voices_${group.questionId}")
                ) {
                    Text(if (count == 1) "Read story" else "Read all $count")
                }
                OutlinedButton(
                    onClick = onAddAnswer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("answer_wall_question_${group.questionId}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EditNote,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add yours")
                }
            }
        }
    }
}

@Composable
private fun LatestWallStoryCard(
    currentUserId: String,
    story: PublicStory,
    showAuthorControls: Boolean = false,
    onOpen: () -> Unit,
    onReport: () -> Unit,
    onMuteAuthor: () -> Unit = {},
    onToggleComments: (Boolean) -> Unit = {},
    onUnpublish: () -> Unit = {}
) {
    val extra = JournalTheme.extra
    val cat = StoryCategory.fromRaw(story.category)
    val openComments = CommentPolicy.fromRaw(story.commentPolicy) == CommentPolicy.ANYONE

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, extra.hairline),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpen)
            .testTag("public_story_card_${story.id}")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CategoryBadge(category = cat)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = story.authorDisplayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (story.authorId != currentUserId) {
                        IconButton(
                            onClick = onMuteAuthor,
                            modifier = Modifier.testTag("mute_author_button_${story.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.VisibilityOff,
                                contentDescription = "Hide stories by ${story.authorDisplayName}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = onReport,
                            modifier = Modifier.testTag("report_story_button_${story.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.OutlinedFlag,
                                contentDescription = "Report story",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            if (story.title.isNotBlank()) {
                Text(
                    text = story.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
            }
            Text(
                text = "“${story.questionText}”",
                style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = story.body,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
            val storyMedia = remember(story.mediaUrls, story.mediaTypes) {
                extractSharedMedia(story.mediaUrls, story.mediaTypes)
            }
            if (storyMedia.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                SharedMediaBadge(items = storyMedia)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatJournalDate(story.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (openComments) "Open to gentle notes" else "Comments off",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (openComments) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (showAuthorControls) {
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = extra.hairline)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { onToggleComments(!openComments) },
                        modifier = Modifier.testTag("quick_toggle_comments_${story.id}")
                    ) {
                        Icon(
                            imageVector = if (openComments) Icons.Outlined.CommentsDisabled else Icons.Outlined.ChatBubbleOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (openComments) "Turn off comments" else "Allow comments")
                    }
                    OutlinedButton(
                        onClick = onUnpublish,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("quick_unpublish_${story.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Make Private")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QuestionWallSheet(
    group: QuestionWallGroup,
    currentUserId: String,
    commentsState: UiState<List<StoryComment>>,
    expandedStoryId: String?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onExpandStoryComments: (String?) -> Unit,
    onAddComment: (storyId: String, body: String, onDone: () -> Unit) -> Unit,
    onDeleteComment: (storyId: String, commentId: String) -> Unit,
    onAnswerQuestion: (Question) -> Unit,
    onReportStory: (PublicStory) -> Unit,
    onMuteAuthor: (PublicStory) -> Unit = {}
) {
    val context = LocalContext.current
    val extra = JournalTheme.extra
    val count = group.responses.size

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CategoryBadge(category = group.category)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            sharePlainText(
                                context = context,
                                title = "Share question",
                                text = "My Story prompt: “${group.questionText}”\n\n$count ${if (count == 1) "person has" else "people have"} shared their answer on the Sharing Wall."
                            )
                        },
                        modifier = Modifier.testTag("share_wall_question_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = "Share question prompt",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onAnswerQuestion(group.toQuestion())
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("sheet_answer_question_button")
                    ) {
                        Text("Add yours")
                    }
                }
            }

            Text(
                text = "“${group.questionText}”",
                style = MaterialTheme.typography.headlineMedium.copy(fontStyle = FontStyle.Italic),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "$count ${if (count == 1) "shared answer" else "shared answers"} · read how different people experienced this question",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(color = extra.hairline)

            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(group.responses, key = { it.id }) { pub ->
                    val isExpanded = expandedStoryId == pub.id
                    val canComment = CommentPolicy.fromRaw(pub.commentPolicy) == CommentPolicy.ANYONE || pub.authorId == currentUserId
                    var commentText by remember(pub.id) { mutableStateOf("") }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, extra.hairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = pub.authorDisplayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = formatJournalDate(pub.createdAt) +
                                            if (pub.mood.isNotBlank()) " · ${pub.mood}" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            val excerpt = buildString {
                                                append("“${pub.questionText}”\n\n")
                                                if (pub.title.isNotBlank()) append("${pub.title}\n")
                                                append(pub.body.take(400))
                                                if (pub.body.length > 400) append("…")
                                                append("\n\n— ${pub.authorDisplayName} (My Story)")
                                            }
                                            sharePlainText(context, "Share story", excerpt)
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Share,
                                            contentDescription = "Share story excerpt",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    if (pub.authorId != currentUserId) {
                                        IconButton(
                                            onClick = { onMuteAuthor(pub) },
                                            modifier = Modifier.testTag("sheet_mute_${pub.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.VisibilityOff,
                                                contentDescription = "Hide stories by ${pub.authorDisplayName}",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onReportStory(pub) },
                                            modifier = Modifier.testTag("sheet_report_${pub.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.OutlinedFlag,
                                                contentDescription = "Report story",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            if (pub.title.isNotBlank()) {
                                Text(
                                    text = pub.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Text(
                                text = pub.body,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            SharedMediaStrip(
                                mediaUrls = pub.mediaUrls,
                                mediaTypes = pub.mediaTypes
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Start
                            ) {
                                TextButton(
                                    onClick = {
                                        onExpandStoryComments(if (isExpanded) null else pub.id)
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (canComment) Icons.Outlined.ChatBubbleOutline else Icons.Outlined.CommentsDisabled,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        if (isExpanded) "Hide notes"
                                        else if (canComment) "Reader notes"
                                        else "Comments off"
                                    )
                                }
                            }

                            AnimatedVisibility(visible = isExpanded) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    HorizontalDivider(color = extra.hairline)
                                    when (commentsState) {
                                        is UiState.Loading -> CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp
                                        )
                                        is UiState.Error -> Text(
                                            commentsState.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                        is UiState.Success -> {
                                            val list = commentsState.data
                                            if (list.isEmpty()) {
                                                Text(
                                                    text = if (canComment) "No reader notes yet." else "Author has turned off comments.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            } else {
                                                list.forEach { comment ->
                                                    Surface(
                                                        color = MaterialTheme.colorScheme.surface,
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(10.dp),
                                                            verticalAlignment = Alignment.Top
                                                        ) {
                                                            Column(modifier = Modifier.weight(1f)) {
                                                                Text(
                                                                    text = comment.authorDisplayName,
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = MaterialTheme.colorScheme.primary
                                                                )
                                                                Text(
                                                                    text = comment.body,
                                                                    style = MaterialTheme.typography.bodyMedium,
                                                                    color = MaterialTheme.colorScheme.onSurface
                                                                )
                                                            }
                                                            if (comment.authorId == currentUserId || pub.authorId == currentUserId) {
                                                                IconButton(
                                                                    onClick = { onDeleteComment(pub.id, comment.id) }
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Outlined.DeleteOutline,
                                                                        contentDescription = "Remove note",
                                                                        modifier = Modifier.size(18.dp)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    if (canComment) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedTextField(
                                                value = commentText,
                                                onValueChange = { if (it.length <= 1500) commentText = it },
                                                placeholder = { Text("Leave a gentle note...") },
                                                singleLine = true,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(
                                                onClick = {
                                                    val text = commentText
                                                    onAddComment(pub.id, text) { commentText = "" }
                                                },
                                                enabled = !isSaving && commentText.isNotBlank()
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Send,
                                                    contentDescription = "Send note",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(8.dp)) }
            }
        }
    }
}

@Composable
internal fun ReportStoryDialog(
    story: PublicStory,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (reason: String) -> Unit
) {
    var selectedReason by remember { mutableStateOf(ReportReasons.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.OutlinedFlag,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = { Text("Report Story") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Help keep the Sharing Wall thoughtful and safe. Why are you reporting this entry by ${story.authorDisplayName}?",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                ReportReasons.forEach { reason ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { selectedReason = reason }
                            .padding(vertical = 4.dp)
                    ) {
                        RadioButton(
                            selected = selectedReason == reason,
                            onClick = { selectedReason = reason }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = reason,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving,
                onClick = { onSubmit(selectedReason) },
                modifier = Modifier.testTag("submit_report_button")
            ) {
                Text("Submit Report")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

internal fun sharePlainText(context: Context, title: String, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, title))
}

@Composable
private fun WallCenterSpinner() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator(strokeWidth = 2.dp)
    }
}

@Composable
private fun WallErrorNotice(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.error.copy(alpha = 0.08f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(14.dp)
        )
    }
}

@Composable
private fun WallEmptyCard(title: String, body: String) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, JournalTheme.extra.hairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

internal data class SharedMediaItem(
    val url: String,
    val isVideo: Boolean
)

internal fun extractSharedMedia(
    mediaUrls: List<String>,
    mediaTypes: List<String>
): List<SharedMediaItem> =
    mediaUrls.mapIndexedNotNull { index, rawUrl ->
        if (!rawUrl.startsWith("https://")) return@mapIndexedNotNull null
        val type = mediaTypes.getOrNull(index)?.uppercase() ?: "IMAGE"
        SharedMediaItem(url = rawUrl, isVideo = type == "VIDEO")
    }

private fun formatSharedMediaLabel(items: List<SharedMediaItem>): String {
    val photos = items.count { !it.isVideo }
    val videos = items.count { it.isVideo }
    return buildList {
        if (photos > 0) add(if (photos == 1) "1 photo" else "$photos photos")
        if (videos > 0) add(if (videos == 1) "1 video" else "$videos videos")
    }.joinToString(" · ")
}

@Composable
internal fun SharedMediaBadge(items: List<SharedMediaItem>) {
    if (items.isEmpty()) return
    Surface(
        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f),
        shape = RoundedCornerShape(999.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.PhotoLibrary,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = formatSharedMediaLabel(items),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}

@Composable
internal fun SharedMediaStrip(
    mediaUrls: List<String>,
    mediaTypes: List<String>,
    modifier: Modifier = Modifier
) {
    val items = remember(mediaUrls, mediaTypes) {
        extractSharedMedia(mediaUrls, mediaTypes)
    }
    if (items.isEmpty()) return

    val extra = JournalTheme.extra
    var viewerIndex by remember(items) { mutableStateOf<Int?>(null) }

    viewerIndex?.let { startIdx ->
        MediaViewerDialog(
            items = items.map { ViewerMediaItem(uriString = it.url, isVideo = it.isVideo) },
            initialIndex = startIdx,
            onDismiss = { viewerIndex = null }
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items.forEachIndexed { index, item ->
            val description = if (item.isVideo) {
                "Open shared video ${index + 1}"
            } else {
                "Open shared photo ${index + 1}"
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, extra.hairline),
                color = if (item.isVideo) {
                    MaterialTheme.colorScheme.inverseSurface
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
                modifier = Modifier
                    .width(168.dp)
                    .height(124.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { viewerIndex = index }
                    .testTag("shared_media_item_$index")
            ) {
                if (item.isVideo) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.inverseSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PlayCircleOutline,
                                contentDescription = description,
                                tint = MaterialTheme.colorScheme.inverseOnSurface,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "Play video",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.inverseOnSurface
                            )
                        }
                    }
                } else {
                    AsyncImage(
                        model = item.url,
                        contentDescription = description,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@Composable
internal fun MutedAuthorsDialog(
    mutedAuthors: List<MutedAuthor>,
    onUnmute: (MutedAuthor) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.VisibilityOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Muted Authors") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Stories from these authors are hidden only in your personal Sharing Wall view.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (mutedAuthors.isEmpty()) {
                    Text(
                        text = "No authors are muted right now.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    mutedAuthors.forEach { muted ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = muted.mutedDisplayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { onUnmute(muted) }) {
                                    Text("Unmute")
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}
