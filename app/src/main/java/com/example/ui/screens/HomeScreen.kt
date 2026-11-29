package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.FollowRelation
import com.example.data.PinPost
import com.example.data.PlatformConfig
import com.example.data.UserProfile
import com.example.ui.components.CreatorAvatar
import com.example.ui.components.PinMasonryGrid

private enum class HomeFeedTab(val label: String) {
    FOR_YOU("For You"),
    TRENDING("Trending"),
    FOLLOWING("Following"),
    RECENT("Recent")
}

@Composable
fun HomeScreen(
    posts: List<PinPost>,
    creators: List<UserProfile>,
    following: List<FollowRelation>,
    savedPostIds: Set<String>,
    unreadNotificationsCount: Int,
    platformConfig: PlatformConfig,
    isPremiumUser: Boolean,
    feedPageSize: Int,
    columns: Int,
    onOpenSearch: () -> Unit,
    onOpenNotifications: () -> Unit,
    onPinClick: (PinPost) -> Unit,
    onSaveClick: (PinPost) -> Unit,
    onShareClick: (PinPost) -> Unit,
    onCreatorClick: (UserProfile) -> Unit,
    onUpgradeClick: () -> Unit,
    onLoadMore: () -> Unit
) {
    var activeTab by remember { mutableStateOf(HomeFeedTab.FOR_YOU) }
    val followedIds = remember(following) { following.map { it.followedId }.toSet() }

    val filteredPosts = remember(posts, activeTab, followedIds, feedPageSize) {
        val base = when (activeTab) {
            HomeFeedTab.FOR_YOU -> posts
            HomeFeedTab.TRENDING -> posts.sortedByDescending { (if (it.featured) 5000L else 0L) + it.likesCount + it.savesCount }
            HomeFeedTab.FOLLOWING -> posts.filter { it.authorId in followedIds }
            HomeFeedTab.RECENT -> posts.sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
        base.take(feedPageSize)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        // Editorial Top Brand & Search Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_pinspiration_mark),
                contentDescription = "Pinspiration logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Surface(
                onClick = onOpenSearch,
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .testTag("home_search_bar")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.search_placeholder),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(4.dp))
            IconButton(
                onClick = onOpenNotifications,
                modifier = Modifier.testTag("home_notifications_button")
            ) {
                BadgedBox(
                    badge = {
                        if (unreadNotificationsCount > 0) {
                            Badge(containerColor = MaterialTheme.colorScheme.primary) {
                                Text(
                                    text = unreadNotificationsCount.coerceAtMost(99).toString(),
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Filled.Notifications,
                        contentDescription = "Notifications",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }

        // Feed Segment Pills
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(HomeFeedTab.entries) { tab ->
                val selected = tab == activeTab
                FilterChip(
                    selected = selected,
                    onClick = { activeTab = tab },
                    label = {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge
                        )
                    },
                    shape = RoundedCornerShape(20.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondary,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    modifier = Modifier.testTag("home_tab_${tab.name.lowercase()}")
                )
            }
        }

        if (filteredPosts.isEmpty() && activeTab == HomeFeedTab.FOLLOWING) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Follow creators to personalize this feed",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Tap any creator below or open a pin to follow their latest drops.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            PinMasonryGrid(
                posts = filteredPosts,
                savedPostIds = savedPostIds,
                platformConfig = platformConfig,
                isPremiumUser = isPremiumUser,
                columns = columns,
                headerContent = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Optional Admin Maintenance Banner
                        if (platformConfig.maintenanceBanner.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = platformConfig.maintenanceBanner,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        // Popular Creators Strip
                        if (creators.isNotEmpty() && activeTab == HomeFeedTab.FOR_YOU) {
                            Column {
                                Text(
                                    text = "Popular Creators",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    contentPadding = PaddingValues(horizontal = 2.dp)
                                ) {
                                    items(creators.take(10), key = { it.userId }) { creator ->
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .width(68.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable { onCreatorClick(creator) }
                                                .padding(vertical = 4.dp)
                                                .testTag("popular_creator_${creator.userId}")
                                        ) {
                                            Box(contentAlignment = Alignment.BottomEnd) {
                                                CreatorAvatar(
                                                    avatarRef = creator.avatarRef,
                                                    name = creator.displayName,
                                                    sizeDp = 50
                                                )
                                                if (creator.creatorTier == "PREMIUM") {
                                                    Surface(
                                                        color = MaterialTheme.colorScheme.primary,
                                                        shape = CircleShape,
                                                        modifier = Modifier.size(16.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.WorkspacePremium,
                                                            contentDescription = "Pro Creator",
                                                            tint = MaterialTheme.colorScheme.onPrimary,
                                                            modifier = Modifier.padding(2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = creator.displayName.substringBefore(" "),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onBackground,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Banner Ad / Pro Promo Strip (monetization slot)
                        if (platformConfig.bannerAdsEnabled && !isPremiumUser) {
                            Surface(
                                onClick = onUpgradeClick,
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("home_banner_ad")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "AD",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = platformConfig.promoHeadline.ifBlank { "Upgrade to Pinspiration Pro" },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = platformConfig.promoCta.ifBlank { "Go Pro" },
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                },
                onPinClick = onPinClick,
                onSaveClick = onSaveClick,
                onShareClick = onShareClick,
                onUpgradeClick = onUpgradeClick,
                onLoadMore = onLoadMore,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
