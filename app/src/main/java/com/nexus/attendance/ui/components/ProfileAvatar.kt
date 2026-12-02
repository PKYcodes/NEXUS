package com.nexus.attendance.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.nexus.attendance.ui.theme.NexusCyan
import com.nexus.attendance.ui.theme.NexusDeepNavy
import com.nexus.attendance.ui.theme.NexusTheme
import com.nexus.attendance.ui.theme.NexusViolet

/**
 * Circular profile avatar that loads the user's Google DP image via Coil when available,
 * and falls back smoothly to the Aurora gradient initials badge when offline or unset.
 */
@Composable
fun ProfileAvatar(
    photoUrl: String,
    initials: String,
    size: Dp = 48.dp,
    initialsStyle: TextStyle = MaterialTheme.typography.titleMedium,
    modifier: Modifier = Modifier
) {
    val glass = NexusTheme.glass
    val borderBrush = Brush.linearGradient(listOf(NexusCyan, NexusViolet))

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(NexusCyan, NexusViolet)))
            .border(1.5.dp, borderBrush, CircleShape)
    ) {
        if (photoUrl.isNotBlank()) {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(photoUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = "Profile Photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = {
                    InitialsFallback(initials = initials, style = initialsStyle)
                },
                error = {
                    InitialsFallback(initials = initials, style = initialsStyle)
                }
            )
        } else {
            InitialsFallback(initials = initials, style = initialsStyle)
        }
    }
}

@Composable
private fun InitialsFallback(initials: String, style: TextStyle) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(NexusCyan, NexusViolet)))
    ) {
        Text(
            text = initials,
            style = style,
            fontWeight = FontWeight.Bold,
            color = NexusDeepNavy
        )
    }
}
