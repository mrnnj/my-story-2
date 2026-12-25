package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PreferencesStore
import com.example.data.StoryRepository
import com.example.data.model.CommentPolicy
import com.example.data.model.IdentityMode
import com.example.data.model.JournalThemeId
import com.example.data.model.Milestone
import com.example.data.model.PublicStory
import com.example.data.model.Question
import com.example.data.model.Reflection
import com.example.data.model.Story
import com.example.data.model.StoryCategory
import com.example.data.model.StoryComment
import com.example.data.model.StoryVisibility
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.questions.QuestionBank
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: StoryRepository,
    private val preferencesStore: PreferencesStore,
    val currentUserId: String,
    private val fallbackDisplayName: String,
    private val onThemeApplied: (JournalThemeId) -> Unit,
    private val onWidgetQuestionChanged: (Question) -> Unit
) : ViewModel() {

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _dailyQuestion = MutableStateFlow(QuestionBank.dailyQuestion())
    val dailyQuestion: StateFlow<Question> = _dailyQuestion.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { profile ->
            if (profile != null) {
                val remoteTheme = JournalThemeId.fromRaw(profile.themeId)
                onThemeApplied(remoteTheme)
                viewModelScope.launch { preferencesStore.saveThemeId(remoteTheme) }
            }
            UiState.Success(profile)
        }
        .catch { error ->
            handleFlowError(error, "profile") { emit(UiState.Error(it)) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val storiesState: StateFlow<UiState<List<Story>>> = repository.observeStories(currentUserId)
        .map<List<Story>, UiState<List<Story>>> { UiState.Success(it) }
        .catch { error ->
            handleFlowError(error, "stories") { emit(UiState.Error(it)) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val milestonesState: StateFlow<UiState<List<Milestone>>> = repository.observeMilestones(currentUserId)
        .map<List<Milestone>, UiState<List<Milestone>>> { UiState.Success(it) }
        .catch { error ->
            handleFlowError(error, "milestones") { emit(UiState.Error(it)) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val publicStoriesState: StateFlow<UiState<List<PublicStory>>> = repository.observePublicStories()
        .map<List<PublicStory>, UiState<List<PublicStory>>> { UiState.Success(it) }
        .catch { error ->
            handleFlowError(error, "public stories") { emit(UiState.Error(it)) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val _selectedStoryId = MutableStateFlow<String?>(null)
    val reflectionsState: StateFlow<UiState<List<Reflection>>> = _selectedStoryId
        .flatMapLatest { storyId ->
            if (storyId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeReflections(currentUserId, storyId)
                    .map<List<Reflection>, UiState<List<Reflection>>> { UiState.Success(it) }
                    .catch { error ->
                        handleFlowError(error, "reflections") { emit(UiState.Error(it)) }
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val _selectedPublicStoryId = MutableStateFlow<String?>(null)
    val commentsState: StateFlow<UiState<List<StoryComment>>> = _selectedPublicStoryId
        .flatMapLatest { storyId ->
            if (storyId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeComments(storyId)
                    .map<List<StoryComment>, UiState<List<StoryComment>>> { UiState.Success(it) }
                    .catch { error ->
                        handleFlowError(error, "comments") { emit(UiState.Error(it)) }
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    init {
        viewModelScope.launch {
            val savedTheme = preferencesStore.themeIdFlow.first()
            onThemeApplied(savedTheme)
            repository.ensureProfile(currentUserId, fallbackDisplayName, savedTheme)

            val savedQid = preferencesStore.currentQuestionIdFlow.first()
            val resolved = savedQid?.let { QuestionBank.byId(it) } ?: QuestionBank.dailyQuestion()
            _dailyQuestion.value = resolved
            onWidgetQuestionChanged(resolved)
        }
    }

    fun selectStoryForReflections(storyId: String?) {
        _selectedStoryId.value = storyId
    }

    fun selectPublicStoryForComments(storyId: String?) {
        _selectedPublicStoryId.value = storyId
    }

    fun pickAnotherDailyQuestion(category: StoryCategory? = null) {
        val next = QuestionBank.randomQuestion(excludingId = _dailyQuestion.value.id, category = category)
        setDailyQuestion(next)
    }

    fun setDailyQuestion(question: Question) {
        _dailyQuestion.value = question
        onWidgetQuestionChanged(question)
        viewModelScope.launch {
            preferencesStore.saveDailyQuestionId(question.id)
        }
    }

    fun refreshDailyQuestionFromPrefs() {
        viewModelScope.launch {
            val savedQid = preferencesStore.currentQuestionIdFlow.first()
            val q = savedQid?.let { QuestionBank.byId(it) } ?: QuestionBank.dailyQuestion()
            _dailyQuestion.value = q
        }
    }

    fun saveStory(
        existing: Story?,
        question: Question,
        title: String,
        body: String,
        mood: String,
        lifeStage: String,
        visibility: StoryVisibility,
        commentPolicy: CommentPolicy,
        mediaUris: List<String>,
        mediaTypes: List<String>,
        onSuccess: (String) -> Unit
    ) {
        if (body.trim().isEmpty()) {
            _messages.tryEmit("Write a few words before saving your story.")
            return
        }
        val profile = (profileState.value as? UiState.Success)?.data
        val identityMode = IdentityMode.fromRaw(profile?.identityMode)
        val authorDisplayName = profile?.resolveDisplayName(fallbackDisplayName) ?: fallbackDisplayName

        viewModelScope.launch {
            _isSaving.value = true
            val result = if (existing == null) {
                repository.createStory(
                    question = question,
                    title = title,
                    body = body,
                    mood = mood,
                    lifeStage = lifeStage,
                    visibility = visibility,
                    commentPolicy = commentPolicy,
                    authorDisplayName = authorDisplayName,
                    identityMode = identityMode,
                    mediaUris = mediaUris,
                    mediaTypes = mediaTypes
                )
            } else {
                repository.updateStory(
                    existing = existing,
                    title = title,
                    body = body,
                    mood = mood,
                    lifeStage = lifeStage,
                    visibility = visibility,
                    commentPolicy = commentPolicy,
                    authorDisplayName = authorDisplayName,
                    identityMode = identityMode,
                    mediaUris = mediaUris,
                    mediaTypes = mediaTypes
                ).map { existing.id }
            }
            _isSaving.value = false
            result.onSuccess { storyId ->
                _messages.tryEmit(
                    if (visibility == StoryVisibility.PUBLIC) {
                        "Story preserved and published to Community."
                    } else {
                        "Story preserved privately."
                    }
                )
                onSuccess(storyId)
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Couldn't save story right now.")
            }
        }
    }

    fun deleteStory(storyId: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteStory(storyId)
            _isSaving.value = false
            result.onSuccess {
                _messages.tryEmit("Story removed from your journal.")
                onSuccess()
            }.onFailure {
                _messages.tryEmit("Couldn't remove story. Please try again.")
            }
        }
    }

    fun addReflection(
        storyId: String,
        body: String,
        perspectiveTag: String,
        mood: String,
        onSuccess: () -> Unit
    ) {
        if (body.trim().isEmpty()) {
            _messages.tryEmit("Share your new perspective before saving.")
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addReflection(storyId, body, perspectiveTag, mood)
            _isSaving.value = false
            result.onSuccess {
                _messages.tryEmit("Reflection added. Your original story remains untouched.")
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Couldn't save reflection.")
            }
        }
    }

    fun addMilestone(
        title: String,
        note: String,
        year: Int,
        month: Int,
        category: StoryCategory,
        onSuccess: () -> Unit
    ) {
        if (title.trim().isEmpty()) {
            _messages.tryEmit("Give this milestone a short title.")
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addMilestone(title, note, year, month, category)
            _isSaving.value = false
            result.onSuccess {
                _messages.tryEmit("Milestone placed on your timeline.")
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Couldn't save milestone.")
            }
        }
    }

    fun deleteMilestone(milestoneId: String) {
        viewModelScope.launch {
            repository.deleteMilestone(milestoneId)
                .onSuccess { _messages.tryEmit("Milestone removed.") }
                .onFailure { _messages.tryEmit("Couldn't delete milestone.") }
        }
    }

    fun addComment(storyId: String, body: String, onSuccess: () -> Unit) {
        if (body.trim().isEmpty()) return
        val profile = (profileState.value as? UiState.Success)?.data
        val displayName = profile?.resolveDisplayName(fallbackDisplayName) ?: fallbackDisplayName
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addComment(storyId, displayName, body)
            _isSaving.value = false
            result.onSuccess {
                _messages.tryEmit("Note added.")
                onSuccess()
            }.onFailure {
                _messages.tryEmit("Comments may be closed on this story.")
            }
        }
    }

    fun deleteComment(storyId: String, commentId: String) {
        viewModelScope.launch {
            repository.deleteComment(storyId, commentId)
                .onSuccess { _messages.tryEmit("Note removed.") }
                .onFailure { _messages.tryEmit("Couldn't remove note.") }
        }
    }

    fun applyTheme(themeId: JournalThemeId) {
        onThemeApplied(themeId)
        viewModelScope.launch {
            preferencesStore.saveThemeId(themeId)
            val exists = (profileState.value as? UiState.Success)?.data != null
            repository.updateThemeOnly(themeId, exists)
        }
    }

    fun saveProfile(
        identityMode: IdentityMode,
        realName: String,
        penName: String,
        bio: String,
        themeId: JournalThemeId
    ) {
        onThemeApplied(themeId)
        viewModelScope.launch {
            _isSaving.value = true
            preferencesStore.saveThemeId(themeId)
            val exists = (profileState.value as? UiState.Success)?.data != null
            val result = repository.updateProfile(
                identityMode = identityMode,
                realName = realName,
                penName = penName,
                bio = bio,
                themeId = themeId,
                exists = exists
            )
            _isSaving.value = false
            result.onSuccess {
                _messages.tryEmit("Identity & preferences saved.")
            }.onFailure {
                _messages.tryEmit("Couldn't update profile right now.")
            }
        }
    }

    private suspend fun handleFlowError(
        error: Throwable,
        label: String,
        emitError: suspend (String) -> Unit
    ) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        val root = fsError ?: error
        Log.w(TAG, "Error observing $label", root)
        emitError(root.message ?: "Unable to load $label right now.")
    }

    private companion object {
        const val TAG = "MainViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
