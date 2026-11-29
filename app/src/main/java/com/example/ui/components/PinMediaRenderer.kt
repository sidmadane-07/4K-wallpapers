package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.MediaHelper

@Composable
fun PinMediaVisual(
    mediaRef: String,
    title: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    isVideo: Boolean = false
) {
    Box(modifier = modifier) {
        val drawableRes = remember(mediaRef) { MediaHelper.resolveDrawableResId(mediaRef) }
        val decodedBitmap = remember(mediaRef) {
            if (mediaRef.startsWith("data:image/")) MediaHelper.decodeDataUriBitmap(mediaRef) else null
        }

        when {
            drawableRes != null -> {
                Image(
                    painter = painterResource(id = drawableRes),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            decodedBitmap != null -> {
                Image(
                    bitmap = decodedBitmap.asImageBitmap(),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            mediaRef.startsWith("art:") -> {
                EditorialArtCard(artKey = mediaRef, title = title, modifier = Modifier.fillMaxSize())
            }
            mediaRef.startsWith("http://") || mediaRef.startsWith("https://") || mediaRef.startsWith("content://") -> {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(mediaRef)
                        .crossfade(true)
                        .build(),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
            }
            else -> {
                EditorialArtCard(artKey = "art:poster_crimson", title = title, modifier = Modifier.fillMaxSize())
            }
        }

        if (isVideo) {
            Surface(
                color = Color.Black.copy(alpha = 0.65f),
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Video pin",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorialArtCard(
    artKey: String,
    title: String,
    modifier: Modifier = Modifier
) {
    when (artKey) {
        "art:quote_create" -> {
            Box(
                modifier = modifier
                    .background(Color(0xFF111113))
                    .padding(18.dp)
            ) {
                Column(modifier = Modifier.align(Alignment.CenterStart)) {
                    Text(
                        text = "01 / STUDIO",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp),
                        color = Color(0xFFE60023)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "CREATE\nTHINGS WORTH\nREMEMBERING.",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            lineHeight = 28.sp
                        ),
                        color = Color.White
                    )
                }
            }
        }
        "art:wallpaper_eclipse" -> {
            Box(
                modifier = modifier.background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF0A0A0D), Color(0xFF1B0910), Color(0xFF8C0018))
                    )
                )
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFE60023), Color(0xFF140509), Color.Transparent),
                            center = Offset(size.width * 0.5f, size.height * 0.45f),
                            radius = size.minDimension * 0.48f
                        ),
                        radius = size.minDimension * 0.46f,
                        center = Offset(size.width * 0.5f, size.height * 0.45f)
                    )
                    drawCircle(
                        color = Color(0xFF0B0B0E),
                        radius = size.minDimension * 0.34f,
                        center = Offset(size.width * 0.5f, size.height * 0.47f)
                    )
                }
            }
        }
        "art:ai_ribbon" -> {
            Box(
                modifier = modifier.background(
                    Brush.linearGradient(
                        listOf(Color(0xFF17171C), Color(0xFF3E0B1A), Color(0xFFE60023))
                    )
                )
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.14f),
                        radius = size.minDimension * 0.52f,
                        center = Offset(size.width * 0.8f, size.height * 0.25f)
                    )
                    drawCircle(
                        color = Color(0xFFFF6B81).copy(alpha = 0.32f),
                        radius = size.minDimension * 0.38f,
                        center = Offset(size.width * 0.25f, size.height * 0.72f)
                    )
                }
                Text(
                    text = "STUDY #09",
                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 2.sp),
                    color = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp)
                )
            }
        }
        "art:tech_grid" -> {
            Box(
                modifier = modifier
                    .background(Brush.linearGradient(listOf(Color(0xFF121418), Color(0xFF232730))))
                    .padding(16.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val step = size.width / 5f
                    for (i in 1..4) {
                        drawLine(
                            color = Color.White.copy(alpha = 0.08f),
                            start = Offset(step * i, 0f),
                            end = Offset(step * i, size.height),
                            strokeWidth = 1.5f
                        )
                    }
                    drawCircle(
                        color = Color(0xFFE60023),
                        radius = 16f,
                        center = Offset(size.width * 0.78f, size.height * 0.22f)
                    )
                }
                Text(
                    text = "MINIMAL\nDESK GRID",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    modifier = Modifier.align(Alignment.BottomStart)
                )
            }
        }
        "art:brand_playbook" -> {
            Box(
                modifier = modifier
                    .background(Brush.linearGradient(listOf(Color(0xFFF6F1EB), Color(0xFFE9DED4))))
                    .padding(16.dp)
            ) {
                Column(modifier = Modifier.align(Alignment.BottomStart)) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .background(Color(0xFFE60023), CircleShape)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "BRAND\nIDENTITY\nPLAYBOOK",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF111111)
                    )
                }
            }
        }
        else -> {
            Box(
                modifier = modifier
                    .background(Brush.linearGradient(listOf(Color(0xFF18181B), Color(0xFFE60023))))
                    .padding(14.dp),
                contentAlignment = Alignment.BottomStart
            ) {
                Text(
                    text = title.ifBlank { "Pinspiration" },
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun CreatorAvatar(
    avatarRef: String,
    name: String,
    sizeDp: Int = 28,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier.size(sizeDp.dp)
    ) {
        if (avatarRef.isNotBlank()) {
            PinMediaVisual(
                mediaRef = avatarRef,
                title = name,
                contentDescription = "$name avatar",
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.primary)
            ) {
                Text(
                    text = name.firstOrNull()?.uppercase() ?: "P",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}
