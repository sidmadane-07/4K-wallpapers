package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.AssistChip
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CategoryItem
import com.example.data.PinPost
import com.example.data.PlatformConfig
import com.example.data.StarterCatalog
import com.example.ui.components.PinMasonryGrid

@Composable
fun ExploreScreen(
    categories: List<CategoryItem>,
    posts: List<PinPost>,
    savedPostIds: Set<String>,
    platformConfig: PlatformConfig,
    isPremiumUser: Boolean,
    columns: Int,
    onOpenSearchWithQuery: (String) -> Unit,
    onPinClick: (PinPost) -> Unit,
    onSaveClick: (PinPost) -> Unit,
    onShareClick: (PinPost) -> Unit,
    onUpgradeClick: () -> Unit
) {
    var selectedCategory by remember { mutableStateOf<String?>(null) }

    val displayedPosts = remember(posts, selectedCategory) {
        if (selectedCategory == null) posts
        else {
            val exact = posts.filter { it.category.equals(selectedCategory, ignoreCase = true) }
            if (exact.isNotEmpty()) exact else posts.filter {
                it.title.contains(selectedCategory.orEmpty().substringBefore(" "), ignoreCase = true) ||
                    it.hashtags.any { tag -> tag.contains(selectedCategory.orEmpty().substringBefore(" "), ignoreCase = true) }
            }.ifEmpty { posts }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        // Explore Search Header
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Explore Ideas",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${categories.size} curated categories & daily trends",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (selectedCategory != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 10.dp, end = 4.dp)
                        ) {
                            Text(
                                text = selectedCategory!!,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            IconButton(
                                onClick = { selectedCategory = null },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Clear category filter",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                onClick = { onOpenSearchWithQuery("") },
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("explore_search_bar")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Search all 24 categories, creators, #tags…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        PinMasonryGrid(
            posts = displayedPosts,
            savedPostIds = savedPostIds,
            platformConfig = platformConfig,
            isPremiumUser = isPremiumUser,
            columns = columns,
            headerContent = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Trending Searches Chips
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.TrendingUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Trending Searches",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(horizontal = 2.dp)
                        ) {
                            items(StarterCatalog.trendingSearches) { trend ->
                                AssistChip(
                                    onClick = { onOpenSearchWithQuery(trend) },
                                    label = { Text(trend, style = MaterialTheme.typography.labelMedium) },
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier.testTag("trend_chip_${trend.take(12)}")
                                )
                            }
                        }
                    }

                    // All 24 Explore Categories (2-row scrollable editorial cards)
                    Column {
                        Text(
                            text = "Browse All Categories (${categories.size})",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                        )
                        val rows = categories.chunked((categories.size + 1) / 2)
                        rows.forEachIndexed { rowIdx, rowItems ->
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp)
                            ) {
                                items(rowItems, key = { "${rowIdx}_${it.id}" }) { cat ->
                                    val isSelected = selectedCategory == cat.name
                                    val accent = remember(cat.accentHex) { parseHexColor(cat.accentHex) }
                                    Box(
                                        modifier = Modifier
                                            .width(156.dp)
                                            .height(74.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(
                                                        accent,
                                                        accent.copy(alpha = 0.72f),
                                                        Color(0xFF111113)
                                                    )
                                                )
                                            )
                                            .clickable {
                                                selectedCategory = if (isSelected) null else cat.name
                                            }
                                            .padding(12.dp)
                                            .testTag("category_card_${cat.slug}")
                                    ) {
                                        Text(
                                            text = cat.name,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = Color.White,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.align(Alignment.BottomStart)
                                        )
                                        if (isSelected) {
                                            Surface(
                                                color = Color.White,
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.align(Alignment.TopEnd)
                                            ) {
                                                Text(
                                                    text = "Active",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.Black,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = if (selectedCategory != null) "Pins in $selectedCategory" else "Recommended For You",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                }
            },
            onPinClick = onPinClick,
            onSaveClick = onSaveClick,
            onShareClick = onShareClick,
            onUpgradeClick = onUpgradeClick,
            modifier = Modifier.fillMaxSize()
        )
    }
}

private fun parseHexColor(hex: String): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        Color(0xFFE60023)
    }
}
