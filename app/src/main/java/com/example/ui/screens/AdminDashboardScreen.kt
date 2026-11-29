package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CategoryItem
import com.example.data.Comment
import com.example.data.ContentReport
import com.example.data.PinPost
import com.example.data.PlatformConfig
import com.example.data.UserProfile

private enum class AdminTab(val label: String) {
    STATS("Stats"),
    POSTS("Posts"),
    REPORTS("Reports"),
    COMMENTS("Comments"),
    USERS("Users"),
    CATEGORIES("Categories"),
    SETTINGS("Ads & Settings")
}

@Composable
fun AdminDashboardScreen(
    users: List<UserProfile>,
    posts: List<PinPost>,
    reports: List<ContentReport>,
    comments: List<Comment>,
    categories: List<CategoryItem>,
    platformConfig: PlatformConfig,
    onBack: () -> Unit,
    onTogglePostCuration: (PinPost, Boolean, Boolean) -> Unit,
    onDeletePost: (String) -> Unit,
    onResolveReport: (String, String) -> Unit,
    onModerateComment: (String, String) -> Unit,
    onDeleteComment: (String) -> Unit,
    onUpdateUser: (String, String, String) -> Unit,
    onSeedCategories: () -> Unit,
    onUpsertCategory: (id: String, name: String, hex: String, order: Long, active: Boolean) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onSavePlatformConfig: (PlatformConfig) -> Unit
) {
    var activeTab by remember { mutableStateOf(AdminTab.STATS) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("admin_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column {
                Text("Admin Console", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Moderation, Categories, Users & Monetization",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(AdminTab.entries) { tab ->
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { activeTab = tab },
                    label = { Text(tab.label) },
                    modifier = Modifier.testTag("admin_tab_${tab.name.lowercase()}")
                )
            }
        }

        when (activeTab) {
            AdminTab.STATS -> {
                val openReports = reports.count { it.status == "OPEN" }
                val premiumUsers = users.count { it.creatorTier == "PREMIUM" }
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                            StatTile("Total Users", users.size.toString(), "$premiumUsers Pro", Modifier.weight(1f))
                            StatTile("Live Posts", posts.size.toString(), "${posts.count { it.featured }} Featured", Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                            StatTile("Open Reports", openReports.toString(), "${reports.size} Total", Modifier.weight(1f))
                            StatTile("Comments", comments.size.toString(), "${comments.count { it.status == "HIDDEN" }} Hidden", Modifier.weight(1f))
                        }
                    }
                    item {
                        StatTile(
                            title = "Active Categories in Cloud",
                            value = categories.size.toString(),
                            subtitle = if (categories.isEmpty()) "Tap Categories tab to sync all 24 defaults" else "Synced to Firestore",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            AdminTab.POSTS -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (posts.isEmpty()) {
                        item {
                            Text("No user-uploaded posts yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    items(posts, key = { it.id }) { post ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(post.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "@${post.authorUsername} • ${post.category} • ${post.visibility}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onDeletePost(post.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete post", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = post.featured,
                                        onClick = { onTogglePostCuration(post, !post.featured, post.sponsored) },
                                        leadingIcon = { Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        label = { Text(if (post.featured) "Featured" else "Feature") }
                                    )
                                    FilterChip(
                                        selected = post.sponsored,
                                        onClick = { onTogglePostCuration(post, post.featured, !post.sponsored) },
                                        label = { Text(if (post.sponsored) "Sponsored" else "Sponsor") }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AdminTab.REPORTS -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (reports.isEmpty()) {
                        item {
                            Text("No moderation reports submitted.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    items(reports, key = { it.id }) { report ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "${report.targetType}: ${report.reason} (${report.status})",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                if (report.details.isNotBlank()) {
                                    Text(report.details, style = MaterialTheme.typography.bodySmall)
                                }
                                Text(
                                    text = "Target ID: ${report.targetId}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { onResolveReport(report.id, "RESOLVED") }) {
                                        Text("Resolve")
                                    }
                                    OutlinedButton(onClick = { onResolveReport(report.id, "DISMISSED") }) {
                                        Text("Dismiss")
                                    }
                                    if (report.targetType == "POST") {
                                        TextButton(onClick = {
                                            onDeletePost(report.targetId)
                                            onResolveReport(report.id, "RESOLVED")
                                        }) {
                                            Text("Delete Post", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AdminTab.COMMENTS -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (comments.isEmpty()) {
                        item { Text("No comments to moderate.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    items(comments, key = { it.id }) { comment ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("${comment.authorName} • ${comment.status}", style = MaterialTheme.typography.labelLarge)
                                Text(comment.text, style = MaterialTheme.typography.bodyMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = {
                                        val next = if (comment.status == "VISIBLE") "HIDDEN" else "VISIBLE"
                                        onModerateComment(comment.id, next)
                                    }) {
                                        Text(if (comment.status == "VISIBLE") "Hide" else "Restore")
                                    }
                                    TextButton(onClick = { onDeleteComment(comment.id) }) {
                                        Text("Delete", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AdminTab.USERS -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(users, key = { it.userId }) { user ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("${user.displayName} (@${user.username})", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Status: ${user.accountStatus} • Tier: ${user.creatorTier} • ${user.postsCount} posts",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = {
                                        val nextStatus = if (user.accountStatus == "ACTIVE") "SUSPENDED" else "ACTIVE"
                                        onUpdateUser(user.userId, nextStatus, user.creatorTier)
                                    }) {
                                        Text(if (user.accountStatus == "ACTIVE") "Suspend" else "Activate")
                                    }
                                    OutlinedButton(onClick = {
                                        val nextTier = if (user.creatorTier == "PREMIUM") "STANDARD" else "PREMIUM"
                                        onUpdateUser(user.userId, user.accountStatus, nextTier)
                                    }) {
                                        Text(if (user.creatorTier == "PREMIUM") "Set Standard" else "Grant Pro")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AdminTab.CATEGORIES -> {
                var newCategoryName by remember { mutableStateOf("") }
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = newCategoryName,
                                onValueChange = { newCategoryName = it.take(60) },
                                label = { Text("New Category Name") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    if (newCategoryName.isNotBlank()) {
                                        onUpsertCategory("", newCategoryName, "#E60023", (categories.size + 1).toLong(), true)
                                        newCategoryName = ""
                                    }
                                }
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Add category")
                            }
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = onSeedCategories,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sync All 24 Default Categories to Firestore")
                        }
                    }
                    items(categories, key = { it.id }) { cat ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cat.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        if (cat.active) "Active" else "Hidden",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = cat.active,
                                    onCheckedChange = {
                                        onUpsertCategory(cat.id, cat.name, cat.accentHex, cat.sortOrder, it)
                                    }
                                )
                                IconButton(onClick = { onDeleteCategory(cat.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete category", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            AdminTab.SETTINGS -> {
                var bannerAds by remember(platformConfig) { mutableStateOf(platformConfig.bannerAdsEnabled) }
                var nativeAds by remember(platformConfig) { mutableStateOf(platformConfig.nativeAdsEnabled) }
                var sponsoredPosts by remember(platformConfig) { mutableStateOf(platformConfig.sponsoredPostsEnabled) }
                var downloadsEnabled by remember(platformConfig) { mutableStateOf(platformConfig.downloadsGloballyEnabled) }
                var promoHeadline by remember(platformConfig) { mutableStateOf(platformConfig.promoHeadline) }
                var promoCta by remember(platformConfig) { mutableStateOf(platformConfig.promoCta) }
                var proPrice by remember(platformConfig) { mutableStateOf(platformConfig.premiumPriceMonthly) }
                var maintenance by remember(platformConfig) { mutableStateOf(platformConfig.maintenanceBanner) }

                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        SettingsSwitchRow("Banner Advertisements", bannerAds) { bannerAds = it }
                        SettingsSwitchRow("Native Feed Promotions", nativeAds) { nativeAds = it }
                        SettingsSwitchRow("Sponsored Post Badges", sponsoredPosts) { sponsoredPosts = it }
                        SettingsSwitchRow("Global Image Downloads", downloadsEnabled) { downloadsEnabled = it }
                    }
                    item {
                        OutlinedTextField(
                            value = promoHeadline,
                            onValueChange = { promoHeadline = it.take(120) },
                            label = { Text("Promotional Banner Headline") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = promoCta,
                                onValueChange = { promoCta = it.take(40) },
                                label = { Text("CTA Label") },
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = proPrice,
                                onValueChange = { proPrice = it.take(20) },
                                label = { Text("Pro Price") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = maintenance,
                            onValueChange = { maintenance = it.take(200) },
                            label = { Text("Platform Announcement / Maintenance Banner") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        Button(
                            onClick = {
                                onSavePlatformConfig(
                                    platformConfig.copy(
                                        bannerAdsEnabled = bannerAds,
                                        nativeAdsEnabled = nativeAds,
                                        sponsoredPostsEnabled = sponsoredPosts,
                                        downloadsGloballyEnabled = downloadsEnabled,
                                        promoHeadline = promoHeadline,
                                        promoCta = promoCta,
                                        premiumPriceMonthly = proPrice,
                                        maintenanceBanner = maintenance,
                                        publicReadable = true
                                    )
                                )
                            },
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("admin_save_settings_button")
                        ) {
                            Text("Save Platform & Ad Settings")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(6.dp))
            Text(value, style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold))
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
