package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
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

class PinspirationRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun <T> Flow<T>.logFirestoreErrors(op: OperationType, path: String, uid: String): Flow<T> =
        catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val ex = fsError ?: (error as? Exception)
            if (ex != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(ex, op, path)
            }
            throw error
        }

    // --- USER PROFILE & PRIVATE SETTINGS ---

    suspend fun ensureUserProfileInitialized(): Result<UserProfile> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = user.uid
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            val profile = if (snap.exists()) {
                snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(id = uid, userId = uid)
            } else {
                val rawName = user.displayName?.trim().orEmpty().ifBlank { "Pinspiration Creator" }.take(60)
                val baseHandle = (user.email?.substringBefore("@") ?: rawName)
                    .lowercase()
                    .replace(Regex("[^a-z0-9_]"), "")
                    .ifBlank { "creator_${uid.take(6)}" }
                    .take(36)
                val payload = mapOf(
                    "userId" to uid,
                    "username" to baseHandle,
                    "displayName" to rawName,
                    "bio" to "Collecting visual ideas & crafting mood boards on Pinspiration.",
                    "avatarRef" to (user.photoUrl?.toString()?.take(500) ?: "drawable:img_pin_fashion"),
                    "followersCount" to 0L,
                    "followingCount" to 0L,
                    "postsCount" to 0L,
                    "creatorTier" to "STANDARD",
                    "accountStatus" to "ACTIVE",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                UserProfile(
                    id = uid,
                    userId = uid,
                    username = baseHandle,
                    displayName = rawName,
                    bio = payload["bio"] as String,
                    avatarRef = payload["avatarRef"] as String
                )
            }

            // Ensure private settings doc exists (PII isolated)
            val privRef = docRef.collection("private").document("settings")
            if (!privRef.get().await().exists()) {
                privRef.set(
                    mapOf(
                        "userId" to uid,
                        "email" to (user.email.orEmpty().take(160)),
                        "blockedUserIds" to emptyList<String>(),
                        "premiumPlan" to "FREE",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.GET, path, uid)
        )
    }

    fun observePrivateSettings(userId: String): Flow<UserPrivateSettings> = flow {
        val uid = requireUserId()
        val path = "users/$userId/private/settings"
        emitAll(
            db.collection("users").document(userId).collection("private").document("settings")
                .snapshots()
                .map {
                    it.toObject(UserPrivateSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: UserPrivateSettings(id = "settings", userId = userId)
                }
                .logFirestoreErrors(OperationType.GET, path, uid)
        )
    }

    fun observeActiveCreators(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        val path = "users"
        emitAll(
            db.collection("users")
                .whereEqualTo("accountStatus", "ACTIVE")
                .snapshots()
                .map { snap -> snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun updateProfile(
        displayName: String,
        username: String,
        bio: String,
        avatarRef: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val cleanName = displayName.trim().take(60)
            val cleanUser = username.trim().replace(Regex("[^a-zA-Z0-9_.]"), "").take(40)
            require(cleanName.isNotEmpty()) { "Display name is required" }
            require(cleanUser.length >= 2) { "Username must be at least 2 characters" }
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to cleanName,
                    "username" to cleanUser,
                    "bio" to bio.trim().take(240),
                    "avatarRef" to avatarRef.take(120000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun blockUser(targetUserId: String, currentBlocked: List<String>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/private/settings"
        return try {
            if (targetUserId == uid) return Result.failure(IllegalArgumentException("Cannot block yourself"))
            val updated = (currentBlocked + targetUserId).distinct().take(100)
            db.collection("users").document(uid).collection("private").document("settings")
                .update(
                    mapOf(
                        "blockedUserIds" to updated,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSubscriptionPlan(plan: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/private/settings"
        return try {
            require(plan in listOf("FREE", "PRO_MONTHLY", "PRO_ANNUAL")) { "Invalid plan" }
            db.collection("users").document(uid).collection("private").document("settings")
                .update(
                    mapOf(
                        "premiumPlan" to plan,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            val tier = if (plan == "FREE") "STANDARD" else "PREMIUM"
            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "creatorTier" to tier,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- POSTS ---

    fun observePublicPosts(): Flow<List<PinPost>> = flow {
        val uid = requireUserId()
        val path = "posts"
        emitAll(
            db.collection("posts")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PinPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeUserPosts(userId: String): Flow<List<PinPost>> = flow {
        val uid = requireUserId()
        val path = "posts"
        emitAll(
            db.collection("posts")
                .whereEqualTo("authorId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PinPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun createPost(
        author: UserProfile,
        title: String,
        description: String,
        category: String,
        hashtags: List<String>,
        mediaType: String,
        mediaRef: String,
        videoUrl: String,
        aspectRatio: Double,
        sourceLink: String,
        visibility: String,
        downloadAllowed: Boolean
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("posts").document()
        return try {
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Title is required" }
            require(mediaRef.isNotBlank()) { "Please select an image or video" }
            val cleanTags = hashtags.map { it.trim().removePrefix("#").lowercase() }
                .filter { it.isNotBlank() }
                .distinct()
                .take(12)
            val payload = mapOf(
                "authorId" to uid,
                "authorName" to author.displayName.ifBlank { "Creator" }.take(60),
                "authorUsername" to author.username.ifBlank { "creator" }.take(40),
                "authorAvatarRef" to author.avatarRef.take(120000),
                "title" to cleanTitle,
                "description" to description.trim().take(800),
                "category" to category.ifBlank { "Art & Illustration" }.take(60),
                "hashtags" to cleanTags,
                "mediaType" to if (mediaType == "VIDEO") "VIDEO" else "IMAGE",
                "mediaRef" to mediaRef.take(300000),
                "videoUrl" to videoUrl.trim().take(500),
                "aspectRatio" to aspectRatio.coerceIn(0.45, 2.0),
                "sourceLink" to sourceLink.trim().take(400),
                "visibility" to if (visibility == "PRIVATE") "PRIVATE" else "PUBLIC",
                "downloadAllowed" to downloadAllowed,
                "featured" to false,
                "sponsored" to false,
                "likesCount" to 0L,
                "savesCount" to 0L,
                "commentsCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            db.collection("users").document(uid).update(
                mapOf(
                    "postsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deletePost(postId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "posts/$postId"
        return try {
            db.collection("posts").document(postId).delete().await()
            runCatching {
                db.collection("users").document(uid).update(
                    mapOf(
                        "postsCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- BOARDS & SAVED POSTS ---

    fun observeUserBoards(userId: String): Flow<List<Board>> = flow {
        val uid = requireUserId()
        val path = "boards"
        emitAll(
            db.collection("boards")
                .whereEqualTo("ownerId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Board::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun createBoard(
        title: String,
        description: String,
        coverRef: String,
        visibility: String
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("boards").document()
        return try {
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "Board title is required" }
            docRef.set(
                mapOf(
                    "ownerId" to uid,
                    "title" to cleanTitle,
                    "description" to description.trim().take(300),
                    "coverRef" to coverRef.take(250000),
                    "visibility" to if (visibility == "PRIVATE") "PRIVATE" else "PUBLIC",
                    "pinsCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateBoard(
        boardId: String,
        title: String,
        description: String,
        coverRef: String,
        visibility: String
    ): Result<Unit> {
        val path = "boards/$boardId"
        return try {
            requireUserId()
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "Board title is required" }
            db.collection("boards").document(boardId).update(
                mapOf(
                    "title" to cleanTitle,
                    "description" to description.trim().take(300),
                    "coverRef" to coverRef.take(250000),
                    "visibility" to if (visibility == "PRIVATE") "PRIVATE" else "PUBLIC",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBoard(boardId: String): Result<Unit> {
        val path = "boards/$boardId"
        return try {
            requireUserId()
            db.collection("boards").document(boardId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeSavedPosts(userId: String): Flow<List<SavedPost>> = flow {
        val uid = requireUserId()
        val path = "users/$userId/saved_posts"
        emitAll(
            db.collection("users").document(userId).collection("saved_posts")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SavedPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.savedAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun savePostToBoard(post: PinPost, boardId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val saveDocId = post.id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        val path = "users/$uid/saved_posts/$saveDocId"
        return try {
            val saveRef = db.collection("users").document(uid).collection("saved_posts").document(saveDocId)
            val existingSnap = saveRef.get().await()
            if (existingSnap.exists()) {
                val prevBoardId = existingSnap.getString("boardId").orEmpty()
                saveRef.update(mapOf("boardId" to boardId.take(128))).await()
                if (prevBoardId != boardId) {
                    if (prevBoardId.isNotBlank()) {
                        runCatching {
                            db.collection("boards").document(prevBoardId).update(
                                mapOf("pinsCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp())
                            ).await()
                        }
                    }
                    if (boardId.isNotBlank()) {
                        runCatching {
                            db.collection("boards").document(boardId).update(
                                mapOf("pinsCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
                            ).await()
                        }
                    }
                }
            } else {
                saveRef.set(
                    mapOf(
                        "userId" to uid,
                        "postId" to post.id,
                        "boardId" to boardId.take(128),
                        "postTitle" to post.title.take(120).ifBlank { "Saved Pin" },
                        "postMediaRef" to post.mediaRef.take(300000),
                        "postCategory" to post.category.take(60).ifBlank { "Art & Illustration" },
                        "postAspectRatio" to post.aspectRatio.coerceIn(0.45, 2.0),
                        "savedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                if (boardId.isNotBlank()) {
                    runCatching {
                        db.collection("boards").document(boardId).update(
                            mapOf("pinsCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
                        ).await()
                    }
                }
                if (!post.starterOnly) {
                    runCatching {
                        db.collection("posts").document(post.id).update(
                            mapOf("savesCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
                        ).await()
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun removeSavedPost(postId: String, boardId: String, isStarterOnly: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val saveDocId = postId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        val path = "users/$uid/saved_posts/$saveDocId"
        return try {
            db.collection("users").document(uid).collection("saved_posts").document(saveDocId).delete().await()
            if (boardId.isNotBlank()) {
                runCatching {
                    db.collection("boards").document(boardId).update(
                        mapOf("pinsCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp())
                    ).await()
                }
            }
            if (!isStarterOnly) {
                runCatching {
                    db.collection("posts").document(postId).update(
                        mapOf("savesCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp())
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- LIKES ---

    fun observeUserLikes(userId: String): Flow<Set<String>> = flow {
        val uid = requireUserId()
        val path = "likes"
        emitAll(
            db.collection("likes")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PostLike::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { it.postId }
                        .toSet()
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun toggleLike(post: PinPost, currentlyLiked: Boolean, actorName: String): Result<Boolean> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val likeId = "${uid}_${post.id}".replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        val path = "likes/$likeId"
        return try {
            val likeRef = db.collection("likes").document(likeId)
            if (currentlyLiked) {
                likeRef.delete().await()
                if (!post.starterOnly) {
                    runCatching {
                        db.collection("posts").document(post.id).update(
                            mapOf("likesCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp())
                        ).await()
                    }
                }
                Result.success(false)
            } else {
                likeRef.set(
                    mapOf(
                        "userId" to uid,
                        "postId" to post.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                if (!post.starterOnly) {
                    runCatching {
                        db.collection("posts").document(post.id).update(
                            mapOf("likesCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
                        ).await()
                    }
                    if (post.authorId != uid) {
                        sendNotification(
                            recipientId = post.authorId,
                            actorName = actorName,
                            type = "LIKE",
                            targetPostId = post.id,
                            message = "$actorName liked your pin \"${post.title.take(40)}\""
                        )
                    }
                }
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- COMMENTS & REPLIES ---

    fun observeCommentsForPost(postId: String): Flow<List<Comment>> = flow {
        val uid = requireUserId()
        val path = "comments"
        emitAll(
            db.collection("comments")
                .whereEqualTo("postId", postId)
                .whereEqualTo("status", "VISIBLE")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Comment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun addComment(
        post: PinPost,
        author: UserProfile,
        text: String,
        parentComment: Comment? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("comments").document()
        return try {
            val cleanText = text.trim().take(500)
            require(cleanText.isNotEmpty()) { "Comment cannot be empty" }
            docRef.set(
                mapOf(
                    "postId" to post.id,
                    "authorId" to uid,
                    "authorName" to author.displayName.ifBlank { "Creator" }.take(60),
                    "authorAvatarRef" to author.avatarRef.take(120000),
                    "parentCommentId" to (parentComment?.id.orEmpty().take(128)),
                    "text" to cleanText,
                    "status" to "VISIBLE",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (!post.starterOnly) {
                runCatching {
                    db.collection("posts").document(post.id).update(
                        mapOf("commentsCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
                    ).await()
                }
            }
            val actorName = author.displayName.ifBlank { "Someone" }
            if (parentComment != null && parentComment.authorId != uid) {
                sendNotification(
                    recipientId = parentComment.authorId,
                    actorName = actorName,
                    type = "REPLY",
                    targetPostId = post.id,
                    message = "$actorName replied: \"${cleanText.take(60)}\""
                )
            } else if (!post.starterOnly && post.authorId != uid) {
                sendNotification(
                    recipientId = post.authorId,
                    actorName = actorName,
                    type = "COMMENT",
                    targetPostId = post.id,
                    message = "$actorName commented on \"${post.title.take(36)}\""
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- FOLLOWERS ---

    fun observeFollowing(userId: String): Flow<List<FollowRelation>> = flow {
        val uid = requireUserId()
        val path = "followers"
        emitAll(
            db.collection("followers")
                .whereEqualTo("followerId", userId)
                .snapshots()
                .map { snap -> snap.toObjects(FollowRelation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeFollowers(userId: String): Flow<List<FollowRelation>> = flow {
        val uid = requireUserId()
        val path = "followers"
        emitAll(
            db.collection("followers")
                .whereEqualTo("followedId", userId)
                .snapshots()
                .map { snap -> snap.toObjects(FollowRelation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun toggleFollow(
        targetCreatorId: String,
        targetCreatorName: String,
        currentlyFollowing: Boolean,
        actorName: String,
        isLiveUserDoc: Boolean
    ): Result<Boolean> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (targetCreatorId == uid) return Result.failure(IllegalArgumentException("Cannot follow yourself"))
        val followId = "${uid}_${targetCreatorId}".replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        val path = "followers/$followId"
        return try {
            val followRef = db.collection("followers").document(followId)
            if (currentlyFollowing) {
                followRef.delete().await()
                runCatching {
                    db.collection("users").document(uid).update(
                        mapOf("followingCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp())
                    ).await()
                }
                if (isLiveUserDoc) {
                    runCatching {
                        db.collection("users").document(targetCreatorId).update(
                            mapOf("followersCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp())
                        ).await()
                    }
                }
                Result.success(false)
            } else {
                followRef.set(
                    mapOf(
                        "followerId" to uid,
                        "followedId" to targetCreatorId,
                        "followedName" to targetCreatorName.ifBlank { "Creator" }.take(60),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                runCatching {
                    db.collection("users").document(uid).update(
                        mapOf("followingCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
                    ).await()
                }
                if (isLiveUserDoc) {
                    runCatching {
                        db.collection("users").document(targetCreatorId).update(
                            mapOf("followersCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
                        ).await()
                    }
                    sendNotification(
                        recipientId = targetCreatorId,
                        actorName = actorName,
                        type = "FOLLOW",
                        targetPostId = "",
                        message = "$actorName started following you"
                    )
                }
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- NOTIFICATIONS ---

    fun observeNotifications(userId: String): Flow<List<AppNotification>> = flow {
        val uid = requireUserId()
        val path = "users/$userId/notifications"
        emitAll(
            db.collection("users").document(userId).collection("notifications")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun sendNotification(
        recipientId: String,
        actorName: String,
        type: String,
        targetPostId: String,
        message: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("users").document(recipientId).collection("notifications").document()
        return try {
            docRef.set(
                mapOf(
                    "recipientId" to recipientId,
                    "actorId" to uid,
                    "actorName" to actorName.ifBlank { "Creator" }.take(60),
                    "type" to type,
                    "targetPostId" to targetPostId.take(128),
                    "message" to message.take(240),
                    "readState" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/notifications/$notificationId"
        return try {
            db.collection("users").document(uid).collection("notifications").document(notificationId)
                .update(mapOf("readState" to true)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- MESSAGES ---

    fun observeMessages(userId: String): Flow<List<DirectMessage>> = flow {
        val uid = requireUserId()
        val path = "messages"
        emitAll(
            db.collection("messages")
                .whereArrayContains("participantIds", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(DirectMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun sendMessage(
        senderName: String,
        recipientId: String,
        recipientName: String,
        body: String,
        sharedPostId: String = ""
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("messages").document()
        return try {
            val cleanBody = body.trim().take(1000)
            require(cleanBody.isNotEmpty()) { "Message cannot be empty" }
            val participants = listOf(uid, recipientId).sorted()
            val threadId = participants.joinToString("_").replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
            docRef.set(
                mapOf(
                    "threadId" to threadId,
                    "senderId" to uid,
                    "senderName" to senderName.ifBlank { "Creator" }.take(60),
                    "recipientId" to recipientId,
                    "recipientName" to recipientName.ifBlank { "Creator" }.take(60),
                    "participantIds" to participants,
                    "body" to cleanBody,
                    "sharedPostId" to sharedPostId.take(128),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- CATEGORIES, REPORTS & PLATFORM CONFIG ---

    fun observeActiveCategories(): Flow<List<CategoryItem>> = flow {
        val uid = requireUserId()
        val path = "categories"
        emitAll(
            db.collection("categories")
                .whereEqualTo("active", true)
                .snapshots()
                .map { snap ->
                    val live = snap.toObjects(CategoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.sortOrder }
                    live.ifEmpty { StarterCatalog.defaultCategories }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observePlatformConfig(): Flow<PlatformConfig> = flow {
        val uid = requireUserId()
        val path = "platform_config/global"
        emitAll(
            db.collection("platform_config").document("global")
                .snapshots()
                .map { snap ->
                    snap.toObject(PlatformConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: PlatformConfig()
                }
                .logFirestoreErrors(OperationType.GET, path, uid)
        )
    }

    suspend fun submitReport(
        targetType: String,
        targetId: String,
        reason: String,
        details: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("reports").document()
        return try {
            require(targetType in listOf("POST", "COMMENT", "USER"))
            val safeTargetId = targetId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
            docRef.set(
                mapOf(
                    "reporterId" to uid,
                    "targetType" to targetType,
                    "targetId" to safeTargetId,
                    "reason" to reason.trim().take(120).ifBlank { "Inappropriate content" },
                    "details" to details.trim().take(500),
                    "status" to "OPEN",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }
}
