package com.apexdex.app.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Rotate90DegreesCw
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.apexdex.app.core.hardware.MediaFitMode
import com.apexdex.app.ui.theme.TabularMetricStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private val FramingMidnightBackdrop = Color(0xFF111820)
private val FramingSurfaceElevated = Color(0xFF1A222D)
private val FramingBorder = Color(0xFF2D3947)
private val FramingTextPrimary = Color(0xFFF3F4F2)
private val FramingTextSecondary = Color(0xFFA0A8B3)

/**
 * Enquadrador interativo 3:4 para fotografias com suporte a pinch-to-zoom (1x..3.5x),
 * arrasto (pan), alternância Crop / Fit (com fundo Midnight #111820), rotação 90°
 * e linhas guia da regra dos terços.
 */
@Composable
fun PhotoFramingDialog(
    imagePath: String,
    isApplying: Boolean = false,
    onApply: (
        fitMode: MediaFitMode,
        scale: Float,
        offsetXFraction: Float,
        offsetYFraction: Float,
        rotationDegrees: Int
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var fitMode by remember(imagePath) { mutableStateOf(MediaFitMode.CROP) }
    var scale by remember(imagePath) { mutableFloatStateOf(1f) }
    var offset by remember(imagePath) { mutableStateOf(Offset.Zero) }
    var rotationDegrees by remember(imagePath) { mutableIntStateOf(0) }
    var frameSize by remember { mutableStateOf(IntSize.Zero) }
    var previewBitmap by remember(imagePath) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(imagePath, rotationDegrees) {
        previewBitmap = loadPreviewBitmap(imagePath, rotationDegrees)
    }

    Dialog(
        onDismissRequest = { if (!isApplying) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(FramingMidnightBackdrop)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Cabeçalho
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(onClick = { if (!isApplying) onDismiss() }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cancelar enquadramento",
                            tint = FramingTextPrimary
                        )
                    }
                    Text(
                        text = "Enquadrar 3:4",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = FramingTextPrimary
                    )
                }

                TextButton(
                    enabled = !isApplying,
                    onClick = {
                        fitMode = MediaFitMode.CROP
                        scale = 1f
                        offset = Offset.Zero
                        rotationDegrees = 0
                    }
                ) {
                    Text("Repor", color = FramingTextSecondary)
                }
            }

            // Moldura fixa 3:4 com gestos e regra dos terços
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(3f / 4f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(FramingMidnightBackdrop)
                        .border(1.dp, FramingTextPrimary.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                        .clipToBounds()
                        .onSizeChanged { frameSize = it }
                        .pointerInput(fitMode, frameSize) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val newScale = (scale * zoom).coerceIn(1f, 3.5f)
                                val maxOffsetX = (frameSize.width * (newScale - 1f) / 2f) +
                                    if (fitMode == MediaFitMode.CROP) frameSize.width * 0.35f else frameSize.width * 0.15f
                                val maxOffsetY = (frameSize.height * (newScale - 1f) / 2f) +
                                    if (fitMode == MediaFitMode.CROP) frameSize.height * 0.35f else frameSize.height * 0.15f
                                scale = newScale
                                offset = Offset(
                                    x = (offset.x + pan.x).coerceIn(-maxOffsetX, maxOffsetX),
                                    y = (offset.y + pan.y).coerceIn(-maxOffsetY, maxOffsetY)
                                )
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = previewBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = "Pré-visualização de enquadramento 3:4",
                            contentScale = if (fitMode == MediaFitMode.CROP) {
                                ContentScale.Crop
                            } else {
                                ContentScale.Fit
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = offset.x,
                                    translationY = offset.y
                                )
                        )
                    } else {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2.dp
                        )
                    }

                    RuleOfThirdsGridOverlay(modifier = Modifier.fillMaxSize())
                }
            }

            // Controlos na base
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pinça para zoom · Arrasta para posicionar",
                        style = MaterialTheme.typography.labelSmall,
                        color = FramingTextSecondary
                    )
                    Text(
                        text = String.format(Locale.US, "%.1fx", scale),
                        style = TabularMetricStyle,
                        color = FramingTextPrimary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FramingModeButton(
                        label = "Preencher 3:4",
                        icon = Icons.Rounded.Crop,
                        selected = fitMode == MediaFitMode.CROP,
                        onClick = {
                            fitMode = MediaFitMode.CROP
                            offset = Offset.Zero
                        },
                        modifier = Modifier.weight(1f)
                    )
                    FramingModeButton(
                        label = "Ajustar inteiro",
                        icon = Icons.Rounded.FitScreen,
                        selected = fitMode == MediaFitMode.FIT,
                        onClick = {
                            fitMode = MediaFitMode.FIT
                            scale = 1f
                            offset = Offset.Zero
                        },
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = FramingSurfaceElevated,
                        border = BorderStroke(1.dp, FramingBorder),
                        modifier = Modifier
                            .height(42.dp)
                            .width(46.dp)
                            .clickable(enabled = !isApplying) {
                                rotationDegrees = (rotationDegrees + 90) % 360
                                offset = Offset.Zero
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Rotate90DegreesCw,
                                contentDescription = "Rodar 90 graus",
                                tint = FramingTextPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                Button(
                    enabled = !isApplying && previewBitmap != null,
                    onClick = {
                        val width = frameSize.width.coerceAtLeast(1).toFloat()
                        val height = frameSize.height.coerceAtLeast(1).toFloat()
                        onApply(
                            fitMode,
                            scale,
                            offset.x / width,
                            offset.y / height,
                            rotationDegrees
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    if (isApplying) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("A guardar recorte...")
                    } else {
                        Text("Aplicar Enquadramento")
                    }
                }
            }
        }
    }
}

/**
 * Enquadrador 3:4 para vídeos com pré-visualização em loop silencioso e escolha entre
 * Preencher quadro 3:4 (Crop) ou Vídeo inteiro (Fit).
 */
@Composable
fun VideoFramingDialog(
    videoPath: String,
    initialFitMode: MediaFitMode,
    onApply: (MediaFitMode) -> Unit,
    onDismiss: () -> Unit
) {
    val cleanPath = remember(videoPath) { videoPath.substringBefore("#") }
    var fitMode by remember(videoPath, initialFitMode) { mutableStateOf(initialFitMode) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var videoSize by remember(cleanPath) { mutableStateOf(0 to 0) }

    val cropScale = remember(fitMode, containerSize, videoSize) {
        computeVideoCropMultiplier(
            fitMode = fitMode,
            containerWidth = containerSize.width,
            containerHeight = containerSize.height,
            videoWidth = videoSize.first,
            videoHeight = videoSize.second
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(FramingMidnightBackdrop)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cancelar",
                            tint = FramingTextPrimary
                        )
                    }
                    Text(
                        text = "Enquadrar Vídeo 3:4",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = FramingTextPrimary
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.AspectRatio,
                    contentDescription = "Proporção 3:4",
                    tint = FramingTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(3f / 4f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(FramingMidnightBackdrop)
                        .border(1.dp, FramingTextPrimary.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                        .clipToBounds()
                        .onSizeChanged { containerSize = it },
                    contentAlignment = Alignment.Center
                ) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                val uri = if (cleanPath.startsWith("http") || cleanPath.startsWith("content://")) {
                                    Uri.parse(cleanPath)
                                } else {
                                    Uri.fromFile(File(cleanPath))
                                }
                                setVideoURI(uri)
                                setOnPreparedListener { mp ->
                                    mp.isLooping = true
                                    mp.setVolume(0f, 0f)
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

                    if (fitMode == MediaFitMode.CROP) {
                        RuleOfThirdsGridOverlay(modifier = Modifier.fillMaxSize())
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "O modo escolhido será aplicado no Feed e no detalhe da publicação.",
                    style = MaterialTheme.typography.labelSmall,
                    color = FramingTextSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FramingModeButton(
                        label = "Preencher 3:4",
                        icon = Icons.Rounded.Crop,
                        selected = fitMode == MediaFitMode.CROP,
                        onClick = { fitMode = MediaFitMode.CROP },
                        modifier = Modifier.weight(1f)
                    )
                    FramingModeButton(
                        label = "Vídeo inteiro",
                        icon = Icons.Rounded.FitScreen,
                        selected = fitMode == MediaFitMode.FIT,
                        onClick = { fitMode = MediaFitMode.FIT },
                        modifier = Modifier.weight(1f)
                    )
                }

                Button(
                    onClick = { onApply(fitMode) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Aplicar Enquadramento")
                }
            }
        }
    }
}

@Composable
private fun FramingModeButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else FramingSurfaceElevated,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else FramingBorder
        ),
        modifier = modifier
            .height(42.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else FramingTextPrimary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else FramingTextPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RuleOfThirdsGridOverlay(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val lineColor = Color.White.copy(alpha = 0.28f)
        val stroke = 1.dp.toPx()
        val thirdW = size.width / 3f
        val thirdH = size.height / 3f

        drawLine(lineColor, Offset(thirdW, 0f), Offset(thirdW, size.height), stroke)
        drawLine(lineColor, Offset(thirdW * 2f, 0f), Offset(thirdW * 2f, size.height), stroke)
        drawLine(lineColor, Offset(0f, thirdH), Offset(size.width, thirdH), stroke)
        drawLine(lineColor, Offset(0f, thirdH * 2f), Offset(size.width, thirdH * 2f), stroke)
    }
}

internal fun computeVideoCropMultiplier(
    fitMode: MediaFitMode,
    containerWidth: Int,
    containerHeight: Int,
    videoWidth: Int,
    videoHeight: Int
): Float {
    if (fitMode != MediaFitMode.CROP) return 1f
    if (containerWidth <= 0 || containerHeight <= 0 || videoWidth <= 0 || videoHeight <= 0) return 1f
    val cW = containerWidth.toFloat()
    val cH = containerHeight.toFloat()
    val vW = videoWidth.toFloat()
    val vH = videoHeight.toFloat()
    val fitScale = minOf(cW / vW, cH / vH)
    val cropScale = maxOf(cW / vW, cH / vH)
    if (fitScale <= 0f) return 1f
    return (cropScale / fitScale).coerceIn(1f, 3.5f)
}

private suspend fun loadPreviewBitmap(
    imagePath: String,
    rotationDegrees: Int
): ImageBitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val file = File(imagePath)
        if (!file.exists()) return@runCatching null

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(imagePath, bounds)
        val maxSide = 1440
        var sample = 1
        while (bounds.outWidth / sample > maxSide * 2 || bounds.outHeight / sample > maxSide * 2) {
            sample *= 2
        }
        val decoded = BitmapFactory.decodeFile(
            imagePath,
            BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: return@runCatching null

        val normalizedRot = ((rotationDegrees % 360) + 360) % 360
        val finalBitmap: Bitmap = if (normalizedRot != 0) {
            val matrix = Matrix().apply { postRotate(normalizedRot.toFloat()) }
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }
        finalBitmap.asImageBitmap()
    }.getOrNull()
}
