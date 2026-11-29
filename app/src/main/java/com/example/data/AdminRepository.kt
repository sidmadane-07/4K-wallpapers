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

class AdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    companion object {
        const val BOOTSTRAPPED_ADMIN_EMAIL = "sidmadane@gmail.com"
    }

    fun isCurrentUserBootstrappedAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
    }

    private fun <T> Flow<T>.logAdminErrors(op: OperationType, path: String): Flow<T> =
        catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val ex = fsError ?: (error as? Exception)
            if (ex != null && auth.currentUser != null) {
                handleFirestoreError(ex, op, path)
            }
            throw error
        }

    fun observeAllUsers(): Flow<List<UserProfile>> = flow {
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snap -> snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAdminErrors(OperationType.LIST, "users")
        )
    }

    fun observeAllPosts(): Flow<List<PinPost>> = flow {
        emitAll(
            db.collection("posts")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PinPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAdminErrors(OperationType.LIST, "posts")
        )
    }

    fun observeAllReports(): Flow<List<ContentReport>> = flow {
        emitAll(
            db.collection("reports")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ContentReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAdminErrors(OperationType.LIST, "reports")
        )
    }

    fun observeAllComments(): Flow<List<Comment>> = flow {
        emitAll(
            db.collection("comments")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Comment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAdminErrors(OperationType.LIST, "comments")
        )
    }

    fun observeAllCategories(): Flow<List<CategoryItem>> = flow {
        emitAll(
            db.collection("categories")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CategoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.sortOrder }
                }
                .logAdminErrors(OperationType.LIST, "categories")
        )
    }

    suspend fun updateUserModeration(userId: String, accountStatus: String, creatorTier: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            db.collection("users").document(userId).update(
                mapOf(
                    "accountStatus" to accountStatus,
                    "creatorTier" to creatorTier,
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

    suspend fun updatePostCuration(postId: String, featured: Boolean, sponsored: Boolean): Result<Unit> {
        val path = "posts/$postId"
        return try {
            db.collection("posts").document(postId).update(
                mapOf(
                    "featured" to featured,
                    "sponsored" to sponsored,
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

    suspend fun deletePostAsAdmin(postId: String): Result<Unit> {
        val path = "posts/$postId"
        return try {
            db.collection("posts").document(postId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updateReportStatus(reportId: String, status: String): Result<Unit> {
        val path = "reports/$reportId"
        return try {
            db.collection("reports").document(reportId).update(
                mapOf(
                    "status" to status,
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

    suspend fun updateCommentStatus(commentId: String, status: String): Result<Unit> {
        val path = "comments/$commentId"
        return try {
            db.collection("comments").document(commentId).update(
                mapOf(
                    "status" to status,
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

    suspend fun deleteCommentAsAdmin(commentId: String): Result<Unit> {
        val path = "comments/$commentId"
        return try {
            db.collection("comments").document(commentId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun seedDefaultCategories(): Result<Unit> {
        return try {
            val batch = db.batch()
            StarterCatalog.defaultCategories.forEach { cat ->
                val ref = db.collection("categories").document(cat.id)
                batch.set(
                    ref,
                    mapOf(
                        "name" to cat.name,
                        "slug" to cat.slug,
                        "accentHex" to cat.accentHex,
                        "sortOrder" to cat.sortOrder,
                        "active" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "categories")
            Result.failure(e)
        }
    }

    suspend fun upsertCategory(
        id: String,
        name: String,
        accentHex: String,
        sortOrder: Long,
        active: Boolean
    ): Result<Unit> {
        val safeId = id.ifBlank {
            "cat_" + name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(40)
        }
        val path = "categories/$safeId"
        return try {
            val slug = name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "category" }.take(60)
            val cleanHex = if (accentHex.matches(Regex("^#[0-9A-Fa-f]{6}$"))) accentHex else "#E60023"
            db.collection("categories").document(safeId).set(
                mapOf(
                    "name" to name.trim().take(60),
                    "slug" to slug,
                    "accentHex" to cleanHex,
                    "sortOrder" to sortOrder.coerceIn(0L, 500L),
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCategory(categoryId: String): Result<Unit> {
        val path = "categories/$categoryId"
        return try {
            db.collection("categories").document(categoryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun savePlatformConfig(config: PlatformConfig): Result<Unit> {
        val path = "platform_config/global"
        return try {
            db.collection("platform_config").document("global").set(
                mapOf(
                    "bannerAdsEnabled" to config.bannerAdsEnabled,
                    "nativeAdsEnabled" to config.nativeAdsEnabled,
                    "sponsoredPostsEnabled" to config.sponsoredPostsEnabled,
                    "promoHeadline" to config.promoHeadline.trim().take(120),
                    "promoCta" to config.promoCta.trim().take(40),
                    "premiumPriceMonthly" to config.premiumPriceMonthly.trim().take(20).ifBlank { "$4.99/mo" },
                    "downloadsGloballyEnabled" to config.downloadsGloballyEnabled,
                    "maintenanceBanner" to config.maintenanceBanner.trim().take(200),
                    "publicReadable" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
