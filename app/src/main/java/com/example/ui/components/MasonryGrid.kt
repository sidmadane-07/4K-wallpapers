package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PinPost
import com.example.data.PlatformConfig

@Composable
fun PinMasonryGrid(
    posts: List<PinPost>,
    savedPostIds: Set<String>,
    platformConfig: PlatformConfig,
    isPremiumUser: Boolean,
    columns: Int = 2,
    contentPadding: PaddingValues = PaddingValues(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 96.dp),
    headerContent: (@Composable () -> Unit)? = null,
    onPinClick: (PinPost) -> Unit,
    onSaveClick: (PinPost) -> Unit,
    onShareClick: (PinPost) -> Unit,
    onUpgradeClick: () -> Unit = {},
    onLoadMore: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val gridState = rememberLazyStaggeredGridState()

    LazyVerticalStaggeredGrid(
        state = gridState,
        columns = StaggeredGridCells.Fixed(columns),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalItemSpacing = 14.dp,
        modifier = modifier
    ) {
        if (headerContent != null) {
            item(span = StaggeredGridItemSpan.FullLine) {
                headerContent()
            }
        }

        itemsIndexed(
            items = posts,
            key = { index, post -> "${post.id}_$index" }
        ) { index, post ->
            if (index >= posts.lastIndex - 2) {
                LaunchedEffect(posts.size) { onLoadMore() }
            }

            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                PinMasonryCard(
                    post = post,
                    isSaved = post.id in savedPostIds,
                    showSponsoredBadge = post.sponsored && platformConfig.sponsoredPostsEnabled,
                    onClick = { onPinClick(post) },
                    onSaveClick = { onSaveClick(post) },
                    onShareClick = { onShareClick(post) }
                )

                // Native promotional card slot (monetization-ready, suppressed for Pro subscribers)
                if (index == 3 && platformConfig.nativeAdsEnabled && !isPremiumUser) {
                    NativePromoCard(
                        headline = platformConfig.promoHeadline,
                        cta = platformConfig.promoCta,
                        price = platformConfig.premiumPriceMonthly,
                        onUpgradeClick = onUpgradeClick
                    )
                }
            }
        }
    }
}

@Composable
fun PinMasonryCard(
    post: PinPost,
    isSaved: Boolean,
    showSponsoredBadge: Boolean,
    onClick: () -> Unit,
    onSaveClick: () -> Unit,
    onShareClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("pin_card_${post.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(post.aspectRatio.toFloat().coerceIn(0.56f, 1.45f))
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            PinMediaVisual(
                mediaRef = post.mediaRef,
                title = post.title,
                contentDescription = post.title,
                isVideo = post.mediaType == "VIDEO",
                modifier = Modifier.matchParentSize()
            )

            // Subtle bottom vignette for crisp action legibility
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.42f))
                        )
                    )
            )

            // Featured / Sponsored editorial badge
            if (showSponsoredBadge || post.featured) {
                Surface(
                    color = if (showSponsoredBadge) Color.Black.copy(alpha = 0.72f)
                    else MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        if (!showSponsoredBadge) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                        }
                        Text(
                            text = if (showSponsoredBadge) "Sponsored" else "Trending",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = Color.White
                        )
                    }
                }
            }

            // Floating Save Pill on Bottom-End
            Surface(
                onClick = onSaveClick,
                shape = RoundedCornerShape(20.dp),
                color = if (isSaved) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .testTag("pin_save_button_${post.id}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = if (isSaved) "Saved" else "Save",
                        tint = if (isSaved) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isSaved) "Saved" else "Save",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isSaved) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = post.title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 0.dp, top = 2.dp)
        ) {
            CreatorAvatar(
                avatarRef = post.authorAvatarRef,
                name = post.authorName,
                sizeDp = 22
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = post.authorUsername.ifBlank { post.authorName },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onShareClick,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("pin_share_button_${post.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.Share,
                    contentDescription = "Share ${post.title}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun NativePromoCard(
    headline: String,
    cta: String,
    price: String,
    onUpgradeClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.secondary,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onUpgradeClick)
            .testTag("native_promo_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = CircleShape
            ) {
                Text(
                    text = "PRO • $price",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = headline.ifBlank { "Pinspiration Pro • Ad-free boards" },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onUpgradeClick,
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = cta.ifBlank { "Upgrade" }, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
