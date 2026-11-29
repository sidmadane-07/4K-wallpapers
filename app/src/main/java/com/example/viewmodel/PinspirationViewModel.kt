package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdminRepository
import com.example.data.AppNotification
import com.example.data.Board
import com.example.data.CategoryItem
import com.example.data.Comment
import com.example.data.ContentReport
import com.example.data.DirectMessage
import com.example.data.FollowRelation
import com.example.data.PinPost
import com.example.data.PinspirationRepository
import com.example.data.PlatformConfig
import com.example.data.PreferencesStore
import com.example.data.SavedPost
import com.example.data.StarterCatalog
import com.example.data.ThemeMode
import com.example.data.UiState
import com.example.data.UserPrivateSettings
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class PinspirationViewModel(
    private val repository: PinspirationRepository,
    private val adminRepository: AdminRepository,
    private val prefs: PreferencesStore,
    val currentUserId: String
) : ViewModel() {

    private companion object {
        const val TAG = "PinspirationVM"
        const val STOP_TIMEOUT_MS = 5000L
    }

    val isAdminUser: Boolean = adminRepository.isCurrentUserBootstrappedAdmin()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private val _selectedPostIdForComments = MutableStateFlow<String?>(null)
    private val _feedPageSize = MutableStateFlow(16)
    val feedPageSize: StateFlow<Int> = _feedPageSize.asStateFlow()

    val themeMode: StateFlow<ThemeMode> = prefs.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ThemeMode.SYSTEM)

    val recentSearches: StateFlow<List<String>> = prefs.recentSearches
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private fun <T> Flow<T>.toSafeUiState(initial: UiState<T> = UiState.Loading, label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $label"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), initial)

    private fun <T> Flow<T>.toSafeListState(default: T, label: String): StateFlow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Stream warning ($label)", firestoreError ?: error)
            emit(default)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), default)

    val currentUserProfile: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .toSafeListState(null, "currentUserProfile")

    val privateSettings: StateFlow<UserPrivateSettings> = repository.observePrivateSettings(currentUserId)
        .toSafeListState(UserPrivateSettings(userId = currentUserId), "privateSettings")

    val livePublicPostsState: StateFlow<UiState<List<PinPost>>> = repository.observePublicPosts()
        .toSafeUiState(label = "posts")

    val allDiscoveryPosts: StateFlow<List<PinPost>> = combine(
        livePublicPostsState,
        privateSettings
    ) { state, settings ->
        val live = (state as? UiState.Success)?.data.orEmpty()
        val blocked = settings.blockedUserIds.toSet()
        (live + StarterCatalog.starterPins).filter { it.authorId !in blocked }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), StarterCatalog.starterPins)

    val myCreatedPosts: StateFlow<List<PinPost>> = repository.observeUserPosts(currentUserId)
        .toSafeListState(emptyList(), "myCreatedPosts")

    val activeCreators: StateFlow<List<UserProfile>> = repository.observeActiveCreators()
        .map { live ->
            val liveIds = live.map { it.userId }.toSet()
            live + StarterCatalog.featuredCreators.filter { it.userId !in liveIds }
        }
        .toSafeListState(StarterCatalog.featuredCreators, "creators")

    val liveCreatorIds: StateFlow<Set<String>> = repository.observeActiveCreators()
        .map { list -> list.map { it.userId }.toSet() }
        .toSafeListState(emptySet(), "liveCreatorIds")

    val myBoards: StateFlow<List<Board>> = repository.observeUserBoards(currentUserId)
        .toSafeListState(emptyList(), "boards")

    val savedPosts: StateFlow<List<SavedPost>> = repository.observeSavedPosts(currentUserId)
        .toSafeListState(emptyList(), "savedPosts")

    val likedPostIds: StateFlow<Set<String>> = repository.observeUserLikes(currentUserId)
        .toSafeListState(emptySet(), "likes")

    val followingList: StateFlow<List<FollowRelation>> = repository.observeFollowing(currentUserId)
        .toSafeListState(emptyList(), "following")

    val followersList: StateFlow<List<FollowRelation>> = repository.observeFollowers(currentUserId)
        .toSafeListState(emptyList(), "followers")

    val notifications: StateFlow<List<AppNotification>> = repository.observeNotifications(currentUserId)
        .toSafeListState(emptyList(), "notifications")

    val messages: StateFlow<List<DirectMessage>> = repository.observeMessages(currentUserId)
        .toSafeListState(emptyList(), "messages")

    val activeCategories: StateFlow<List<CategoryItem>> = repository.observeActiveCategories()
        .toSafeListState(StarterCatalog.defaultCategories, "categories")

    val platformConfig: StateFlow<PlatformConfig> = repository.observePlatformConfig()
        .toSafeListState(PlatformConfig(), "platformConfig")

    val activePostComments: StateFlow<List<Comment>> = _selectedPostIdForComments
        .flatMapLatest { postId ->
            if (postId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeCommentsForPost(postId)
        }
        .toSafeListState(emptyList(), "comments")

    // Admin-only streams (never attached for non-admin accounts)
    val adminUsers: StateFlow<List<UserProfile>> =
        if (isAdminUser) adminRepository.observeAllUsers().toSafeListState(emptyList(), "adminUsers")
        else MutableStateFlow(emptyList())

    val adminPosts: StateFlow<List<PinPost>> =
        if (isAdminUser) adminRepository.observeAllPosts().toSafeListState(emptyList(), "adminPosts")
        else MutableStateFlow(emptyList())

    val adminReports: StateFlow<List<ContentReport>> =
        if (isAdminUser) adminRepository.observeAllReports().toSafeListState(emptyList(), "adminReports")
        else MutableStateFlow(emptyList())

    val adminComments: StateFlow<List<Comment>> =
        if (isAdminUser) adminRepository.observeAllComments().toSafeListState(emptyList(), "adminComments")
        else MutableStateFlow(emptyList())

    val adminCategories: StateFlow<List<CategoryItem>> =
        if (isAdminUser) adminRepository.observeAllCategories().toSafeListState(emptyList(), "adminCategories")
        else MutableStateFlow(emptyList())

    init {
        viewModelScope.launch {
            repository.ensureUserProfileInitialized()
        }
    }

    fun emitMessage(msg: String) {
        _snackbarEvents.tryEmit(msg)
    }

    fun loadMoreFeedItems() {
        _feedPageSize.value = (_feedPageSize.value + 12).coerceAtMost(200)
    }

    fun observeCommentsFor(postId: String?) {
        _selectedPostIdForComments.value = postId
    }

    fun findPostById(postId: String): PinPost? {
        return allDiscoveryPosts.value.firstOrNull { it.id == postId }
            ?: myCreatedPosts.value.firstOrNull { it.id == postId }
            ?: StarterCatalog.starterPins.firstOrNull { it.id == postId }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun recordSearch(query: String) {
        viewModelScope.launch { prefs.addRecentSearch(query) }
    }

    fun clearRecentSearches() {
        viewModelScope.launch { prefs.clearRecentSearches() }
    }

    // --- USER ACTIONS ---

    fun publishPin(
        title: String,
        description: String,
        category: String,
        hashtagsRaw: String,
        mediaType: String,
        mediaRef: String,
        videoUrl: String,
        aspectRatio: Double,
        sourceLink: String,
        visibility: String,
        downloadAllowed: Boolean,
        onPublished: (String) -> Unit
    ) {
        viewModelScope.launch {
            val author = currentUserProfile.value ?: UserProfile(
                id = currentUserId,
                userId = currentUserId,
                displayName = "Pinspiration Creator",
                username = "creator"
            )
            val tags = hashtagsRaw.split(",", " ", "#")
                .map { it.trim() }
                .filter { it.isNotBlank() }
            val result = repository.createPost(
                author = author,
                title = title,
                description = description,
                category = category,
                hashtags = tags,
                mediaType = mediaType,
                mediaRef = mediaRef,
                videoUrl = videoUrl,
                aspectRatio = aspectRatio,
                sourceLink = sourceLink,
                visibility = visibility,
                downloadAllowed = downloadAllowed
            )
            result.onSuccess { newId ->
                emitMessage("Pin published to Pinspiration!")
                onPublished(newId)
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Failed to publish pin")
            }
        }
    }

    fun deleteMyPost(postId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deletePost(postId)
                .onSuccess {
                    emitMessage("Pin deleted")
                    onDeleted()
                }
                .onFailure { emitMessage(it.localizedMessage ?: "Could not delete pin") }
        }
    }

    fun toggleLike(post: PinPost) {
        viewModelScope.launch {
            val liked = post.id in likedPostIds.value
            val actorName = currentUserProfile.value?.displayName ?: "A creator"
            repository.toggleLike(post, liked, actorName)
                .onFailure { emitMessage(it.localizedMessage ?: "Could not update like") }
        }
    }

    fun savePinToBoard(post: PinPost, boardId: String) {
        viewModelScope.launch {
            repository.savePostToBoard(post, boardId)
                .onSuccess {
                    val boardName = myBoards.value.firstOrNull { it.id == boardId }?.title
                    emitMessage(if (boardName != null) "Saved to \"$boardName\"" else "Saved to your profile")
                }
                .onFailure { emitMessage(it.localizedMessage ?: "Could not save pin") }
        }
    }

    fun unsavePin(saved: SavedPost) {
        viewModelScope.launch {
            val isStarter = StarterCatalog.starterPins.any { it.id == saved.postId }
            repository.removeSavedPost(saved.postId, saved.boardId, isStarter)
                .onSuccess { emitMessage("Removed from saved pins") }
                .onFailure { emitMessage(it.localizedMessage ?: "Could not remove saved pin") }
        }
    }

    fun createBoard(title: String, description: String, coverRef: String, visibility: String, onCreated: (String) -> Unit = {}) {
        viewModelScope.launch {
            repository.createBoard(title, description, coverRef, visibility)
                .onSuccess { id ->
                    emitMessage("Board \"$title\" created")
                    onCreated(id)
                }
                .onFailure { emitMessage(it.localizedMessage ?: "Could not create board") }
        }
    }

    fun updateBoard(boardId: String, title: String, description: String, coverRef: String, visibility: String) {
        viewModelScope.launch {
            repository.updateBoard(boardId, title, description, coverRef, visibility)
                .onSuccess { emitMessage("Board updated") }
                .onFailure { emitMessage(it.localizedMessage ?: "Could not update board") }
        }
    }

    fun deleteBoard(boardId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteBoard(boardId)
                .onSuccess {
                    emitMessage("Board deleted")
                    onDeleted()
                }
                .onFailure { emitMessage(it.localizedMessage ?: "Could not delete board") }
        }
    }

    fun postComment(post: PinPost, text: String, replyTo: Comment? = null) {
        viewModelScope.launch {
            val author = currentUserProfile.value ?: UserProfile(
                id = currentUserId,
                userId = currentUserId,
                displayName = "Creator",
                username = "creator"
            )
            repository.addComment(post, author, text, replyTo)
                .onSuccess { emitMessage(if (replyTo != null) "Reply posted" else "Comment posted") }
                .onFailure { emitMessage(it.localizedMessage ?: "Could not post comment") }
        }
    }

    fun toggleFollowCreator(creatorId: String, creatorName: String) {
        viewModelScope.launch {
            val currentlyFollowing = followingList.value.any { it.followedId == creatorId }
            val actorName = currentUserProfile.value?.displayName ?: "A creator"
            val isLive = creatorId in liveCreatorIds.value
            repository.toggleFollow(creatorId, creatorName, currentlyFollowing, actorName, isLive)
                .onSuccess { nowFollowing ->
                    emitMessage(if (nowFollowing) "Following $creatorName" else "Unfollowed $creatorName")
                }
                .onFailure { emitMessage(it.localizedMessage ?: "Could not update follow") }
        }
    }

    fun updateMyProfile(displayName: String, username: String, bio: String, avatarRef: String) {
        viewModelScope.launch {
            repository.updateProfile(displayName, username, bio, avatarRef)
                .onSuccess { emitMessage("Profile updated") }
                .onFailure { emitMessage(it.localizedMessage ?: "Could not update profile") }
        }
    }

    fun blockCreator(creatorId: String, creatorName: String) {
        viewModelScope.launch {
            repository.blockUser(creatorId, privateSettings.value.blockedUserIds)
                .onSuccess { emitMessage("Blocked $creatorName. Their pins are now hidden.") }
                .onFailure { emitMessage(it.localizedMessage ?: "Could not block creator") }
        }
    }

    fun updateSubscriptionPlan(plan: String) {
        viewModelScope.launch {
            repository.updateSubscriptionPlan(plan)
                .onSuccess {
                    val label = when (plan) {
                        "PRO_ANNUAL" -> "Pinspiration Pro Annual active!"
                        "PRO_MONTHLY" -> "Pinspiration Pro Monthly active!"
                        else -> "Switched to Standard Free plan"
                    }
                    emitMessage(label)
                }
                .onFailure { emitMessage(it.localizedMessage ?: "Could not update plan") }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch { repository.markNotificationRead(notificationId) }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch {
            notifications.value.filter { !it.readState }.forEach {
                repository.markNotificationRead(it.id)
            }
            emitMessage("All notifications marked as read")
        }
    }

    fun sendDirectMessage(recipientId: String, recipientName: String, body: String, sharedPostId: String = "") {
        viewModelScope.launch {
            val senderName = currentUserProfile.value?.displayName ?: "Creator"
            repository.sendMessage(senderName, recipientId, recipientName, body, sharedPostId)
                .onFailure { emitMessage(it.localizedMessage ?: "Could not send message") }
        }
    }

    fun submitReport(targetType: String, targetId: String, reason: String, details: String) {
        viewModelScope.launch {
            repository.submitReport(targetType, targetId, reason, details)
                .onSuccess { emitMessage("Report submitted to moderation team") }
                .onFailure { emitMessage(it.localizedMessage ?: "Could not submit report") }
        }
    }

    // --- ADMIN ACTIONS ---

    fun adminTogglePostCuration(post: PinPost, featured: Boolean, sponsored: Boolean) {
        if (!isAdminUser) return
        viewModelScope.launch {
            adminRepository.updatePostCuration(post.id, featured, sponsored)
                .onSuccess { emitMessage("Updated post curation") }
                .onFailure { emitMessage(it.localizedMessage ?: "Failed to update post") }
        }
    }

    fun adminDeletePost(postId: String) {
        if (!isAdminUser) return
        viewModelScope.launch {
            adminRepository.deletePostAsAdmin(postId)
                .onSuccess { emitMessage("Post removed by moderator") }
                .onFailure { emitMessage(it.localizedMessage ?: "Failed to remove post") }
        }
    }

    fun adminResolveReport(reportId: String, status: String) {
        if (!isAdminUser) return
        viewModelScope.launch {
            adminRepository.updateReportStatus(reportId, status)
                .onSuccess { emitMessage("Report marked $status") }
                .onFailure { emitMessage(it.localizedMessage ?: "Failed to update report") }
        }
    }

    fun adminModerateComment(commentId: String, status: String) {
        if (!isAdminUser) return
        viewModelScope.launch {
            adminRepository.updateCommentStatus(commentId, status)
                .onSuccess { emitMessage("Comment marked $status") }
                .onFailure { emitMessage(it.localizedMessage ?: "Failed to update comment") }
        }
    }

    fun adminDeleteComment(commentId: String) {
        if (!isAdminUser) return
        viewModelScope.launch {
            adminRepository.deleteCommentAsAdmin(commentId)
                .onSuccess { emitMessage("Comment deleted") }
                .onFailure { emitMessage(it.localizedMessage ?: "Failed to delete comment") }
        }
    }

    fun adminUpdateUser(userId: String, accountStatus: String, creatorTier: String) {
        if (!isAdminUser) return
        viewModelScope.launch {
            adminRepository.updateUserModeration(userId, accountStatus, creatorTier)
                .onSuccess { emitMessage("Updated user account") }
                .onFailure { emitMessage(it.localizedMessage ?: "Failed to update user") }
        }
    }

    fun adminSeedCategories() {
        if (!isAdminUser) return
        viewModelScope.launch {
            adminRepository.seedDefaultCategories()
                .onSuccess { emitMessage("Synced all 24 categories to Firestore") }
                .onFailure { emitMessage(it.localizedMessage ?: "Failed to sync categories") }
        }
    }

    fun adminUpsertCategory(id: String, name: String, accentHex: String, sortOrder: Long, active: Boolean) {
        if (!isAdminUser) return
        viewModelScope.launch {
            adminRepository.upsertCategory(id, name, accentHex, sortOrder, active)
                .onSuccess { emitMessage("Category \"$name\" saved") }
                .onFailure { emitMessage(it.localizedMessage ?: "Failed to save category") }
        }
    }

    fun adminDeleteCategory(categoryId: String) {
        if (!isAdminUser) return
        viewModelScope.launch {
            adminRepository.deleteCategory(categoryId)
                .onSuccess { emitMessage("Category deleted") }
                .onFailure { emitMessage(it.localizedMessage ?: "Failed to delete category") }
        }
    }

    fun adminSavePlatformConfig(config: PlatformConfig) {
        if (!isAdminUser) return
        viewModelScope.launch {
            adminRepository.savePlatformConfig(config)
                .onSuccess { emitMessage("Platform settings & ad controls saved") }
                .onFailure { emitMessage(it.localizedMessage ?: "Failed to save settings") }
        }
    }
}
