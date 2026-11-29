package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.Comment
import com.example.data.MediaHelper
import com.example.data.PinPost
import com.example.data.PlatformConfig
import com.example.ui.components.CreatorAvatar
import com.example.ui.components.PinMediaVisual
import com.example.ui.components.ReportContentDialog
import kotlinx.coroutines.launch

@Composable
fun PinDetailScreen(
    post: PinPost,
    currentUserId: String,
    isLiked: Boolean,
    isSaved: Boolean,
    isFollowingCreator: Boolean,
    comments: List<Comment>,
    moreFromCreator: List<PinPost>,
    relatedPosts: List<PinPost>,
    platformConfig: PlatformConfig,
    onObserveComments: (String?) -> Unit,
    onBack: () -> Unit,
    onToggleLike: () -> Unit,
    onSaveClick: () -> Unit,
    onShareClick: () -> Unit,
    onFollowClick: () -> Unit,
    onCreatorClick: (String) -> Unit,
    onHashtagClick: (String) -> Unit,
    onPostComment: (text: String, replyTo: Comment?) -> Unit,
    onReportPost: (reason: String, details: String) -> Unit,
    onBlockCreator: () -> Unit,
    onDeleteMyPost: () -> Unit,
    onOpenRelatedPin: (PinPost) -> Unit,
    onDownloadFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showMoreMenu by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var playVideo by remember { mutableStateOf(false) }
    var commentDraft by remember { mutableStateOf("") }
    var replyingTo by remember { mutableStateOf<Comment?>(null) }

    LaunchedEffect(post.id) {
        onObserveComments(post.id)
    }
    DisposableEffect(post.id) {
        onDispose { onObserveComments(null) }
    }

    val topLevelComments = remember(comments) { comments.filter { it.parentCommentId.isBlank() } }
    val repliesByParent = remember(comments) {
        comments.filter { it.parentCommentId.isNotBlank() }.groupBy { it.parentCommentId }
    }
    val canDownload = post.downloadAllowed && platformConfig.downloadsGloballyEnabled

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyColumn(
            contentPadding = PaddingValues(bottom = 96.dp),
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Top Header Bar
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("pin_detail_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    if (canDownload) {
                        IconButton(
                            onClick = {
                                scope.launch {
                                    MediaHelper.savePinImageToGallery(context, post)
                                        .onSuccess { onDownloadFeedback(it) }
                                        .onFailure { onDownloadFeedback(it.localizedMessage ?: "Download failed") }
                                }
                            },
                            modifier = Modifier.testTag("pin_detail_download_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = "Download image")
                        }
                    }
                    IconButton(
                        onClick = onShareClick,
                        modifier = Modifier.testTag("pin_detail_share_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "Share pin")
                    }
                    Box {
                        IconButton(
                            onClick = { showMoreMenu = true },
                            modifier = Modifier.testTag("pin_detail_more_button")
                        ) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "More options")
                        }
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Report Pin") },
                                leadingIcon = { Icon(Icons.Filled.Flag, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    showReportDialog = true
                                }
                            )
                            if (post.authorId != currentUserId) {
                                DropdownMenuItem(
                                    text = { Text("Block @${post.authorUsername}") },
                                    leadingIcon = { Icon(Icons.Filled.PersonOff, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        onBlockCreator()
                                    }
                                )
                            } else if (!post.starterOnly) {
                                DropdownMenuItem(
                                    text = { Text("Delete Pin", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Filled.Delete,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        onDeleteMyPost()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Large Hero Image or Video Player
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .aspectRatio(post.aspectRatio.toFloat().coerceIn(0.62f, 1.4f))
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    if (playVideo && post.mediaType == "VIDEO" && post.videoUrl.isNotBlank()) {
                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    val controller = MediaController(ctx)
                                    controller.setAnchorView(this)
                                    setMediaController(controller)
                                    setVideoURI(Uri.parse(post.videoUrl))
                                    start()
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        PinMediaVisual(
                            mediaRef = post.mediaRef,
                            title = post.title,
                            contentDescription = post.title,
                            isVideo = false,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (post.mediaType == "VIDEO" && post.videoUrl.isNotBlank()) {
                            Surface(
                                onClick = { playVideo = true },
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(64.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = "Play video",
                                        tint = Color.White,
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Primary Social Action Strip (Like, Save, Source Link)
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Surface(
                        onClick = onToggleLike,
                        shape = RoundedCornerShape(24.dp),
                        color = if (isLiked) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("pin_detail_like_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        ) {
                            Icon(
                                imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Like",
                                tint = if (isLiked) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = (post.likesCount + if (post.starterOnly && isLiked) 1 else 0).toString(),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    if (post.sourceLink.startsWith("http://") || post.sourceLink.startsWith("https://")) {
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(post.sourceLink)))
                                }
                            },
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("pin_detail_visit_link_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Visit")
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    Button(
                        onClick = onSaveClick,
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSaved) MaterialTheme.colorScheme.secondary
                            else MaterialTheme.colorScheme.primary,
                            contentColor = if (isSaved) MaterialTheme.colorScheme.onSecondary
                            else MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("pin_detail_save_button")
                    ) {
                        Icon(
                            imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isSaved) "Saved" else "Save")
                    }
                }
            }

            // Title, Description, Hashtags, and Creator Profile Row
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = post.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    if (post.description.isNotBlank()) {
                        Text(
                            text = post.description,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Category & Hashtag Chips
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            AssistChip(
                                onClick = { onHashtagClick(post.category) },
                                label = { Text(post.category) },
                                shape = RoundedCornerShape(18.dp)
                            )
                        }
                        items(post.hashtags) { tag ->
                            AssistChip(
                                onClick = { onHashtagClick("#$tag") },
                                label = { Text("#$tag") },
                                shape = RoundedCornerShape(18.dp)
                            )
                        }
                    }

                    // Creator Row with Follow Button
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onCreatorClick(post.authorId) }
                                .padding(12.dp)
                        ) {
                            CreatorAvatar(
                                avatarRef = post.authorAvatarRef,
                                name = post.authorName,
                                sizeDp = 44
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = post.authorName,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "@${post.authorUsername}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (post.authorId != currentUserId) {
                                Button(
                                    onClick = onFollowClick,
                                    shape = RoundedCornerShape(22.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isFollowingCreator) MaterialTheme.colorScheme.surface
                                        else MaterialTheme.colorScheme.secondary,
                                        contentColor = if (isFollowingCreator) MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.onSecondary
                                    ),
                                    modifier = Modifier.testTag("pin_detail_follow_button")
                                ) {
                                    Text(if (isFollowingCreator) "Following" else "Follow")
                                }
                            }
                        }
                    }
                }
            }

            // Comments & Replies Section
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider()
                    Text(
                        text = "Comments (${comments.size})",
                        style = MaterialTheme.typography.titleLarge
                    )

                    if (replyingTo != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "Replying to ${replyingTo!!.authorName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { replyingTo = null },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Cancel reply", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = commentDraft,
                            onValueChange = { commentDraft = it.take(500) },
                            placeholder = {
                                Text(
                                    if (replyingTo != null) "Write a reply…"
                                    else "Add a comment…"
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pin_comment_input")
                        )
                        IconButton(
                            onClick = {
                                if (commentDraft.isNotBlank()) {
                                    onPostComment(commentDraft.trim(), replyingTo)
                                    commentDraft = ""
                                    replyingTo = null
                                }
                            },
                            enabled = commentDraft.isNotBlank(),
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .testTag("pin_comment_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Post comment",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }

                    if (topLevelComments.isEmpty()) {
                        Text(
                            text = "Be the first to share a note on this pin.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        topLevelComments.forEach { comment ->
                            CommentRow(
                                comment = comment,
                                onReplyClick = { replyingTo = comment }
                            )
                            val replies = repliesByParent[comment.id].orEmpty()
                            replies.forEach { reply ->
                                CommentRow(
                                    comment = reply,
                                    isReply = true,
                                    onReplyClick = { replyingTo = comment }
                                )
                            }
                        }
                    }
                }
            }

            // More From Creator Strip
            if (moreFromCreator.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Text(
                            text = "More from ${post.authorName}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(moreFromCreator, key = { it.id }) { item ->
                                Column(
                                    modifier = Modifier
                                        .width(136.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { onOpenRelatedPin(item) }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(164.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                    ) {
                                        PinMediaVisual(
                                            mediaRef = item.mediaRef,
                                            title = item.title,
                                            contentDescription = item.title,
                                            modifier = Modifier.matchParentSize()
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Related Recommendations Grid (2-column pairs inside LazyColumn)
            if (relatedPosts.isNotEmpty()) {
                item {
                    Text(
                        text = "More like this",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
                items(relatedPosts.chunked(2)) { pair ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        pair.forEach { related ->
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onOpenRelatedPin(related) }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(related.aspectRatio.toFloat().coerceIn(0.65f, 1.25f))
                                        .clip(RoundedCornerShape(16.dp))
                                ) {
                                    PinMediaVisual(
                                        mediaRef = related.mediaRef,
                                        title = related.title,
                                        contentDescription = related.title,
                                        modifier = Modifier.matchParentSize()
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = related.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 2.dp)
                                )
                            }
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }

    if (showReportDialog) {
        ReportContentDialog(
            targetLabel = "Pin",
            onDismiss = { showReportDialog = false },
            onSubmit = { reason, details -> onReportPost(reason, details) }
        )
    }
}

@Composable
private fun CommentRow(
    comment: Comment,
    isReply: Boolean = false,
    onReplyClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (isReply) 34.dp else 0.dp, top = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        CreatorAvatar(
            avatarRef = comment.authorAvatarRef,
            name = comment.authorName,
            sizeDp = if (isReply) 26 else 32
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = comment.authorName,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = comment.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            TextButton(
                onClick = onReplyClick,
                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
                modifier = Modifier.height(28.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Reply", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
