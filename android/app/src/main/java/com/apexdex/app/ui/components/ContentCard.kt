package com.apexdex.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.apexdex.app.core.util.formatDistance
import com.apexdex.app.data.model.ContentCategory
import com.apexdex.app.data.model.ContentItem
import com.apexdex.app.ui.theme.ApexDexThemeTokens
import com.apexdex.app.ui.theme.TabularMetricStyle
import com.apexdex.app.ui.theme.TelemetryLabelStyle
import com.apexdex.app.ui.theme.TelemetryValueStyle
import java.util.Locale

@Composable
fun ContentCard(
    item: ContentItem,
    onContentClick: (Int) -> Unit,
    onAuthorClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    isOwnPost: Boolean = false,
    isLiked: Boolean = false,
    isBookmarked: Boolean = false,
    onLikeClick: (() -> Unit)? = null,
    onCommentClick: (() -> Unit)? = null,
    onBookmarkClick: (() -> Unit)? = null,
    onShareClick: (() -> Unit)? = null,
    onSendMessageClick: (() -> Unit)? = null,
    onEditClick: (() -> Unit)? = null,
    onDeleteClick: (() -> Unit)? = null,
    onCopiedFeedback: ((String) -> Unit)? = null
) {
    val colors = ApexDexThemeTokens.colors
    val context = LocalContext.current
    val hasMedia = item.allImageUrls.isNotEmpty() || !item.videoUrl.isNullOrBlank()
    val isVehiclePost = item.category == ContentCategory.CAR_SPOTTING ||
        item.category == ContentCategory.MOTO_SPOTTING
    var showOptionsSheet by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showOptionsSheet) {
        PostOptionsBottomSheet(
            item = item,
            isOwnPost = isOwnPost,
            onDismiss = { showOptionsSheet = false },
            onShareExternal = { onShareClick?.invoke() ?: launchNativeShare(context, item) },
            onCopyDetails = {
                copyContentDetailsToClipboard(context, item)
                onCopiedFeedback?.invoke("Detalhes copiados!")
            },
            onViewAuthor = { onAuthorClick(item.authorId) },
            onEditClick = onEditClick,
            onRequestDelete = if (onDeleteClick != null) {
                { showDeleteConfirm = true }
            } else {
                null
            }
        )
    }

    if (showDeleteConfirm && onDeleteClick != null) {
        DeletePostConfirmationDialog(
            postTitle = item.title,
            onConfirm = {
                showDeleteConfirm = false
                onDeleteClick()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .clickable { onContentClick(item.id) }
    ) {
        // 1. Cabeçalho compacto do autor + data + botão 3 pontinhos (...)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .clickable { onAuthorClick(item.authorId) }
            ) {
                InitialsAvatar(
                    username = item.authorUsername,
                    sizeDp = 32
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.authorUsername,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!item.locationName.isNullOrBlank()) {
                        Text(
                            text = item.locationName,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (item.captureMode.equals("LIVE", ignoreCase = true)) {
                    Box(
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .size(6.dp)
                            .background(colors.accentTelemetry, CircleShape)
                    )
                }
                val timestamp = formatShortDate(item.createdAt)
                if (timestamp.isNotEmpty()) {
                    Text(
                        text = timestamp,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                        maxLines = 1
                    )
                }
                IconButton(
                    onClick = { showOptionsSheet = true },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Mais opções",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // 2. Fotografia dominante 3:4 Edge-to-Edge (ou imagem padrão da categoria)
        if (hasMedia) {
            ContentMediaGallery(
                imageUrls = item.allImageUrls,
                videoUrl = item.videoUrl,
                aspectRatio = 3f / 4f,
                contentDescription = item.title,
                cornerRadius = 0.dp,
                categoryBadgeLabel = item.category.labelPt,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            DefaultCategoryPortraitImage(
                item = item,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // 3. Barra de interações IMEDIATAMENTE abaixo da fotografia
        //    Esquerda: Gosto, Comentar, Enviar (avião de papel)
        //    Direita: Média de Avaliação + Guardar (Bookmark à direita da classificação)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.clickable {
                        onLikeClick?.invoke() ?: onContentClick(item.id)
                    }
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Gostar",
                        tint = if (isLiked) colors.accentTelemetry else colors.textPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = item.likesCount.toString(),
                        style = TabularMetricStyle,
                        color = colors.textPrimary
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.clickable {
                        onCommentClick?.invoke() ?: onContentClick(item.id)
                    }
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ChatBubbleOutline,
                        contentDescription = "Comentar",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                    if (item.commentsCount > 0) {
                        Text(
                            text = item.commentsCount.toString(),
                            style = TabularMetricStyle,
                            color = colors.textSecondary
                        )
                    }
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Enviar por mensagem",
                    tint = colors.textPrimary,
                    modifier = Modifier
                        .size(21.dp)
                        .clickable {
                            onSendMessageClick?.invoke() ?: onContentClick(item.id)
                        }
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (item.ratingsCount > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = "Avaliação média",
                            tint = colors.accentTelemetry,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = String.format(Locale.US, "%.1f", item.avgRating),
                            style = TabularMetricStyle,
                            color = colors.textPrimary
                        )
                    }
                }

                Icon(
                    imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = "Guardar em lista",
                    tint = if (isBookmarked) MaterialTheme.colorScheme.primary else colors.textPrimary,
                    modifier = Modifier
                        .size(22.dp)
                        .clickable {
                            onBookmarkClick?.invoke() ?: onContentClick(item.id)
                        }
                )
            }
        }

        // 4. Legenda, Ficha Automóvel ou Telemetria Compacta (consistente nas 4 categorias)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
        ) {
            if (isVehiclePost) {
                val makeModel = listOfNotNull(
                    item.vehicleMake?.takeIf { it.isNotBlank() },
                    item.vehicleModel?.takeIf { it.isNotBlank() }
                ).joinToString(" ")

                if (makeModel.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = makeModel,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (item.vehicleYear != null) {
                                Text(
                                    text = item.vehicleYear.toString(),
                                    style = TabularMetricStyle,
                                    color = colors.textSecondary
                                )
                            }
                        }
                        if (item.rarity != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            RarityBadge(rarity = item.rarity)
                        }
                    }
                    if (!item.title.equals(makeModel, ignoreCase = true)) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (item.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!isVehiclePost && (item.distanceKm > 0.0 || item.avgSpeedKmh > 0.0 || item.maxGForce > 0.0)) {
                Spacer(modifier = Modifier.height(10.dp))
                CompactRouteTelemetryRow(item = item)
            }
        }

        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )
    }
}

@Composable
private fun DefaultCategoryPortraitImage(
    item: ContentItem,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(3f / 4f)
            .background(Color(0xFF111820))
    ) {
        Image(
            painter = painterResource(id = categoryDefaultDrawableRes(item.category)),
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp),
            shape = RoundedCornerShape(8.dp),
            color = Color(0xFF111820).copy(alpha = 0.72f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = categoryIconVector(item.category),
                    contentDescription = item.category.labelPt,
                    tint = Color.White,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = item.category.labelPt,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun CompactRouteTelemetryRow(
    item: ContentItem,
    modifier: Modifier = Modifier
) {
    val colors = ApexDexThemeTokens.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surfaceSecondary)
            .height(IntrinsicSize.Min)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TelemetrySpecCell(
            label = "DISTÂNCIA",
            value = if (item.distanceKm > 0.0) formatDistance(item.distanceKm) else "--",
            modifier = Modifier.weight(1f)
        )
        VerticalStripDivider(color = colors.borderSubtle)
        TelemetrySpecCell(
            label = "VEL. MÉDIA",
            value = if (item.avgSpeedKmh > 0.0) String.format(Locale.US, "%.0f km/h", item.avgSpeedKmh) else "--",
            modifier = Modifier.weight(1f)
        )
        VerticalStripDivider(color = colors.borderSubtle)
        TelemetrySpecCell(
            label = "PICO G",
            value = if (item.maxGForce > 0.0) String.format(Locale.US, "%.2f G", item.maxGForce) else "--",
            valueColor = if (item.maxGForce > 0.0) colors.accentTelemetry else colors.textPrimary,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun ContentTelemetrySpecsStrip(
    item: ContentItem,
    modifier: Modifier = Modifier
) {
    val colors = ApexDexThemeTokens.colors
    val isSpotting = item.category == ContentCategory.CAR_SPOTTING ||
        item.category == ContentCategory.MOTO_SPOTTING
    val hasRoadMetrics = item.distanceKm > 0.0 || item.avgSpeedKmh > 0.0 || item.maxGForce > 0.0
    val hasSpottingMetadata = !item.vehicleMake.isNullOrBlank() ||
        !item.vehicleModel.isNullOrBlank() ||
        item.vehicleYear != null ||
        item.rarity != null

    if (!isSpotting && !hasRoadMetrics) return
    if (isSpotting && !hasSpottingMetadata) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surfaceSecondary)
    ) {
        HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSpotting) {
                val makeModel = listOfNotNull(
                    item.vehicleMake?.takeIf { it.isNotBlank() },
                    item.vehicleModel?.takeIf { it.isNotBlank() }
                ).joinToString(" ").ifBlank { "--" }

                TelemetrySpecCell(
                    label = "MARCA / MODELO",
                    value = makeModel,
                    modifier = Modifier.weight(1.3f)
                )
                VerticalStripDivider(color = colors.borderSubtle)
                TelemetrySpecCell(
                    label = "ANO",
                    value = item.vehicleYear?.toString() ?: "--",
                    modifier = Modifier.weight(0.7f)
                )
                if (item.rarity != null) {
                    VerticalStripDivider(color = colors.borderSubtle)
                    TelemetrySpecCell(
                        label = "RARIDADE",
                        value = item.rarity.labelPt,
                        dotColor = rarityIndicatorColor(item.rarity, colors.isDark),
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                TelemetrySpecCell(
                    label = "DISTÂNCIA",
                    value = if (item.distanceKm > 0.0) formatDistance(item.distanceKm) else "--",
                    modifier = Modifier.weight(1f)
                )
                VerticalStripDivider(color = colors.borderSubtle)
                TelemetrySpecCell(
                    label = "VEL. MÉDIA",
                    value = if (item.avgSpeedKmh > 0.0) String.format(Locale.US, "%.1f km/h", item.avgSpeedKmh) else "--",
                    modifier = Modifier.weight(1f)
                )
                VerticalStripDivider(color = colors.borderSubtle)
                TelemetrySpecCell(
                    label = "PICO G",
                    value = if (item.maxGForce > 0.0) String.format(Locale.US, "%.2f G", item.maxGForce) else "--",
                    valueColor = if (item.maxGForce > 0.0) colors.accentTelemetry else colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
    }
}

@Composable
private fun TelemetrySpecCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color? = null,
    dotColor: Color? = null
) {
    val colors = ApexDexThemeTokens.colors
    Column(
        modifier = modifier.padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = TelemetryLabelStyle,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(dotColor, CircleShape)
                )
            }
            Text(
                text = value,
                style = TelemetryValueStyle,
                color = valueColor ?: colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun VerticalStripDivider(color: Color) {
    Box(
        modifier = Modifier
            .width(0.5.dp)
            .fillMaxHeight()
            .padding(vertical = 2.dp)
            .background(color)
    )
}

@Composable
fun InitialsAvatar(
    username: String,
    sizeDp: Int = 32,
    modifier: Modifier = Modifier
) {
    val colors = ApexDexThemeTokens.colors
    val initials = extractInitials(username)
    Surface(
        shape = CircleShape,
        color = colors.surfaceSecondary,
        border = BorderStroke(0.5.dp, colors.borderSubtle),
        modifier = modifier.size(sizeDp.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = initials,
                style = if (sizeDp >= 56) {
                    MaterialTheme.typography.headlineMedium
                } else if (sizeDp >= 44) {
                    MaterialTheme.typography.titleMedium
                } else {
                    MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                },
                color = colors.textPrimary
            )
        }
    }
}

internal fun extractInitials(rawUsername: String): String {
    val cleaned = rawUsername.trim().removePrefix("@")
    if (cleaned.isEmpty()) return "AD"
    val parts = cleaned.split('_', '-', '.', ' ').filter { it.isNotBlank() }
    return when {
        parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase()
        cleaned.length >= 2 -> cleaned.take(2).uppercase()
        else -> cleaned.uppercase()
    }
}

internal fun formatShortDate(isoTimestamp: String): String {
    if (isoTimestamp.length < 10) return ""
    val datePart = isoTimestamp.substring(0, 10)
    val parts = datePart.split('-')
    if (parts.size != 3) return ""
    val day = parts[2].toIntOrNull() ?: return ""
    val monthName = when (parts[1].toIntOrNull()) {
        1 -> "JAN"
        2 -> "FEV"
        3 -> "MAR"
        4 -> "ABR"
        5 -> "MAI"
        6 -> "JUN"
        7 -> "JUL"
        8 -> "AGO"
        9 -> "SET"
        10 -> "OUT"
        11 -> "NOV"
        12 -> "DEZ"
        else -> return ""
    }
    return String.format(Locale.US, "%02d %s", day, monthName)
}
