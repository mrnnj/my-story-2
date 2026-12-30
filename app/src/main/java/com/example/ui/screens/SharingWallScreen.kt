package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CommentsDisabled
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.OutlinedFlag
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.example.data.model.CommentPolicy
import com.example.data.model.MutedAuthor
import com.example.data.model.PublicStory
import com.example.data.model.Question
import com.example.data.model.StoryCategory
import com.example.data.model.StoryComment
import com.example.data.model.UiState
import com.example.ui.components.CategoryBadge
import com.example.ui.components.formatJournalDate
import com.example.ui.theme.JournalTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharingWallScreen(
    currentUserId: String,
    publicStoriesState: UiState<List<PublicStory>>,
    commentsState: UiState<List<StoryComment>>,
    mutedAuthors: List<MutedAuthor> = emptyList(),
    isSaving: Boolean,
    onAnswerQuestion: (Question) -> Unit,
    onSelectPublicStory: (String?) -> Unit,
    onAddComment: (storyId: String, body: String, onDone: () -> Unit) -> Unit,
    onDeleteComment: (storyId: String, commentId: String) -> Unit,
    onReportPublicStory: (storyId: String, reason: String, onDone: () -> Unit) -> Unit,
    onMuteAuthor: (authorId: String, displayName: String) -> Unit = { _, _ -> },
    onUnmuteAuthor: (authorId: String, displayName: String) -> Unit = { _, _ -> },
    onQuickToggleComments: (storyId: String, allowComments: Boolean) -> Unit = { _, _ -> },
    onQuickUnpublishStory: (storyId: String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedPublicStory by remember { mutableStateOf<PublicStory?>(null) }
    var selectedQuestionGroup by remember { mutableStateOf<QuestionWallGroup?>(null) }
    var expandedSheetStoryId by remember { mutableStateOf<String?>(null) }
    var reportTarget by remember { mutableStateOf<PublicStory?>(null) }
    var muteTarget by remember { mutableStateOf<PublicStory?>(null) }
    var unpublishTarget by remember { mutableStateOf<PublicStory?>(null) }
    var showMutedDialog by remember { mutableStateOf(false) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<StoryCategory?>(null) }
    var viewMode by remember { mutableStateOf(WallViewMode.BY_QUESTION) }

    val context = LocalContext.current
    val extra = JournalTheme.extra

    if (showMutedDialog) {
        MutedAuthorsDialog(
            mutedAuthors = mutedAuthors,
            onUnmute = { muted -> onUnmuteAuthor(muted.mutedAuthorId, muted.mutedDisplayName) },
            onDismiss = { showMutedDialog = false }
        )
    }

    muteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { muteTarget = null },
            icon = {
                Icon(
                    imageVector = Icons.Outlined.VisibilityOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("Hide ${target.authorDisplayName}?") },
            text = {
                Text("Their shared stories will be hidden from your personal Sharing Wall view. You can unmute them anytime from the muted authors list.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onMuteAuthor(target.authorId, target.authorDisplayName)
                        muteTarget = null
                        selectedPublicStory = null
                        selectedQuestionGroup = null
                    }
                ) {
                    Text("Mute Author")
                }
            },
            dismissButton = {
                TextButton(onClick = { muteTarget = null }) { Text("Cancel") }
            }
        )
    }

    unpublishTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { unpublishTarget = null },
            title = { Text("Return story to Private?") },
            text = {
                Text("This removes “${target.title.ifBlank { target.questionText }}” from the Sharing Wall and deletes any publicly shared photos or videos. Your private journal copy stays safe.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onQuickUnpublishStory(target.id)
                        unpublishTarget = null
                    }
                ) {
                    Text("Make Private")
                }
            },
            dismissButton = {
                TextButton(onClick = { unpublishTarget = null }) { Text("Keep Shared") }
            }
        )
    }

    reportTarget?.let { target ->
        ReportStoryDialog(
            story = target,
            isSaving = isSaving,
            onDismiss = { reportTarget = null },
            onSubmit = { reason ->
                onReportPublicStory(target.id, reason) {
                    reportTarget = null
                }
            }
        )
    }

    selectedQuestionGroup?.let { group ->
        QuestionWallSheet(
            group = group,
            currentUserId = currentUserId,
            commentsState = commentsState,
            expandedStoryId = expandedSheetStoryId,
            isSaving = isSaving,
            onDismiss = {
                selectedQuestionGroup = null
                expandedSheetStoryId = null
                onSelectPublicStory(null)
            },
            onExpandStoryComments = { id ->
                expandedSheetStoryId = id
                onSelectPublicStory(id)
            },
            onAddComment = onAddComment,
            onDeleteComment = onDeleteComment,
            onAnswerQuestion = onAnswerQuestion,
            onReportStory = { story -> reportTarget = story },
            onMuteAuthor = { story -> muteTarget = story }
        )
    }

    selectedPublicStory?.let { pub ->
        val canComment = CommentPolicy.fromRaw(pub.commentPolicy) == CommentPolicy.ANYONE || pub.authorId == currentUserId
        var commentText by remember(pub.id) { mutableStateOf("") }

        ModalBottomSheet(
            onDismissRequest = {
                selectedPublicStory = null
                onSelectPublicStory(null)
            },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CategoryBadge(category = StoryCategory.fromRaw(pub.category))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = pub.authorDisplayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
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
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (pub.authorId != currentUserId) {
                            IconButton(
                                onClick = { muteTarget = pub }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.VisibilityOff,
                                    contentDescription = "Hide stories by ${pub.authorDisplayName}",
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { reportTarget = pub }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.OutlinedFlag,
                                    contentDescription = "Report story",
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (pub.title.isNotBlank()) {
                    Text(
                        text = pub.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Text(
                    text = "“${pub.questionText}”",
                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = pub.body,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                SharedMediaStrip(
                    mediaUrls = pub.mediaUrls,
                    mediaTypes = pub.mediaTypes
                )

                Text(
                    text = formatJournalDate(pub.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                HorizontalDivider(color = extra.hairline)

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (canComment) Icons.Outlined.ChatBubbleOutline else Icons.Outlined.CommentsDisabled,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (canComment) "Reader Notes" else "Author has turned off comments",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                when (commentsState) {
                    is UiState.Loading -> {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    }
                    is UiState.Error -> {
                        Text(
                            commentsState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    is UiState.Success -> {
                        val list = commentsState.data
                        if (list.isEmpty()) {
                            Text(
                                text = "No notes yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            list.forEach { comment ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = comment.authorDisplayName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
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
                                                    modifier = Modifier.size(18.dp),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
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
                            shape = RoundedCornerShape(14.dp),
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

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 20.dp, bottom = 12.dp)
            ) {
                Text(
                    text = "ONE QUESTION · MANY VOICES",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Sharing Wall",
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                sharingWallItems(
                    currentUserId = currentUserId,
                    publicStoriesState = publicStoriesState,
                    mutedAuthors = mutedAuthors,
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    selectedCategory = selectedCategory,
                    onSelectCategory = { selectedCategory = it },
                    viewMode = viewMode,
                    onViewModeChange = { viewMode = it },
                    onOpenQuestionGroup = { group ->
                        selectedQuestionGroup = group
                        expandedSheetStoryId = null
                        onSelectPublicStory(null)
                    },
                    onOpenStory = { pub ->
                        selectedPublicStory = pub
                        onSelectPublicStory(pub.id)
                    },
                    onAnswerQuestion = onAnswerQuestion,
                    onReportStory = { pub -> reportTarget = pub },
                    onMuteAuthor = { pub -> muteTarget = pub },
                    onOpenMutedDialog = { showMutedDialog = true },
                    onQuickToggleComments = onQuickToggleComments,
                    onQuickUnpublish = { pub -> unpublishTarget = pub }
                )
                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}
