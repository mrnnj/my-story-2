package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.CommentPolicy
import com.example.data.model.IdentityMode
import com.example.data.model.Question
import com.example.data.model.Story
import com.example.data.model.StoryDraft
import com.example.data.model.StoryVisibility
import com.example.data.model.SuggestedMoods
import com.example.data.model.UploadProgressState
import com.example.ui.components.CategoryBadge
import com.example.ui.components.MediaViewerDialog
import com.example.ui.components.ViewerMediaItem
import com.example.ui.theme.JournalTheme
import kotlinx.coroutines.delay

@Composable
fun StoryEditorScreen(
    question: Question,
    existingStory: Story?,
    isSaving: Boolean,
    uploadProgress: UploadProgressState? = null,
    authorDisplayName: String,
    authorIdentityMode: IdentityMode,
    onLoadDraft: suspend (String) -> StoryDraft? = { null },
    onSaveDraft: (StoryDraft) -> Unit = {},
    onClearDraft: (String) -> Unit = {},
    onBack: () -> Unit,
    onSave: (
        title: String,
        body: String,
        mood: String,
        lifeStage: String,
        visibility: StoryVisibility,
        commentPolicy: CommentPolicy,
        mediaUris: List<String>,
        mediaTypes: List<String>,
        shareMedia: Boolean
    ) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val extra = JournalTheme.extra

    var title by remember { mutableStateOf(existingStory?.title.orEmpty()) }
    var body by remember { mutableStateOf(existingStory?.body.orEmpty()) }
    var mood by remember { mutableStateOf(existingStory?.mood.orEmpty()) }
    var lifeStage by remember { mutableStateOf(existingStory?.lifeStage.orEmpty()) }
    var draftLoaded by remember { mutableStateOf(existingStory != null) }
    var draftRestoredBanner by remember { mutableStateOf(false) }
    var draftSavedHint by remember { mutableStateOf(false) }
    var viewerIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(question.id, existingStory?.id) {
        if (existingStory == null) {
            val saved = onLoadDraft(question.id)
            if (saved != null && saved.hasContent()) {
                title = saved.title
                body = saved.body
                mood = saved.mood
                lifeStage = saved.lifeStage
                draftRestoredBanner = true
            }
        }
        draftLoaded = true
    }

    LaunchedEffect(draftLoaded, title, body, mood, lifeStage) {
        if (existingStory != null || !draftLoaded) return@LaunchedEffect
        delay(650L)
        val draft = StoryDraft(
            questionId = question.id,
            title = title,
            body = body,
            mood = mood,
            lifeStage = lifeStage
        )
        onSaveDraft(draft)
        draftSavedHint = draft.hasContent()
    }

    var visibility by remember {
        mutableStateOf(
            if (existingStory != null) StoryVisibility.fromRaw(existingStory.visibility)
            else StoryVisibility.PRIVATE
        )
    }
    var commentPolicy by remember {
        mutableStateOf(
            if (existingStory != null) CommentPolicy.fromRaw(existingStory.commentPolicy)
            else CommentPolicy.NOBODY
        )
    }

    val mediaUris = remember {
        mutableStateListOf<String>().apply { addAll(existingStory?.mediaUris.orEmpty()) }
    }
    val mediaTypes = remember {
        mutableStateListOf<String>().apply { addAll(existingStory?.mediaTypes.orEmpty()) }
    }
    var shareMedia by remember {
        mutableStateOf(existingStory?.shareMedia ?: false)
    }
    var showPublishConfirmDialog by remember { mutableStateOf(false) }

    viewerIndex?.let { startIdx ->
        val viewerItems = remember(mediaUris.toList(), mediaTypes.toList()) {
            mediaUris.mapIndexed { idx, uri ->
                ViewerMediaItem(
                    uriString = uri,
                    isVideo = mediaTypes.getOrNull(idx) == "VIDEO"
                )
            }
        }
        MediaViewerDialog(
            items = viewerItems,
            initialIndex = startIdx,
            onDismiss = { viewerIndex = null }
        )
    }

    val wasAlreadyPublic = existingStory != null &&
        StoryVisibility.fromRaw(existingStory.visibility) == StoryVisibility.PUBLIC

    if (showPublishConfirmDialog) {
        val displayTitle = title.trim().ifEmpty { "Untitled story" }
        val itemCount = mediaUris.size
        val mediaLabel = if (itemCount == 1) "photo or video" else "photos or videos"
        val mediaStatus = when {
            itemCount == 0 -> "Not shared publicly"
            !shareMedia -> "Private — kept on your device"
            else -> "Shared publicly ($itemCount)"
        }
        val mediaSummary = when {
            itemCount == 0 -> "No media attached. Nothing will be shared."
            !shareMedia -> "$itemCount attached $mediaLabel — stays on your device and will NOT be uploaded or included in the public post."
            else -> "$itemCount attached $mediaLabel — will be uploaded to the Sharing Wall and removed automatically if you switch back to Private."
        }
        val commentsSummary = if (commentPolicy == CommentPolicy.ANYONE) {
            "Open comments — signed-in readers may leave notes (you can turn this off anytime)."
        } else {
            "Comments off — readers cannot leave comments."
        }

        AlertDialog(
            onDismissRequest = { showPublishConfirmDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Outlined.Public,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
            },
            title = { Text("Confirm Public Sharing") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Please review exactly what will become publicly readable before publishing:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, extra.hairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ConfirmSummaryRow(
                                label = "STORY TITLE & QUESTION",
                                value = displayTitle,
                                detail = "“${question.text}”",
                                detailItalic = true
                            )
                            HorizontalDivider(color = extra.hairline)
                            ConfirmSummaryRow(
                                label = "PUBLIC AUTHOR IDENTITY",
                                value = "${authorIdentityMode.label} — $authorDisplayName",
                                detail = "Your private account email and profile details are never exposed."
                            )
                            HorizontalDivider(color = extra.hairline)
                            ConfirmSummaryRow(
                                label = "VISIBILITY",
                                value = "Public on Sharing Wall",
                                detail = "Readable by others in the app and companion web wall. You can return it to Private anytime."
                            )
                            HorizontalDivider(color = extra.hairline)
                            ConfirmSummaryRow(
                                label = "COMMENTS",
                                value = commentPolicy.label,
                                detail = commentsSummary
                            )
                            HorizontalDivider(color = extra.hairline)
                            ConfirmSummaryRow(
                                label = "PHOTOS & VIDEOS",
                                value = mediaStatus,
                                detail = mediaSummary
                            )
                        }
                    }
                    Text(
                        text = "Reflections you add later in the Reflection Room always remain private.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPublishConfirmDialog = false
                        onSave(
                            title,
                            body,
                            mood,
                            lifeStage,
                            visibility,
                            commentPolicy,
                            mediaUris.toList(),
                            mediaTypes.toList(),
                            shareMedia && mediaUris.isNotEmpty()
                        )
                    },
                    modifier = Modifier.testTag("confirm_publish_button")
                ) {
                    Text("Publish Story")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showPublishConfirmDialog = false },
                    modifier = Modifier.testTag("cancel_publish_button")
                ) {
                    Text("Keep Editing")
                }
            }
        )
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris: List<Uri> ->
        uris.forEach { uri ->
            if (mediaUris.size < 10) {
                try {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: SecurityException) {
                    // Best effort — transient read permission still works in session
                }
                val mime = context.contentResolver.getType(uri).orEmpty()
                val type = if (mime.startsWith("video/")) "VIDEO" else "IMAGE"
                mediaUris.add(uri.toString())
                mediaTypes.add(type)
            }
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("editor_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                    Text(
                        text = if (existingStory == null) "New Story" else "Edit Story",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                Button(
                    onClick = {
                        if (visibility == StoryVisibility.PUBLIC && !wasAlreadyPublic) {
                            showPublishConfirmDialog = true
                        } else {
                            onSave(
                                title,
                                body,
                                mood,
                                lifeStage,
                                visibility,
                                commentPolicy,
                                mediaUris.toList(),
                                mediaTypes.toList(),
                                visibility == StoryVisibility.PUBLIC && shareMedia && mediaUris.isNotEmpty()
                            )
                        }
                    },
                    enabled = !isSaving && body.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .testTag("save_story_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text(if (visibility == StoryVisibility.PUBLIC && !wasAlreadyPublic) "Review & Publish" else "Preserve")
                    }
                }
            }

            HorizontalDivider(color = extra.hairline)

            AnimatedVisibility(visible = uploadProgress != null) {
                uploadProgress?.let { prog ->
                    val pct = (prog.fraction * 100f).toInt().coerceIn(0, 100)
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("upload_progress_banner")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Uploading media ${prog.current} of ${prog.total} · $pct%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            LinearProgressIndicator(
                                progress = { prog.fraction.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .align(Alignment.CenterHorizontally)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                AnimatedVisibility(visible = draftRestoredBanner) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("draft_restored_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Unfinished draft restored",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            TextButton(
                                onClick = {
                                    title = ""
                                    body = ""
                                    mood = ""
                                    lifeStage = ""
                                    draftRestoredBanner = false
                                    draftSavedHint = false
                                    onClearDraft(question.id)
                                },
                                modifier = Modifier.testTag("discard_draft_button")
                            ) {
                                Text("Discard")
                            }
                        }
                    }
                }
                // Prompt card
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, extra.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        CategoryBadge(category = question.category)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = question.text,
                            style = MaterialTheme.typography.headlineSmall.copy(fontStyle = FontStyle.Italic),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Optional Story Title
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 120) title = it },
                    label = { Text("Chapter title (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedBorderColor = extra.hairline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("story_title_input")
                )

                // Writing area
                OutlinedTextField(
                    value = body,
                    onValueChange = { if (it.length <= 20000) body = it },
                    placeholder = { Text("Begin wherever the memory starts...") },
                    textStyle = MaterialTheme.typography.bodyLarge,
                    minLines = 8,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedBorderColor = extra.hairline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("story_body_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val wordCount = body.trim().split(Regex("\\s+")).count { it.isNotBlank() }
                    val leftLabel = buildString {
                        append("$wordCount words")
                        if (existingStory == null && draftSavedHint) append(" · Draft saved")
                    }
                    Text(
                        text = leftLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${body.length} / 20000",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Mood selector
                Column {
                    Text(
                        text = "How did this memory feel?",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SuggestedMoods.forEach { m ->
                            FilterChip(
                                selected = mood == m,
                                onClick = { mood = if (mood == m) "" else m },
                                label = { Text(m) }
                            )
                        }
                    }
                }

                // Life stage tag
                OutlinedTextField(
                    value = lifeStage,
                    onValueChange = { if (it.length <= 60) lifeStage = it },
                    label = { Text("Season of life (optional, e.g. College Years)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedBorderColor = extra.hairline
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                // Zero-permission Photo & Video attachments
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, extra.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Photos & Videos",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Private on your device by default. Only uploaded if you opt in below (max 25 MB each).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                },
                                modifier = Modifier.testTag("attach_media_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AddPhotoAlternate,
                                    contentDescription = "Attach photos or videos",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        if (mediaUris.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                mediaUris.forEachIndexed { idx, uriStr ->
                                    val isVideo = mediaTypes.getOrNull(idx) == "VIDEO"
                                    Box(
                                        modifier = Modifier
                                            .size(88.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                            .clickable { viewerIndex = idx }
                                    ) {
                                        if (isVideo) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(Color(0xFF28201B)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.PlayCircleOutline,
                                                    contentDescription = "Attached video",
                                                    tint = Color(0xFFFFF8EC),
                                                    modifier = Modifier.size(32.dp)
                                                )
                                            }
                                        } else {
                                            AsyncImage(
                                                model = Uri.parse(uriStr),
                                                contentDescription = "Attached photo ${idx + 1}",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(24.dp)
                                                .background(Color(0xB3000000), CircleShape)
                                                .clickable {
                                                    mediaUris.removeAt(idx)
                                                    if (idx < mediaTypes.size) mediaTypes.removeAt(idx)
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Close,
                                                contentDescription = "Remove attachment",
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Privacy & Optional Community Publishing
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, extra.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (visibility == StoryVisibility.PUBLIC) Icons.Outlined.Public else Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = if (visibility == StoryVisibility.PUBLIC) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = if (visibility == StoryVisibility.PUBLIC) {
                                            "Share on Sharing Wall"
                                        } else {
                                            "Private Entry (Default)"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (visibility == StoryVisibility.PUBLIC) {
                                            "Readable on the public wall as “$authorDisplayName”"
                                        } else {
                                            "Only you can read this story."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = visibility == StoryVisibility.PUBLIC,
                                onCheckedChange = { isPub ->
                                    if (isPub && visibility != StoryVisibility.PUBLIC) {
                                        // Always default comments AND media sharing to off when opting into sharing.
                                        commentPolicy = CommentPolicy.NOBODY
                                        shareMedia = false
                                    }
                                    visibility = if (isPub) StoryVisibility.PUBLIC else StoryVisibility.PRIVATE
                                },
                                modifier = Modifier.testTag("publish_visibility_switch")
                            )
                        }

                        AnimatedVisibility(visible = visibility == StoryVisibility.PUBLIC) {
                            Column(modifier = Modifier.padding(top = 14.dp)) {
                                HorizontalDivider(color = extra.hairline)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Public identity: ${authorIdentityMode.label} (“$authorDisplayName”)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Your private account email is never shown.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (mediaUris.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    HorizontalDivider(color = extra.hairline)
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Also share attached photos & videos",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = if (shareMedia) {
                                                    "${mediaUris.size} ${if (mediaUris.size == 1) "item" else "items"} will be uploaded to the Sharing Wall and deleted if you unpublish."
                                                } else {
                                                    "Off by default — your media stays private on your device."
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = shareMedia,
                                            onCheckedChange = { shareMedia = it },
                                            modifier = Modifier.testTag("share_media_switch")
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                HorizontalDivider(color = extra.hairline)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Who can comment on this story? (Off by default)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CommentPolicy.entries.forEach { policy ->
                                        FilterChip(
                                            selected = commentPolicy == policy,
                                            onClick = { commentPolicy = policy },
                                            label = { Text(policy.label) },
                                            modifier = Modifier.testTag("comment_policy_${policy.name.lowercase()}")
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "You can turn comments off, stop sharing media, or switch this story back to Private anytime.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun ConfirmSummaryRow(
    label: String,
    value: String,
    detail: String,
    detailItalic: Boolean = false
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = detail,
            style = if (detailItalic) {
                MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic)
            } else {
                MaterialTheme.typography.bodySmall
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
