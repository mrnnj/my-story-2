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
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.data.model.Question
import com.example.data.model.Story
import com.example.data.model.StoryVisibility
import com.example.data.model.SuggestedMoods
import com.example.ui.components.CategoryBadge
import com.example.ui.theme.JournalTheme

@Composable
fun StoryEditorScreen(
    question: Question,
    existingStory: Story?,
    isSaving: Boolean,
    authorDisplayName: String,
    onBack: () -> Unit,
    onSave: (
        title: String,
        body: String,
        mood: String,
        lifeStage: String,
        visibility: StoryVisibility,
        commentPolicy: CommentPolicy,
        mediaUris: List<String>,
        mediaTypes: List<String>
    ) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val extra = JournalTheme.extra

    var title by remember { mutableStateOf(existingStory?.title.orEmpty()) }
    var body by remember { mutableStateOf(existingStory?.body.orEmpty()) }
    var mood by remember { mutableStateOf(existingStory?.mood.orEmpty()) }
    var lifeStage by remember { mutableStateOf(existingStory?.lifeStage.orEmpty()) }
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
                        onSave(
                            title,
                            body,
                            mood,
                            lifeStage,
                            visibility,
                            commentPolicy,
                            mediaUris.toList(),
                            mediaTypes.toList()
                        )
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
                        Text("Preserve")
                    }
                }
            }

            HorizontalDivider(color = extra.hairline)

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
                    Text(
                        text = "${body.trim().split(Regex("\\s+")).count { it.isNotBlank() }} words",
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
                                    text = "Stored privately on your device using Android Photo Picker.",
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
                                            "Publish to Community"
                                        } else {
                                            "Private Entry (Default)"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (visibility == StoryVisibility.PUBLIC) {
                                            "Visible in Community as “$authorDisplayName”"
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
                                    text = "Who can comment on this story?",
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
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
