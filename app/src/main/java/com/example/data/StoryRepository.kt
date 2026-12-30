package com.example.data

import android.content.Context
import com.example.R
import com.example.data.model.CommentPolicy
import com.example.data.model.CustomQuestion
import com.example.data.model.IdentityMode
import com.example.data.model.JournalThemeId
import com.example.data.model.Milestone
import com.example.data.model.MutedAuthor
import com.example.data.model.PublicStory
import com.example.data.model.Question
import com.example.data.model.Reflection
import com.example.data.model.Story
import com.example.data.model.StoryCategory
import com.example.data.model.StoryComment
import com.example.data.model.StoryVisibility
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class StoryRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val mediaUploader: StoryMediaUploader? = null
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        mediaUploader = StoryMediaUploader(context.applicationContext)
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing My Story." }
        return uid
    }

    // --- Profile ---

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureProfile(
        userId: String,
        displayNameFallback: String,
        defaultTheme: JournalThemeId
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed." }
            val ref = db.collection("users").document(uid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val safeName = displayNameFallback.trim().take(60)
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("identityMode", IdentityMode.REAL_NAME.name)
                    if (safeName.isNotEmpty()) put("realName", safeName)
                    put("themeId", defaultTheme.name)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        identityMode: IdentityMode,
        realName: String,
        penName: String,
        bio: String,
        themeId: JournalThemeId,
        exists: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required."))
        val path = "users/$uid"
        return try {
            val cleanReal = realName.trim().take(60)
            val cleanPen = penName.trim().take(40)
            val cleanBio = bio.trim().take(240)
            val ref = db.collection("users").document(uid)
            if (!exists) {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("identityMode", identityMode.name)
                    put("realName", cleanReal)
                    put("penName", cleanPen)
                    put("bio", cleanBio)
                    put("themeId", themeId.name)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                ref.set(payload).await()
            } else {
                val updates = mapOf(
                    "identityMode" to identityMode.name,
                    "realName" to cleanReal,
                    "penName" to cleanPen,
                    "bio" to cleanBio,
                    "themeId" to themeId.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateThemeOnly(themeId: JournalThemeId, exists: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required."))
        val path = "users/$uid"
        return try {
            val ref = db.collection("users").document(uid)
            if (exists) {
                ref.update(
                    mapOf(
                        "themeId" to themeId.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "identityMode" to IdentityMode.REAL_NAME.name,
                        "themeId" to themeId.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Stories (Private by default) ---

    fun observeStories(userId: String): Flow<List<Story>> = flow {
        val path = "users/$userId/stories"
        emitAll(
            db.collection("users").document(userId).collection("stories")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Story::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createStory(
        question: Question,
        title: String,
        body: String,
        mood: String,
        lifeStage: String,
        visibility: StoryVisibility,
        commentPolicy: CommentPolicy,
        authorDisplayName: String,
        identityMode: IdentityMode,
        mediaUris: List<String>,
        mediaTypes: List<String>,
        shareMedia: Boolean = false,
        onUploadProgress: ((current: Int, total: Int, fraction: Float) -> Unit)? = null
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required."))
        var path = "users/$uid/stories"
        return try {
            val cleanBody = body.trim()
            require(cleanBody.isNotEmpty() && cleanBody.length <= 20000) {
                "Please write your story before saving."
            }
            val cleanTitle = title.trim().take(120)
            val cleanMood = mood.trim().take(40)
            val cleanStage = lifeStage.trim().take(60)
            val cleanAuthor = authorDisplayName.trim().ifEmpty { "Storyteller" }.take(60)
            val safeUris = mediaUris.take(10).map { it.take(500) }
            val safeTypes = mediaTypes.take(10).map { it.take(20) }
            val shouldShareMedia = visibility == StoryVisibility.PUBLIC && shareMedia && safeUris.isNotEmpty()

            val storyRef = db.collection("users").document(uid).collection("stories").document()
            path = storyRef.path

            val publicMedia = if (shouldShareMedia) {
                val uploader = mediaUploader
                    ?: return Result.failure(IllegalStateException("Media uploader unavailable."))
                val uploadRes = uploader.uploadOptInMedia(
                    userId = uid,
                    storyId = storyRef.id,
                    mediaUris = safeUris,
                    mediaTypes = safeTypes,
                    onProgress = onUploadProgress
                )
                uploadRes.getOrElse { return Result.failure(it) }
            } else {
                UploadedMediaResult(emptyList(), emptyList())
            }

            if (visibility == StoryVisibility.PUBLIC) {
                publishMirror(
                    storyId = storyRef.id,
                    uid = uid,
                    question = question,
                    title = cleanTitle,
                    body = cleanBody,
                    mood = cleanMood,
                    commentPolicy = commentPolicy,
                    authorDisplayName = cleanAuthor,
                    identityMode = identityMode,
                    mediaUrls = publicMedia.urls,
                    mediaTypes = publicMedia.types,
                    isNew = true
                )
            }

            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("questionId", question.id.take(64))
                put("questionText", question.text.take(350))
                put("category", question.category.name)
                if (cleanTitle.isNotEmpty()) put("title", cleanTitle)
                put("body", cleanBody)
                if (cleanMood.isNotEmpty()) put("mood", cleanMood)
                if (cleanStage.isNotEmpty()) put("lifeStage", cleanStage)
                put("visibility", visibility.name)
                put("commentPolicy", commentPolicy.name)
                put("authorDisplayName", cleanAuthor)
                put("mediaUris", safeUris)
                put("mediaTypes", safeTypes)
                put("shareMedia", shouldShareMedia)
                put("reflectionCount", 0L)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            storyRef.set(payload).await()
            Result.success(storyRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStory(
        existing: Story,
        title: String,
        body: String,
        mood: String,
        lifeStage: String,
        visibility: StoryVisibility,
        commentPolicy: CommentPolicy,
        authorDisplayName: String,
        identityMode: IdentityMode,
        mediaUris: List<String>,
        mediaTypes: List<String>,
        shareMedia: Boolean = false,
        onUploadProgress: ((current: Int, total: Int, fraction: Float) -> Unit)? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required."))
        val storyId = existing.id
        val path = "users/$uid/stories/$storyId"
        return try {
            require(storyId.isNotBlank()) { "Story ID missing." }
            val cleanBody = body.trim()
            require(cleanBody.isNotEmpty() && cleanBody.length <= 20000) {
                "Story cannot be empty."
            }
            val cleanTitle = title.trim().take(120)
            val cleanMood = mood.trim().take(40)
            val cleanStage = lifeStage.trim().take(60)
            val cleanAuthor = authorDisplayName.trim().ifEmpty { "Storyteller" }.take(60)
            val safeUris = mediaUris.take(10).map { it.take(500) }
            val safeTypes = mediaTypes.take(10).map { it.take(20) }
            val shouldShareMedia = visibility == StoryVisibility.PUBLIC && shareMedia && safeUris.isNotEmpty()

            val question = Question(
                id = existing.questionId,
                category = StoryCategory.fromRaw(existing.category),
                text = existing.questionText
            )
            if (visibility == StoryVisibility.PUBLIC) {
                val pubRef = db.collection("public_stories").document(storyId)
                val pubSnap = pubRef.get().await()
                val existingPublicUrls = (pubSnap.get("mediaUrls") as? List<*>)
                    ?.filterIsInstance<String>()
                    .orEmpty()

                val publicMedia = if (shouldShareMedia) {
                    val uploader = mediaUploader
                        ?: return Result.failure(IllegalStateException("Media uploader unavailable."))
                    val uploadRes = uploader.uploadOptInMedia(
                        userId = uid,
                        storyId = storyId,
                        mediaUris = safeUris,
                        mediaTypes = safeTypes,
                        existingUrls = existingPublicUrls,
                        onProgress = onUploadProgress
                    )
                    uploadRes.getOrElse { return Result.failure(it) }
                } else {
                    if (existingPublicUrls.isNotEmpty()) {
                        mediaUploader?.deleteStoryMedia(uid, storyId)
                    }
                    UploadedMediaResult(emptyList(), emptyList())
                }

                publishMirror(
                    storyId = storyId,
                    uid = uid,
                    question = question,
                    title = cleanTitle,
                    body = cleanBody,
                    mood = cleanMood,
                    commentPolicy = commentPolicy,
                    authorDisplayName = cleanAuthor,
                    identityMode = identityMode,
                    mediaUrls = publicMedia.urls,
                    mediaTypes = publicMedia.types,
                    isNew = !pubSnap.exists()
                )
            } else {
                removePublicMirror(storyId)
                mediaUploader?.deleteStoryMedia(uid, storyId)
            }

            val updates = mapOf(
                "title" to cleanTitle,
                "body" to cleanBody,
                "mood" to cleanMood,
                "lifeStage" to cleanStage,
                "visibility" to visibility.name,
                "commentPolicy" to commentPolicy.name,
                "authorDisplayName" to cleanAuthor,
                "mediaUris" to safeUris,
                "mediaTypes" to safeTypes,
                "shareMedia" to shouldShareMedia,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).collection("stories").document(storyId)
                .update(updates)
                .await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStory(storyId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required."))
        val path = "users/$uid/stories/$storyId"
        return try {
            require(storyId.isNotBlank()) { "Story ID missing." }
            removePublicMirror(storyId)
            mediaUploader?.deleteStoryMedia(uid, storyId)
            db.collection("users").document(uid).collection("stories").document(storyId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun publishMirror(
        storyId: String,
        uid: String,
        question: Question,
        title: String,
        body: String,
        mood: String,
        commentPolicy: CommentPolicy,
        authorDisplayName: String,
        identityMode: IdentityMode,
        mediaUrls: List<String>,
        mediaTypes: List<String>,
        isNew: Boolean
    ) {
        val pubRef = db.collection("public_stories").document(storyId)
        if (isNew) {
            val payload = buildMap<String, Any> {
                put("authorId", uid)
                put("authorDisplayName", authorDisplayName)
                put("identityMode", identityMode.name)
                put("questionId", question.id.take(64))
                put("questionText", question.text.take(350))
                put("category", question.category.name)
                if (title.isNotEmpty()) put("title", title)
                put("body", body)
                if (mood.isNotEmpty()) put("mood", mood)
                put("visibility", StoryVisibility.PUBLIC.name)
                put("commentPolicy", commentPolicy.name)
                put("mediaUrls", mediaUrls)
                put("mediaTypes", mediaTypes)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            pubRef.set(payload).await()
        } else {
            val updates = mapOf(
                "authorDisplayName" to authorDisplayName,
                "identityMode" to identityMode.name,
                "title" to title,
                "body" to body,
                "mood" to mood,
                "commentPolicy" to commentPolicy.name,
                "mediaUrls" to mediaUrls,
                "mediaTypes" to mediaTypes,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            pubRef.update(updates).await()
        }
    }

    private suspend fun removePublicMirror(storyId: String) {
        try {
            val pubRef = db.collection("public_stories").document(storyId)
            val snap = pubRef.get().await()
            if (snap.exists() && snap.getString("authorId") == auth.currentUser?.uid) {
                pubRef.delete().await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "public_stories/$storyId")
        }
    }

    // --- Reflection Room ---

    fun observeReflections(userId: String, storyId: String): Flow<List<Reflection>> = flow {
        val path = "users/$userId/stories/$storyId/reflections"
        emitAll(
            db.collection("users").document(userId)
                .collection("stories").document(storyId)
                .collection("reflections")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Reflection::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addReflection(
        storyId: String,
        body: String,
        perspectiveTag: String,
        mood: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required."))
        var path = "users/$uid/stories/$storyId/reflections"
        return try {
            val cleanBody = body.trim()
            require(storyId.isNotBlank() && cleanBody.isNotEmpty() && cleanBody.length <= 10000) {
                "Please write a reflection first."
            }
            val cleanTag = perspectiveTag.trim().take(60)
            val cleanMood = mood.trim().take(40)

            val storyRef = db.collection("users").document(uid).collection("stories").document(storyId)
            val refRef = storyRef.collection("reflections").document()
            path = refRef.path

            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("storyId", storyId)
                put("body", cleanBody)
                if (cleanTag.isNotEmpty()) put("perspectiveTag", cleanTag)
                if (cleanMood.isNotEmpty()) put("mood", cleanMood)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            val batch = db.batch()
            batch.set(refRef, payload)
            batch.update(
                storyRef,
                mapOf(
                    "reflectionCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Milestones / Life Timeline ---

    fun observeMilestones(userId: String): Flow<List<Milestone>> = flow {
        val path = "users/$userId/milestones"
        emitAll(
            db.collection("users").document(userId).collection("milestones")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Milestone::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareByDescending<Milestone> { it.year }.thenByDescending { it.month })
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addMilestone(
        title: String,
        note: String,
        year: Int,
        month: Int,
        category: StoryCategory
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required."))
        var path = "users/$uid/milestones"
        return try {
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Milestone title is required." }
            require(year in 1900..2100) { "Year must be between 1900 and 2100." }
            val safeMonth = month.coerceIn(1, 12)
            val cleanNote = note.trim().take(1000)

            val docRef = db.collection("users").document(uid).collection("milestones").document()
            path = docRef.path
            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("title", cleanTitle)
                if (cleanNote.isNotEmpty()) put("note", cleanNote)
                put("year", year.toLong())
                put("month", safeMonth.toLong())
                put("category", category.name)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMilestone(milestoneId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required."))
        val path = "users/$uid/milestones/$milestoneId"
        return try {
            require(milestoneId.isNotBlank())
            db.collection("users").document(uid).collection("milestones").document(milestoneId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Optional Community Stories & Comments ---

    fun observePublicStories(): Flow<List<PublicStory>> = flow {
        val path = "public_stories"
        emitAll(
            db.collection("public_stories")
                .whereEqualTo("visibility", StoryVisibility.PUBLIC.name)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PublicStory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser != null) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeComments(storyId: String): Flow<List<StoryComment>> = flow {
        val path = "public_stories/$storyId/comments"
        emitAll(
            db.collection("public_stories").document(storyId).collection("comments")
                .whereEqualTo("visibility", StoryVisibility.PUBLIC.name)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(StoryComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser != null) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addComment(
        storyId: String,
        authorDisplayName: String,
        body: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required."))
        var path = "public_stories/$storyId/comments"
        return try {
            val cleanBody = body.trim()
            require(storyId.isNotBlank() && cleanBody.isNotEmpty() && cleanBody.length <= 1500) {
                "Please enter a thoughtful note."
            }
            val cleanAuthor = authorDisplayName.trim().ifEmpty { "Reader" }.take(60)
            val commentRef = db.collection("public_stories").document(storyId)
                .collection("comments").document()
            path = commentRef.path
            val payload = mapOf(
                "storyId" to storyId,
                "authorId" to uid,
                "authorDisplayName" to cleanAuthor,
                "body" to cleanBody,
                "visibility" to StoryVisibility.PUBLIC.name,
                "createdAt" to FieldValue.serverTimestamp()
            )
            commentRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteComment(storyId: String, commentId: String): Result<Unit> {
        val path = "public_stories/$storyId/comments/$commentId"
        return try {
            requireUserId()
            db.collection("public_stories").document(storyId)
                .collection("comments").document(commentId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun reportPublicStory(storyId: String, reason: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required."))
        var path = "story_reports"
        return try {
            val cleanReason = reason.trim().take(200)
            require(storyId.isNotBlank() && cleanReason.isNotEmpty()) {
                "Please choose a reason for your report."
            }
            val reportRef = db.collection("story_reports").document()
            path = reportRef.path
            val payload = mapOf(
                "storyId" to storyId,
                "reporterId" to uid,
                "reason" to cleanReason,
                "createdAt" to FieldValue.serverTimestamp()
            )
            reportRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Quick Sharing Wall Author Controls ---

    suspend fun quickUnpublishStory(storyId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required."))
        val path = "users/$uid/stories/$storyId"
        return try {
            removePublicMirror(storyId)
            mediaUploader?.deleteStoryMedia(uid, storyId)
            db.collection("users").document(uid).collection("stories").document(storyId)
                .update(
                    mapOf(
                        "visibility" to StoryVisibility.PRIVATE.name,
                        "commentPolicy" to CommentPolicy.NOBODY.name,
                        "shareMedia" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun quickToggleComments(storyId: String, allowComments: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required."))
        val policy = if (allowComments) CommentPolicy.ANYONE.name else CommentPolicy.NOBODY.name
        val path = "public_stories/$storyId"
        return try {
            db.collection("public_stories").document(storyId)
                .update(
                    mapOf(
                        "commentPolicy" to policy,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            runCatching {
                db.collection("users").document(uid).collection("stories").document(storyId)
                    .update(
                        mapOf(
                            "commentPolicy" to policy,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    .await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Custom Prompts ---

    fun observeCustomQuestions(userId: String): Flow<List<CustomQuestion>> = flow {
        val path = "users/$userId/custom_questions"
        emitAll(
            db.collection("users").document(userId).collection("custom_questions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CustomQuestion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addCustomQuestion(category: StoryCategory, text: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required."))
        var path = "users/$uid/custom_questions"
        return try {
            val clean = text.trim().take(300)
            require(clean.length >= 3) { "Write a prompt of at least 3 characters." }
            val ref = db.collection("users").document(uid).collection("custom_questions").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "category" to category.name,
                "text" to clean,
                "createdAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomQuestion(questionId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required."))
        val docId = questionId.removePrefix("custom_")
        val path = "users/$uid/custom_questions/$docId"
        return try {
            db.collection("users").document(uid).collection("custom_questions").document(docId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Muted Authors (personal Sharing Wall filter) ---

    fun observeMutedAuthors(userId: String): Flow<List<MutedAuthor>> = flow {
        val path = "users/$userId/muted_authors"
        emitAll(
            db.collection("users").document(userId).collection("muted_authors")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(MutedAuthor::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun muteAuthor(authorId: String, displayName: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required."))
        if (authorId.isBlank() || authorId == uid) {
            return Result.failure(IllegalArgumentException("Cannot mute this author."))
        }
        val path = "users/$uid/muted_authors/$authorId"
        return try {
            val cleanName = displayName.trim().ifEmpty { "Storyteller" }.take(60)
            db.collection("users").document(uid).collection("muted_authors").document(authorId)
                .set(
                    mapOf(
                        "userId" to uid,
                        "mutedAuthorId" to authorId,
                        "mutedDisplayName" to cleanName,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun unmuteAuthor(authorId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required."))
        val path = "users/$uid/muted_authors/$authorId"
        return try {
            db.collection("users").document(uid).collection("muted_authors").document(authorId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Export & Account Deletion ---

    suspend fun buildExportPayload(
        userId: String,
        profile: UserProfile?,
        stories: List<Story>,
        milestones: List<Milestone>,
        customQuestions: List<CustomQuestion>
    ): Result<JournalExportPayload> {
        return try {
            requireUserId()
            val reflectionsByStory = mutableMapOf<String, List<Reflection>>()
            stories.forEach { story ->
                val refsSnap = db.collection("users").document(userId)
                    .collection("stories").document(story.id)
                    .collection("reflections")
                    .get()
                    .await()
                reflectionsByStory[story.id] = refsSnap
                    .toObjects(Reflection::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
            }
            Result.success(
                JournalExportPayload(
                    profile = profile,
                    stories = stories,
                    reflectionsByStory = reflectionsByStory,
                    milestones = milestones,
                    customQuestions = customQuestions
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserDataAndAccount(): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Sign in required."))
        val uid = user.uid
        return try {
            val storiesSnap = db.collection("users").document(uid).collection("stories").get().await()
            for (storyDoc in storiesSnap.documents) {
                val sid = storyDoc.id
                // Delete reflections inside story
                val refsSnap = storyDoc.reference.collection("reflections").get().await()
                refsSnap.documents.forEach { runCatching { it.reference.delete().await() } }

                // Clean up public mirror, comments on it, and shared Storage media
                val pubRef = db.collection("public_stories").document(sid)
                val pubSnap = runCatching { pubRef.get().await() }.getOrNull()
                if (pubSnap != null && pubSnap.exists() && pubSnap.getString("authorId") == uid) {
                    val commentsSnap = runCatching { pubRef.collection("comments").get().await() }.getOrNull()
                    commentsSnap?.documents?.forEach { runCatching { it.reference.delete().await() } }
                    runCatching { pubRef.delete().await() }
                }
                mediaUploader?.deleteStoryMedia(uid, sid)
                storyDoc.reference.delete().await()
            }

            // Delete milestones, custom prompts, and muted authors
            val milestonesSnap = db.collection("users").document(uid).collection("milestones").get().await()
            milestonesSnap.documents.forEach { runCatching { it.reference.delete().await() } }

            val customSnap = db.collection("users").document(uid).collection("custom_questions").get().await()
            customSnap.documents.forEach { runCatching { it.reference.delete().await() } }

            val mutedSnap = db.collection("users").document(uid).collection("muted_authors").get().await()
            mutedSnap.documents.forEach { runCatching { it.reference.delete().await() } }

            // Delete user profile
            runCatching { db.collection("users").document(uid).delete().await() }

            // Finally delete Firebase Auth account
            user.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthRecentLoginRequiredException) {
            Result.failure(
                IllegalStateException(
                    "For security, please sign out, sign back in with Google, and tap Delete Account again."
                )
            )
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.localizedMessage ?: "Couldn't delete account right now.", e))
        }
    }
}
