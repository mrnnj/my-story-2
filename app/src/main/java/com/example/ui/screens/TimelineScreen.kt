package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CommentsDisabled
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Send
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.CommentPolicy
import com.example.data.model.Milestone
import com.example.data.model.PublicStory
import com.example.data.model.Story
import com.example.data.model.StoryCategory
import com.example.data.model.StoryComment
import com.example.data.model.UiState
import com.example.ui.components.CategoryBadge
import com.example.ui.components.StoryCard
import com.example.ui.components.formatJournalDate
import com.example.ui.components.formatMonthName
import com.example.ui.theme.JournalTheme
import java.util.Calendar

private enum class TimelineTab(val label: String) {
    STORIES("My Stories"),
    TIMELINE("Milestones"),
    COMMUNITY("Community")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimelineScreen(
    currentUserId: String,
    storiesState: UiState<List<Story>>,
    milestonesState: UiState<List<Milestone>>,
    publicStoriesState: UiState<List<PublicStory>>,
    commentsState: UiState<List<StoryComment>>,
    isSaving: Boolean,
    onOpenStory: (Story) -> Unit,
    onAddMilestone: (title: String, note: String, year: Int, month: Int, category: StoryCategory, onDone: () -> Unit) -> Unit,
    onDeleteMilestone: (String) -> Unit,
    onSelectPublicStory: (String?) -> Unit,
    onAddComment: (storyId: String, body: String, onDone: () -> Unit) -> Unit,
    onDeleteComment: (storyId: String, commentId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableStateOf(TimelineTab.STORIES) }
    var showMilestoneDialog by remember { mutableStateOf(false) }
    var selectedPublicStory by remember { mutableStateOf<PublicStory?>(null) }

    val extra = JournalTheme.extra

    if (showMilestoneDialog) {
        AddMilestoneDialog(
            isSaving = isSaving,
            onDismiss = { showMilestoneDialog = false },
            onSave = { title, note, year, month, cat ->
                onAddMilestone(title, note, year, month, cat) {
                    showMilestoneDialog = false
                }
            }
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
                    Text(
                        text = pub.authorDisplayName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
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
                        Text(commentsState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "YOUR STORY OVER TIME",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Timeline",
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    if (activeTab == TimelineTab.TIMELINE) {
                        Button(
                            onClick = { showMilestoneDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("add_milestone_button")
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Milestone")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    TimelineTab.entries.forEachIndexed { index, tab ->
                        SegmentedButton(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            shape = SegmentedButtonDefaults.itemShape(index, TimelineTab.entries.size),
                            modifier = Modifier.testTag("timeline_tab_${tab.name.lowercase()}")
                        ) {
                            Text(tab.label, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (activeTab) {
                    TimelineTab.STORIES -> {
                        when (storiesState) {
                            is UiState.Loading -> item { CenterSpinner() }
                            is UiState.Error -> item { ErrorNotice(storiesState.message) }
                            is UiState.Success -> {
                                val stories = storiesState.data
                                if (stories.isEmpty()) {
                                    item {
                                        EmptyCard("No preserved stories yet", "Answer any question from Today or the Library to begin your private archive.")
                                    }
                                } else {
                                    items(stories, key = { it.id }) { story ->
                                        StoryCard(story = story, onClick = { onOpenStory(story) })
                                    }
                                }
                            }
                        }
                    }

                    TimelineTab.TIMELINE -> {
                        when (milestonesState) {
                            is UiState.Loading -> item { CenterSpinner() }
                            is UiState.Error -> item { ErrorNotice(milestonesState.message) }
                            is UiState.Success -> {
                                val milestones = milestonesState.data
                                if (milestones.isEmpty()) {
                                    item {
                                        EmptyCard(
                                            "Your life timeline is open",
                                            "Mark the moments that shaped you — a move, a graduation, a concert, a quiet turning point."
                                        )
                                    }
                                } else {
                                    items(milestones, key = { it.id }) { ms ->
                                        val cat = StoryCategory.fromRaw(ms.category)
                                        Surface(
                                            color = MaterialTheme.colorScheme.surface,
                                            shape = RoundedCornerShape(18.dp),
                                            border = BorderStroke(1.dp, extra.hairline),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(16.dp),
                                                verticalAlignment = Alignment.Top
                                            ) {
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    modifier = Modifier.width(56.dp)
                                                ) {
                                                    Text(
                                                        text = ms.year.toString(),
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                    Text(
                                                        text = formatMonthName(ms.month.toInt()),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Spacer(modifier = Modifier.height(6.dp))
                                                    Box(
                                                        modifier = Modifier
                                                            .size(10.dp)
                                                            .background(cat.accent, CircleShape)
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(
                                                            imageVector = Icons.Outlined.Flag,
                                                            contentDescription = null,
                                                            tint = cat.accent,
                                                            modifier = Modifier.size(15.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            text = cat.shortName,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = cat.accent
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Text(
                                                        text = ms.title,
                                                        style = MaterialTheme.typography.titleLarge,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    if (ms.note.isNotBlank()) {
                                                        Spacer(modifier = Modifier.height(6.dp))
                                                        Text(
                                                            text = ms.note,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                                IconButton(onClick = { onDeleteMilestone(ms.id) }) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.DeleteOutline,
                                                        contentDescription = "Remove milestone",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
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

                    TimelineTab.COMMUNITY -> {
                        item {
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
                                        text = "No likes, follower counts, or competition — only stories people chose to share.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        when (publicStoriesState) {
                            is UiState.Loading -> item { CenterSpinner() }
                            is UiState.Error -> item { ErrorNotice(publicStoriesState.message) }
                            is UiState.Success -> {
                                val pubs = publicStoriesState.data
                                if (pubs.isEmpty()) {
                                    item {
                                        EmptyCard(
                                            "A quiet reading room",
                                            "When you choose to publish a story from the editor, it appears here under your real name, pen name, or anonymously."
                                        )
                                    }
                                } else {
                                    items(pubs, key = { it.id }) { pub ->
                                        val cat = StoryCategory.fromRaw(pub.category)
                                        val openComments = CommentPolicy.fromRaw(pub.commentPolicy) == CommentPolicy.ANYONE
                                        Surface(
                                            color = MaterialTheme.colorScheme.surface,
                                            shape = RoundedCornerShape(20.dp),
                                            border = BorderStroke(1.dp, extra.hairline),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(20.dp))
                                                .clickable {
                                                    selectedPublicStory = pub
                                                    onSelectPublicStory(pub.id)
                                                }
                                        ) {
                                            Column(modifier = Modifier.padding(18.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    CategoryBadge(category = cat)
                                                    Text(
                                                        text = pub.authorDisplayName,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(10.dp))
                                                if (pub.title.isNotBlank()) {
                                                    Text(
                                                        text = pub.title,
                                                        style = MaterialTheme.typography.headlineSmall,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                }
                                                Text(
                                                    text = "“${pub.questionText}”",
                                                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2
                                                )
                                                Spacer(modifier = Modifier.height(10.dp))
                                                Text(
                                                    text = pub.body,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 4
                                                )
                                                Spacer(modifier = Modifier.height(12.dp))
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = formatJournalDate(pub.createdAt),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Text(
                                                        text = if (openComments) "Open to gentle notes" else "Comments off",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (openComments) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun AddMilestoneDialog(
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (title: String, note: String, year: Int, month: Int, category: StoryCategory) -> Unit
) {
    val currentYear = Calendar.getInstance().get(Calendar.YEAR)
    var title by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var yearStr by remember { mutableStateOf(currentYear.toString()) }
    var month by remember { mutableIntStateOf(Calendar.getInstance().get(Calendar.MONTH) + 1) }
    var category by remember { mutableStateOf(StoryCategory.PERSONAL_LIFE) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Life Milestone") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 120) title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = yearStr,
                        onValueChange = { if (it.length <= 4) yearStr = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Year") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = month.toString(),
                        onValueChange = { raw ->
                            val parsed = raw.filter { it.isDigit() }.toIntOrNull()
                            if (parsed != null) month = parsed.coerceIn(1, 12)
                        },
                        label = { Text("Month (1-12)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 1000) note = it },
                    label = { Text("Memory note (optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StoryCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.shortName) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving && title.isNotBlank() && (yearStr.toIntOrNull() ?: 0) in 1900..2100,
                onClick = {
                    val y = yearStr.toIntOrNull() ?: currentYear
                    onSave(title, note, y, month, category)
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun CenterSpinner() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(strokeWidth = 2.dp)
    }
}

@Composable
private fun ErrorNotice(message: String) {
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
private fun EmptyCard(title: String, body: String) {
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
