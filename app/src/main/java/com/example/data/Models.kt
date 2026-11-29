package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val bio: String = "",
    val avatarRef: String = "",
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val postsCount: Long = 0L,
    val creatorTier: String = "STANDARD",
    val accountStatus: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserPrivateSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val blockedUserIds: List<String> = emptyList(),
    val premiumPlan: String = "FREE",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PinPost(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorUsername: String = "",
    val authorAvatarRef: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "",
    val hashtags: List<String> = emptyList(),
    val mediaType: String = "IMAGE",
    val mediaRef: String = "",
    val videoUrl: String = "",
    val aspectRatio: Double = 0.75,
    val sourceLink: String = "",
    val visibility: String = "PUBLIC",
    val downloadAllowed: Boolean = true,
    val featured: Boolean = false,
    val sponsored: Boolean = false,
    val likesCount: Long = 0L,
    val savesCount: Long = 0L,
    val commentsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val starterOnly: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class Board(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val title: String = "",
    val description: String = "",
    val coverRef: String = "",
    val visibility: String = "PUBLIC",
    val pinsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedPost(
    @DocumentId val id: String = "",
    val userId: String = "",
    val postId: String = "",
    val boardId: String = "",
    val postTitle: String = "",
    val postMediaRef: String = "",
    val postCategory: String = "",
    val postAspectRatio: Double = 0.75,
    @ServerTimestamp val savedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PostLike(
    @DocumentId val id: String = "",
    val userId: String = "",
    val postId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Comment(
    @DocumentId val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorAvatarRef: String = "",
    val parentCommentId: String = "",
    val text: String = "",
    val status: String = "VISIBLE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowRelation(
    @DocumentId val id: String = "",
    val followerId: String = "",
    val followedId: String = "",
    val followedName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val type: String = "LIKE",
    val targetPostId: String = "",
    val message: String = "",
    val readState: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DirectMessage(
    @DocumentId val id: String = "",
    val threadId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val recipientId: String = "",
    val recipientName: String = "",
    val participantIds: List<String> = emptyList(),
    val body: String = "",
    val sharedPostId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CategoryItem(
    @DocumentId val id: String = "",
    val name: String = "",
    val slug: String = "",
    val accentHex: String = "#E60023",
    val sortOrder: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ContentReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val targetType: String = "POST",
    val targetId: String = "",
    val reason: String = "",
    val details: String = "",
    val status: String = "OPEN",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlatformConfig(
    @DocumentId val id: String = "global",
    val bannerAdsEnabled: Boolean = true,
    val nativeAdsEnabled: Boolean = true,
    val sponsoredPostsEnabled: Boolean = true,
    val promoHeadline: String = "Pinspiration Pro • Ad-free boards & 4K exports",
    val promoCta: String = "Go Pro",
    val premiumPriceMonthly: String = "$4.99/mo",
    val downloadsGloballyEnabled: Boolean = true,
    val maintenanceBanner: String = "",
    val publicReadable: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
