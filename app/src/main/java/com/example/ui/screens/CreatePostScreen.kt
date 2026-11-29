package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CategoryItem
import com.example.data.MediaHelper
import com.example.ui.components.PinMediaVisual
import kotlinx.coroutines.launch

@Composable
fun CreatePostScreen(
    categories: List<CategoryItem>,
    onPublishPin: (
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
    ) -> Unit,
    onPinPublishedOpen: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var hashtagsRaw by remember { mutableStateOf("") }
    var selectedCategory by remember(categories) {
        mutableStateOf(categories.firstOrNull()?.name ?: "Art & Illustration")
    }
    var sourceLink by remember { mutableStateOf("") }
    var externalImageUrl by remember { mutableStateOf("") }
    var mediaType by remember { mutableStateOf("IMAGE") }
    var mediaRef by remember { mutableStateOf("") }
    var videoUrl by remember { mutableStateOf("") }
    var aspectRatio by remember { mutableDoubleStateOf(0.75) }
    var isPrivate by remember { mutableStateOf(false) }
    var downloadAllowed by remember { mutableStateOf(true) }
    var isProcessingMedia by remember { mutableStateOf(false) }
    var isPublishing by remember { mutableStateOf(false) }
    var mediaStatus by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isProcessingMedia = true
            mediaStatus = "Compressing JPG/PNG/WEBP thumbnail…"
            scope.launch {
                MediaHelper.compressImageUriToDataUri(context, uri)
                    .onSuccess { res ->
                        mediaType = "IMAGE"
                        mediaRef = res.dataUri
                        videoUrl = ""
                        aspectRatio = res.aspectRatio
                        mediaStatus = "Image ready & optimized for cloud sync"
                    }
                    .onFailure {
                        mediaStatus = it.localizedMessage ?: "Could not load selected image"
                    }
                isProcessingMedia = false
            }
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isProcessingMedia = true
            mediaStatus = "Extracting video preview frame…"
            scope.launch {
                MediaHelper.extractVideoThumbnailDataUri(context, uri)
                    .onSuccess { res ->
                        mediaType = "VIDEO"
                        mediaRef = res.dataUri
                        videoUrl = uri.toString()
                        aspectRatio = res.aspectRatio
                        mediaStatus = "Video frame extracted & ready"
                    }
                    .onFailure {
                        mediaType = "VIDEO"
                        mediaRef = "art:poster_crimson"
                        videoUrl = uri.toString()
                        mediaStatus = "Video linked with studio poster preview"
                    }
                isProcessingMedia = false
            }
        }
    }

    val effectiveMediaRef = mediaRef.ifBlank { externalImageUrl.trim() }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        item {
            Column {
                Text(
                    text = "Create Pin",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Upload JPG, PNG, WEBP images or videos directly to Pinspiration.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Media Upload Zone & Live Preview
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(16.dp)
                ) {
                    if (effectiveMediaRef.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.68f)
                                .aspectRatio(aspectRatio.toFloat().coerceIn(0.62f, 1.4f))
                                .clip(RoundedCornerShape(18.dp))
                        ) {
                            PinMediaVisual(
                                mediaRef = effectiveMediaRef,
                                title = title.ifBlank { "Preview" },
                                contentDescription = "Selected media preview",
                                isVideo = mediaType == "VIDEO",
                                modifier = Modifier.matchParentSize()
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    } else {
                        Icon(
                            imageVector = Icons.Filled.CloudUpload,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Select an image or video to publish",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    if (isProcessingMedia) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                imagePicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier.testTag("create_pick_image_button")
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Upload Image")
                        }
                        OutlinedButton(
                            onClick = {
                                videoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier.testTag("create_pick_video_button")
                        ) {
                            Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Upload Video")
                        }
                    }

                    if (mediaStatus != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = mediaStatus!!,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Or pick a quick studio canvas:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val quickAssets = listOf(
                            "drawable:img_pin_architecture" to "Villa",
                            "drawable:img_pin_fashion" to "Fashion",
                            "drawable:img_pin_interior" to "Interior",
                            "drawable:img_pin_botanical" to "Culinary"
                        )
                        quickAssets.forEach { (ref, label) ->
                            FilterChip(
                                selected = mediaRef == ref,
                                onClick = {
                                    mediaType = "IMAGE"
                                    mediaRef = ref
                                    videoUrl = ""
                                    aspectRatio = 0.75
                                    mediaStatus = "Selected $label studio template"
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }
        }

        // Optional Direct Image URL
        item {
            OutlinedTextField(
                value = externalImageUrl,
                onValueChange = {
                    externalImageUrl = it
                    if (it.startsWith("https://") && mediaRef.isBlank()) {
                        mediaType = "IMAGE"
                    }
                },
                label = { Text("Or paste HTTPS Image URL (optional)") },
                leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_image_url_input")
            )
        }

        // Title & Description
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = { Text("Pin Title *") },
                    placeholder = { Text("Give your idea a crisp headline") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_title_input")
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(800) },
                    label = { Text("Description") },
                    placeholder = { Text("Tell creators what inspired this post…") },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_description_input")
                )

                OutlinedTextField(
                    value = hashtagsRaw,
                    onValueChange = { hashtagsRaw = it.take(200) },
                    label = { Text("Hashtags") },
                    placeholder = { Text("#minimal #design #architecture") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_hashtags_input")
                )

                OutlinedTextField(
                    value = sourceLink,
                    onValueChange = { sourceLink = it.take(400) },
                    label = { Text("External Source Link (optional)") },
                    placeholder = { Text("https://yourportfolio.com") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_source_link_input")
                )
            }
        }

        // Category Selector (all 24 categories)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Select Category: $selectedCategory",
                    style = MaterialTheme.typography.titleSmall
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categories, key = { it.id }) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat.name,
                            onClick = { selectedCategory = cat.name },
                            label = { Text(cat.name) },
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.testTag("create_cat_${cat.slug}")
                        )
                    }
                }
            }
        }

        // Visibility & Download Permission Switches
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Private Pin", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Only visible on your personal profile",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isPrivate,
                            onCheckedChange = { isPrivate = it },
                            modifier = Modifier.testTag("create_private_switch")
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Allow Image Download", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Let viewers save this artwork to their device",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = downloadAllowed,
                            onCheckedChange = { downloadAllowed = it },
                            modifier = Modifier.testTag("create_download_switch")
                        )
                    }
                }
            }
        }

        // Publish Button
        item {
            Button(
                onClick = {
                    if (title.isNotBlank() && effectiveMediaRef.isNotBlank()) {
                        isPublishing = true
                        onPublishPin(
                            title.trim(),
                            description.trim(),
                            selectedCategory,
                            hashtagsRaw,
                            mediaType,
                            effectiveMediaRef,
                            videoUrl,
                            aspectRatio,
                            sourceLink.trim(),
                            if (isPrivate) "PRIVATE" else "PUBLIC",
                            downloadAllowed
                        ) { newPostId ->
                            isPublishing = false
                            title = ""
                            description = ""
                            hashtagsRaw = ""
                            sourceLink = ""
                            externalImageUrl = ""
                            mediaRef = ""
                            videoUrl = ""
                            mediaStatus = null
                            onPinPublishedOpen(newPostId)
                        }
                    }
                },
                enabled = !isPublishing && !isProcessingMedia && title.isNotBlank() && effectiveMediaRef.isNotBlank(),
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("publish_pin_button")
            ) {
                if (isPublishing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = "Publish Pin",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}
