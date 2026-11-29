package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CategoryItem
import com.example.data.PinPost
import com.example.data.PlatformConfig
import com.example.data.StarterCatalog
import com.example.data.UserProfile
import com.example.ui.components.CreatorAvatar
import com.example.ui.components.PinMasonryGrid

private enum class SearchScope(val label: String) {
    ALL("All"),
    KEYWORDS("Keywords"),
    CATEGORIES("Categories"),
    HASHTAGS("#Hashtags"),
    CREATORS("Creators")
}

@Composable
fun SearchScreen(
    initialQuery: String,
    posts: List<PinPost>,
    creators: List<UserProfile>,
    categories: List<CategoryItem>,
    recentSearches: List<String>,
    savedPostIds: Set<String>,
    platformConfig: PlatformConfig,
    isPremiumUser: Boolean,
    columns: Int,
    onRecordSearch: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    onBack: () -> Unit,
    onPinClick: (PinPost) -> Unit,
    onSaveClick: (PinPost) -> Unit,
    onShareClick: (PinPost) -> Unit,
    onCreatorClick: (UserProfile) -> Unit,
    onUpgradeClick: () -> Unit
) {
    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    var activeScope by remember { mutableStateOf(SearchScope.ALL) }

    val cleanQuery = query.trim().removePrefix("#")

    val matchedCreators = remember(creators, cleanQuery) {
        if (cleanQuery.isBlank()) emptyList()
        else creators.filter {
            it.displayName.contains(cleanQuery, ignoreCase = true) ||
                it.username.contains(cleanQuery, ignoreCase = true) ||
                it.bio.contains(cleanQuery, ignoreCase = true)
        }
    }

    val matchedCategories = remember(categories, cleanQuery) {
        if (cleanQuery.isBlank()) categories.take(8)
        else categories.filter { it.name.contains(cleanQuery, ignoreCase = true) }
    }

    val matchedPosts = remember(posts, cleanQuery, activeScope) {
        if (cleanQuery.isBlank()) posts
        else posts.filter { post ->
            when (activeScope) {
                SearchScope.ALL ->
                    post.title.contains(cleanQuery, ignoreCase = true) ||
                        post.description.contains(cleanQuery, ignoreCase = true) ||
                        post.category.contains(cleanQuery, ignoreCase = true) ||
                        post.authorName.contains(cleanQuery, ignoreCase = true) ||
                        post.authorUsername.contains(cleanQuery, ignoreCase = true) ||
                        post.hashtags.any { it.contains(cleanQuery, ignoreCase = true) }
                SearchScope.KEYWORDS ->
                    post.title.contains(cleanQuery, ignoreCase = true) ||
                        post.description.contains(cleanQuery, ignoreCase = true)
                SearchScope.CATEGORIES ->
                    post.category.contains(cleanQuery, ignoreCase = true)
                SearchScope.HASHTAGS ->
                    post.hashtags.any { it.contains(cleanQuery, ignoreCase = true) }
                SearchScope.CREATORS ->
                    post.authorName.contains(cleanQuery, ignoreCase = true) ||
                        post.authorUsername.contains(cleanQuery, ignoreCase = true)
            }
        }
    }

    val suggestedKeywords = remember(posts, cleanQuery) {
        val allTags = posts.flatMap { it.hashtags }.distinct()
        if (cleanQuery.isBlank()) allTags.take(10)
        else allTags.filter { it.contains(cleanQuery, ignoreCase = true) }.take(8)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        // Top Search Input Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("search_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back"
                )
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search keywords, #tags, creators…") },
                singleLine = true,
                shape = RoundedCornerShape(26.dp),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search")
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    if (query.isNotBlank()) onRecordSearch(query.trim())
                }),
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
                    .testTag("search_query_input")
            )
        }

        // Scope filter chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(SearchScope.entries) { scope ->
                FilterChip(
                    selected = activeScope == scope,
                    onClick = { activeScope = scope },
                    label = { Text(scope.label) },
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.testTag("search_scope_${scope.name.lowercase()}")
                )
            }
        }

        val displayPosts = if (matchedPosts.isNotEmpty()) matchedPosts else posts

        PinMasonryGrid(
            posts = displayPosts,
            savedPostIds = savedPostIds,
            platformConfig = platformConfig,
            isPremiumUser = isPremiumUser,
            columns = columns,
            headerContent = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Recent Searches
                    if (recentSearches.isNotEmpty() && cleanQuery.isBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Filled.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Recent Searches",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onClearRecentSearches) {
                                Text("Clear", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(recentSearches) { item ->
                                AssistChip(
                                    onClick = { query = item },
                                    label = { Text(item) },
                                    shape = RoundedCornerShape(18.dp)
                                )
                            }
                        }
                    }

                    // Trending Searches & Suggested Keywords
                    if (cleanQuery.isBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.TrendingUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Trending Searches", style = MaterialTheme.typography.titleSmall)
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(StarterCatalog.trendingSearches) { trend ->
                                AssistChip(
                                    onClick = {
                                        query = trend
                                        onRecordSearch(trend)
                                    },
                                    label = { Text(trend) },
                                    shape = RoundedCornerShape(18.dp)
                                )
                            }
                        }
                    }

                    if (suggestedKeywords.isNotEmpty()) {
                        Text(
                            text = "Suggested Hashtags",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(suggestedKeywords) { tag ->
                                AssistChip(
                                    onClick = {
                                        query = "#$tag"
                                        activeScope = SearchScope.HASHTAGS
                                        onRecordSearch("#$tag")
                                    },
                                    label = { Text("#$tag") },
                                    shape = RoundedCornerShape(18.dp)
                                )
                            }
                        }
                    }

                    // Matched Categories
                    if (matchedCategories.isNotEmpty() && cleanQuery.isNotBlank()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(matchedCategories, key = { it.id }) { cat ->
                                FilterChip(
                                    selected = cleanQuery.equals(cat.name, ignoreCase = true),
                                    onClick = {
                                        query = cat.name
                                        activeScope = SearchScope.CATEGORIES
                                        onRecordSearch(cat.name)
                                    },
                                    label = { Text(cat.name) }
                                )
                            }
                        }
                    }

                    // Matched Creators
                    if (matchedCreators.isNotEmpty()) {
                        Text("Creators", style = MaterialTheme.typography.titleSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(matchedCreators, key = { it.userId }) { creator ->
                                Surface(
                                    onClick = { onCreatorClick(creator) },
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        CreatorAvatar(
                                            avatarRef = creator.avatarRef,
                                            name = creator.displayName,
                                            sizeDp = 34
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = creator.displayName,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "@${creator.username}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = when {
                            cleanQuery.isBlank() -> "Discover Visual Ideas"
                            matchedPosts.isEmpty() -> "No exact matches for \"$query\" — Related Recommendations"
                            else -> "${matchedPosts.size} results for \"$query\""
                        },
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            },
            onPinClick = {
                if (cleanQuery.isNotBlank()) onRecordSearch(query.trim())
                onPinClick(it)
            },
            onSaveClick = onSaveClick,
            onShareClick = onShareClick,
            onUpgradeClick = onUpgradeClick,
            modifier = Modifier.fillMaxSize()
        )
    }
}
