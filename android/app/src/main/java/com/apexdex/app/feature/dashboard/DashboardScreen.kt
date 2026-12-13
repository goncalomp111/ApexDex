package com.apexdex.app.feature.dashboard

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apexdex.app.core.util.formatDistance
import com.apexdex.app.data.model.ContentItem
import com.apexdex.app.data.model.UserProfile
import com.apexdex.app.data.model.VehicleRarity
import com.apexdex.app.ui.components.ContentCard
import com.apexdex.app.ui.components.EmptyOrErrorState
import com.apexdex.app.ui.components.ShareToUserBottomSheet
import com.apexdex.app.ui.components.rarityIndicatorColor
import com.apexdex.app.ui.theme.ApexDexThemeTokens
import com.apexdex.app.ui.theme.KpiValueStyle
import com.apexdex.app.ui.theme.StatusWarning
import com.apexdex.app.ui.theme.TabularMetricStyle
import java.util.Locale

@Composable
fun DashboardRoute(
    viewModel: DashboardViewModel,
    onBackClick: () -> Unit,
    onContentClick: (Int) -> Unit,
    onAuthorClick: (Int) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        viewModel.refresh()
    }
    DashboardScreen(
        state = state,
        onBackClick = onBackClick,
        onRefresh = viewModel::refresh,
        onOpenShareSheet = viewModel::openShareSheet,
        onCloseShareSheet = viewModel::closeShareSheet,
        onShareNoteChanged = viewModel::onShareNoteChanged,
        onSearchShareUsers = viewModel::searchShareUsers,
        onSendShareToUser = viewModel::sendShareToUser,
        onClearSnackbar = viewModel::clearSnackbar,
        onContentClick = onContentClick,
        onAuthorClick = onAuthorClick
    )
}

@Composable
fun DashboardScreen(
    state: DashboardUiState,
    onBackClick: () -> Unit,
    onRefresh: () -> Unit,
    onOpenShareSheet: (ContentItem) -> Unit = {},
    onCloseShareSheet: () -> Unit = {},
    onShareNoteChanged: (String) -> Unit = {},
    onSearchShareUsers: (String) -> Unit = {},
    onSendShareToUser: (UserProfile) -> Unit = {},
    onClearSnackbar: () -> Unit = {},
    onContentClick: (Int) -> Unit,
    onAuthorClick: (Int) -> Unit
) {
    val colors = ApexDexThemeTokens.colors
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onClearSnackbar()
        }
    }

    if (state.shareTargetItem != null) {
        ShareToUserBottomSheet(
            title = "Enviar por Mensagem",
            users = state.availableShareUsers,
            noteInput = state.shareNoteInput,
            onNoteChanged = onShareNoteChanged,
            onSearchUsers = onSearchShareUsers,
            onSelectUser = onSendShareToUser,
            onDismiss = onCloseShareSheet,
            isBusy = state.isShareBusy
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Editorial TopBar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .height(56.dp)
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Voltar",
                            tint = colors.textPrimary
                        )
                    }
                    Text(
                        text = "Dashboard Analítico",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                }
                IconButton(onClick = onRefresh) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Atualizar",
                        tint = colors.textPrimary
                    )
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)

            if (state.isLoading) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                if (state.fallbackNotice != null) {
                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, top = 12.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = colors.statusWarning.copy(alpha = 0.10f),
                            border = BorderStroke(1.dp, colors.statusWarning.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.WarningAmber,
                                    contentDescription = "Aviso",
                                    tint = colors.statusWarning,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = state.fallbackNotice,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textPrimary
                                )
                            }
                        }
                    }
                }

                // 1. Editorial KPI Metrics Band
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(top = 16.dp)
                    ) {
                        Text(
                            text = "RESUMO DE PERFORMANCE",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            KpiMetricCell(
                                label = "POSTS",
                                value = state.totalContents.toString(),
                                modifier = Modifier.weight(1f)
                            )
                            KpiMetricCell(
                                label = "VISTAS",
                                value = state.totalViews.toString(),
                                modifier = Modifier.weight(1f)
                            )
                            KpiMetricCell(
                                label = "COMENT.",
                                value = state.totalComments.toString(),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            KpiMetricCell(
                                label = "GOSTOS",
                                value = state.totalLikes.toString(),
                                highlightColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            KpiMetricCell(
                                label = "RATING",
                                value = String.format(Locale.US, "%.2f", state.avgRating),
                                highlightColor = StatusWarning,
                                showStarIcon = true,
                                modifier = Modifier.weight(1f)
                            )
                            KpiMetricCell(
                                label = "DISTÂNCIA",
                                value = formatDistance(state.totalDistanceKm),
                                highlightColor = colors.accentTelemetry,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 2. Ratings Histogram Block (0 to 5 stars)
                item {
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 16.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "RATINGS (0–5)",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                            Text(
                                text = "${state.totalRatings} avaliações",
                                style = TabularMetricStyle,
                                color = colors.textSecondary
                            )
                        }

                        val maxCount = (state.ratingHistogram.values.maxOrNull() ?: 0).coerceAtLeast(1)
                        val trackColor = colors.surfaceSecondary
                        for (star in 5 downTo 0) {
                            val count = state.ratingHistogram[star] ?: 0
                            val targetRatio = count.toFloat() / maxCount.toFloat()
                            val animatedRatio by animateFloatAsState(
                                targetValue = targetRatio,
                                animationSpec = tween(durationMillis = 450),
                                label = "histogram_$star"
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.width(36.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = star.toString(),
                                        style = TabularMetricStyle,
                                        color = colors.textPrimary
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = "$star estrelas",
                                        tint = StatusWarning,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                                Canvas(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(10.dp)
                                ) {
                                    val radius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                                    drawRoundRect(
                                        color = trackColor,
                                        size = size,
                                        cornerRadius = radius
                                    )
                                    if (animatedRatio > 0f) {
                                        drawRoundRect(
                                            color = StatusWarning,
                                            size = Size(size.width * animatedRatio, size.height),
                                            cornerRadius = radius
                                        )
                                    }
                                }
                                Text(
                                    text = count.toString(),
                                    style = TabularMetricStyle,
                                    color = colors.textSecondary,
                                    modifier = Modifier
                                        .width(34.dp)
                                        .padding(start = 8.dp)
                                )
                            }
                        }
                    }
                }

                // 3. Pokédex Rarity Progress Block
                item {
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 16.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "POKÉDEX POR RARIDADE",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                        val totalPokedex = state.pokedexByRarity.values.sum().coerceAtLeast(1)

                        VehicleRarity.entries.forEach { rarity ->
                            val count = state.pokedexByRarity[rarity] ?: 0
                            val ratio by animateFloatAsState(
                                targetValue = count.toFloat() / totalPokedex.toFloat(),
                                animationSpec = tween(durationMillis = 450),
                                label = "rarity_${rarity.name}"
                            )
                            val dotColor = rarityIndicatorColor(rarity, colors.isDark)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.width(92.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .background(dotColor, CircleShape)
                                    )
                                    Text(
                                        text = rarity.labelPt,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = colors.textPrimary,
                                        maxLines = 1
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(8.dp)
                                        .background(colors.surfaceSecondary, RoundedCornerShape(4.dp))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(ratio)
                                            .height(8.dp)
                                            .background(dotColor, RoundedCornerShape(4.dp))
                                    )
                                }
                                Text(
                                    text = count.toString(),
                                    style = TabularMetricStyle,
                                    color = colors.textPrimary,
                                    modifier = Modifier
                                        .width(32.dp)
                                        .padding(start = 8.dp)
                                )
                            }
                        }
                    }
                }

                // 4. Publication History Header
                item {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "HISTÓRICO DE PUBLICAÇÕES",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                        Text(
                            text = "${state.userContents.size}",
                            style = TabularMetricStyle,
                            color = colors.textSecondary
                        )
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                }

                if (state.userContents.isEmpty() && !state.isLoading) {
                    item {
                        EmptyOrErrorState(
                            title = "Ainda sem publicações",
                            subtitle = "Publica a tua primeira rota ou avistamento para ver métricas aqui."
                        )
                    }
                } else {
                    items(state.userContents, key = { it.id }) { item ->
                        Spacer(modifier = Modifier.height(8.dp))
                        ContentCard(
                            item = item,
                            onContentClick = onContentClick,
                            onAuthorClick = onAuthorClick,
                            onSendMessageClick = { onOpenShareSheet(item) }
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )
    }
}

@Composable
private fun KpiMetricCell(
    label: String,
    value: String,
    highlightColor: Color? = null,
    showStarIcon: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = ApexDexThemeTokens.colors
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = value,
                style = KpiValueStyle,
                color = highlightColor ?: colors.textPrimary,
                maxLines = 1
            )
            if (showStarIcon) {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = "Estrelas",
                    tint = highlightColor ?: StatusWarning,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
            maxLines = 1
        )
    }
}
