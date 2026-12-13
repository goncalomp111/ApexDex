package com.apexdex.app.ui.components

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.apexdex.app.core.device.LocalImageTargetSizePx
import com.apexdex.app.core.hardware.MediaFitMode
import com.apexdex.app.core.network.NetworkModule
import com.apexdex.app.ui.theme.TabularMetricStyle
import java.io.File

private sealed interface MediaSlide {
    data class Photo(val resolvedUrl: String) : MediaSlide
    data class Video(val resolvedUrl: String) : MediaSlide
}

@Composable
fun ContentMediaGallery(
    imageUrls: List<String>,
    videoUrl: String?,
    aspectRatio: Float,
    contentDescription: String,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 0.dp,
    categoryBadgeLabel: String? = null
) {
    val slides = remember(imageUrls, videoUrl) {
        buildList {
            imageUrls.mapNotNull { NetworkModule.resolveMediaUrl(it) }
                .distinct()
                .forEach { add(MediaSlide.Photo(it)) }
            NetworkModule.resolveMediaUrl(videoUrl)?.let { add(MediaSlide.Video(it)) }
        }
    }
    if (slides.isEmpty()) return

    val targetSizePx = LocalImageTargetSizePx.current
    val context = LocalContext.current
    val clipShape = RoundedCornerShape(cornerRadius)

    if (slides.size == 1) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .aspectRatio(aspectRatio)
                .clip(clipShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            when (val only = slides.first()) {
                is MediaSlide.Photo -> {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(only.resolvedUrl)
                            .size(targetSizePx)
                            .crossfade(true)
                            .build(),
                        contentDescription = contentDescription,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                is MediaSlide.Video -> {
                    InlineVideoPlayerBox(
                        videoUrl = only.resolvedUrl,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            if (!categoryBadgeLabel.isNullOrBlank()) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF111820).copy(alpha = 0.72f)
                ) {
                    Text(
                        text = categoryBadgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
        return
    }

    val pagerState = rememberPagerState(pageCount = { slides.size })

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio)
            .clip(clipShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            when (val slide = slides[page]) {
                is MediaSlide.Photo -> {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(slide.resolvedUrl)
                            .size(targetSizePx)
                            .crossfade(true)
                            .build(),
                        contentDescription = "$contentDescription (${page + 1}/${slides.size})",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                is MediaSlide.Video -> {
                    InlineVideoPlayerBox(
                        videoUrl = slide.resolvedUrl,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        if (!categoryBadgeLabel.isNullOrBlank()) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFF111820).copy(alpha = 0.72f)
            ) {
                Text(
                    text = categoryBadgeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        // Contador discreto no canto superior direito (ex.: 1/3)
        Surface(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp),
            shape = RoundedCornerShape(8.dp),
            color = Color(0xFF111820).copy(alpha = 0.72f)
        ) {
            Text(
                text = "${pagerState.currentPage + 1}/${slides.size}",
                style = TabularMetricStyle.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }

        // Indicador minimalista de pontos em baixo
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 10.dp)
                .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(slides.size) { index ->
                val active = pagerState.currentPage == index
                Box(
                    modifier = Modifier
                        .size(if (active) 7.dp else 5.dp)
                        .background(
                            color = if (active) Color.White else Color.White.copy(alpha = 0.45f),
                            shape = CircleShape
                        )
                )
            }
        }
    }
}

@Composable
private fun InlineVideoPlayerBox(
    videoUrl: String,
    modifier: Modifier = Modifier
) {
    val fitMode = remember(videoUrl) { MediaFitMode.fromUrlFragment(videoUrl) }
    val cleanVideoUrl = remember(videoUrl) { videoUrl.substringBefore("#") }
    var isPlaying by remember(cleanVideoUrl) { mutableStateOf(false) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var videoSize by remember(cleanVideoUrl) { mutableStateOf(0 to 0) }

    val cropScale = remember(fitMode, containerSize, videoSize) {
        computeVideoCropMultiplier(
            fitMode = fitMode,
            containerWidth = containerSize.width,
            containerHeight = containerSize.height,
            videoWidth = videoSize.first,
            videoHeight = videoSize.second
        )
    }

    Box(
        modifier = modifier
            .background(Color(0xFF111820))
            .clipToBounds()
            .onSizeChanged { containerSize = it },
        contentAlignment = Alignment.Center
    ) {
        if (isPlaying) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        val controller = MediaController(ctx)
                        controller.setAnchorView(this)
                        setMediaController(controller)
                        val uri = if (cleanVideoUrl.startsWith("http") || cleanVideoUrl.startsWith("content://")) {
                            Uri.parse(cleanVideoUrl)
                        } else {
                            Uri.fromFile(File(cleanVideoUrl))
                        }
                        setVideoURI(uri)
                        setOnPreparedListener { mp ->
                            mp.isLooping = true
                            videoSize = mp.videoWidth to mp.videoHeight
                            mp.setOnVideoSizeChangedListener { _, w, h ->
                                if (w > 0 && h > 0) videoSize = w to h
                            }
                            start()
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = cropScale,
                        scaleY = cropScale
                    )
            )
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { isPlaying = true }
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(Color.White.copy(alpha = 0.16f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Reproduzir vídeo",
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Tocar para reproduzir · ${fitMode.labelPt}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }
            }
        }
    }
}
