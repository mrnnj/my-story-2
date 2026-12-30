package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.CustomQuestion
import com.example.data.model.Question
import com.example.data.model.StoryCategory
import com.example.data.questions.QuestionBank
import com.example.ui.components.CategoryBadge
import com.example.ui.theme.JournalTheme

@Composable
fun LibraryScreen(
    answeredQuestionIds: Set<String>,
    customQuestions: List<CustomQuestion> = emptyList(),
    isSaving: Boolean = false,
    onAddCustomQuestion: (StoryCategory, String, () -> Unit) -> Unit = { _, _, _ -> },
    onDeleteCustomQuestion: (String) -> Unit = {},
    onSelectQuestion: (Question) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<StoryCategory?>(null) }
    var showOnlyCustom by remember { mutableStateOf(false) }
    var showOnlyUnanswered by remember { mutableStateOf(false) }
    var showNewPromptDialog by remember { mutableStateOf(false) }
    var deletePromptTarget by remember { mutableStateOf<Question?>(null) }

    val customAsQuestions = remember(customQuestions) {
        customQuestions.map { it.toQuestion() }
    }
    val totalPromptCount = QuestionBank.totalCount + customAsQuestions.size

    val filteredQuestions by remember(
        searchQuery,
        selectedCategory,
        showOnlyCustom,
        showOnlyUnanswered,
        answeredQuestionIds,
        customAsQuestions
    ) {
        derivedStateOf {
            val q = searchQuery.trim().lowercase()
            val matchingCustom = customAsQuestions.filter { item ->
                val matchesCat = selectedCategory == null || item.category == selectedCategory
                val matchesText = q.isEmpty() || item.text.lowercase().contains(q)
                val matchesUnanswered = !showOnlyUnanswered || item.id !in answeredQuestionIds
                matchesCat && matchesText && matchesUnanswered
            }
            if (showOnlyCustom) {
                matchingCustom
            } else {
                val matchingBuiltIn = QuestionBank.filter(searchQuery, selectedCategory).filter { item ->
                    !showOnlyUnanswered || item.id !in answeredQuestionIds
                }
                matchingCustom + matchingBuiltIn
            }
        }
    }

    if (showNewPromptDialog) {
        var promptText by remember { mutableStateOf("") }
        var promptCategory by remember { mutableStateOf(selectedCategory ?: StoryCategory.PERSONAL_LIFE) }
        AlertDialog(
            onDismissRequest = { showNewPromptDialog = false },
            title = { Text("New Custom Prompt") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Write a personal question you'd like to preserve in your own Library.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = promptText,
                        onValueChange = { if (it.length <= 300) promptText = it },
                        label = { Text("Your question") },
                        placeholder = { Text("e.g. What tradition do I want to pass on?") },
                        minLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_prompt_input")
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StoryCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = promptCategory == cat,
                                onClick = { promptCategory = cat },
                                label = { Text(cat.shortName) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isSaving && promptText.trim().length >= 3,
                    onClick = {
                        onAddCustomQuestion(promptCategory, promptText) {
                            showNewPromptDialog = false
                        }
                    },
                    modifier = Modifier.testTag("save_custom_prompt_button")
                ) {
                    Text("Add Prompt")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewPromptDialog = false }) { Text("Cancel") }
            }
        )
    }

    deletePromptTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deletePromptTarget = null },
            title = { Text("Remove custom prompt?") },
            text = {
                Text("This removes “${target.text}” from your Library. Any stories you already wrote for it will stay safe.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteCustomQuestion(target.id)
                        deletePromptTarget = null
                    }
                ) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletePromptTarget = null }) { Text("Keep") }
            }
        )
    }

    val extra = JournalTheme.extra

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter)
        ) {
            // Header + Search
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 20.dp, bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (customAsQuestions.isEmpty()) {
                                "${QuestionBank.totalCount} ORIGINAL PROMPTS"
                            } else {
                                "$totalPromptCount PROMPTS · ${customAsQuestions.size} CUSTOM"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Question Library",
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { showNewPromptDialog = true }
                                .testTag("add_custom_prompt_button")
                        ) {
                            Box(
                                modifier = Modifier.size(48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = "Add custom prompt",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    val pool = filteredQuestions.ifEmpty { customAsQuestions + QuestionBank.allQuestions }
                                    val pick = pool.randomOrNull() ?: QuestionBank.randomQuestion(category = selectedCategory)
                                    onSelectQuestion(pick)
                                }
                                .testTag("surprise_me_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Shuffle,
                                    contentDescription = "Pick a random question",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Surprise",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search movies, childhood, songs, fear...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Outlined.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = extra.hairline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("library_search_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Category chips row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedCategory == null && !showOnlyCustom,
                        onClick = {
                            selectedCategory = null
                            showOnlyCustom = false
                        },
                        label = { Text("All ($totalPromptCount)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("category_chip_all")
                    )
                    if (customAsQuestions.isNotEmpty()) {
                        FilterChip(
                            selected = showOnlyCustom,
                            onClick = {
                                showOnlyCustom = !showOnlyCustom
                                if (showOnlyCustom) selectedCategory = null
                            },
                            label = { Text("Custom (${customAsQuestions.size})") },
                            modifier = Modifier.testTag("category_chip_custom")
                        )
                    }
                    StoryCategory.entries.forEach { cat ->
                        val count = QuestionBank.countByCategory(cat) + customAsQuestions.count { it.category == cat }
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = {
                                showOnlyCustom = false
                                selectedCategory = if (selectedCategory == cat) null else cat
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = cat.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("${cat.shortName} ($count)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = cat.accent.copy(alpha = 0.2f),
                                selectedLabelColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.testTag("category_chip_${cat.name.lowercase()}")
                        )
                    }
                }

                // Result count + Unanswered toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${filteredQuestions.size} questions shown",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilterChip(
                        selected = showOnlyUnanswered,
                        onClick = { showOnlyUnanswered = !showOnlyUnanswered },
                        label = { Text("Unanswered only") },
                        modifier = Modifier.testTag("unanswered_filter_chip")
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filteredQuestions, key = { it.id }) { question ->
                    val isAnswered = question.id in answeredQuestionIds
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, extra.hairline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onSelectQuestion(question) }
                            .testTag("question_card_${question.id}")
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CategoryBadge(category = question.category)
                                    if (question.isCustom) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            Text(
                                                text = "Custom",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (question.isCustom) {
                                        IconButton(
                                            onClick = { deletePromptTarget = question },
                                            modifier = Modifier.testTag("delete_custom_prompt_${question.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = "Delete custom prompt",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    if (isAnswered) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Outlined.CheckCircle,
                                                contentDescription = "Story written",
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Preserved",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = Icons.Outlined.Create,
                                            contentDescription = "Answer question",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = question.text,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (filteredQuestions.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No questions match that search yet. Try a gentler keyword.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}
