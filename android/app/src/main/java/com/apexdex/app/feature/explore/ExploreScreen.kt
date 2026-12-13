package com.apexdex.app.feature.explore

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.apexdex.app.core.device.LocalImageTargetSizePx
import com.apexdex.app.core.network.NetworkModule
import com.apexdex.app.data.model.ContentCategory
import com.apexdex.app.data.model.ContentItem
import com.apexdex.app.data.model.SortOption
import com.apexdex.app.data.model.UserProfile
import com.apexdex.app.data.model.VehicleRarity
import com.apexdex.app.ui.components.EmptyOrErrorState
import com.apexdex.app.ui.components.InitialsAvatar
import com.apexdex.app.ui.components.OfflineBanner
import com.apexdex.app.ui.components.categoryDefaultDrawableRes
import com.apexdex.app.ui.components.categoryIconVector
import com.apexdex.app.ui.theme.ApexDexThemeTokens
import com.apexdex.app.ui.theme.TabularMetricStyle
import java.util.Locale

@Composable
fun ExploreRoute(
    viewModel: ExploreViewModel,
    onContentClick: (Int) -> Unit,
    onUserClick: (Int) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ExploreScreen(
        state = state,
        onQueryChanged = viewModel::onQueryChanged,
        onTabSelected = viewModel::selectTab,
        onToggleCategory = viewModel::toggleCategory,
        onApplyAdvancedFilters = viewModel::applyAdvancedFilters,
        onClearAdvancedFilters = viewModel::clearAdvancedFilters,
        onSortSelected = viewModel::selectSortOption,
        onRefresh = viewModel::refreshAll,
        onContentClick = onContentClick,
        onUserClick = onUserClick
    )
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    state: ExploreUiState,
    onQueryChanged: (String) -> Unit,
    onTabSelected: (ExploreSearchTab) -> Unit,
    onToggleCategory: (ContentCategory?) -> Unit,
    onApplyAdvancedFilters: (ExploreAdvancedFilters) -> Unit = {},
    onClearAdvancedFilters: () -> Unit = {},
    onSortSelected: (SortOption) -> Unit,
    onRefresh: () -> Unit,
    onContentClick: (Int) -> Unit,
    onUserClick: (Int) -> Unit
) {
    val colors = ApexDexThemeTokens.colors
    val haptic = LocalHapticFeedback.current
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var advancedFilterSheetCategory by remember { mutableStateOf<ContentCategory?>(null) }

    if (advancedFilterSheetCategory != null) {
        ExploreAdvancedFilterSheet(
            initialCategory = advancedFilterSheetCategory!!,
            currentFilters = state.advancedFilters,
            onApply = { updated ->
                onApplyAdvancedFilters(updated)
                advancedFilterSheetCategory = null
            },
            onClear = {
                onClearAdvancedFilters()
                advancedFilterSheetCategory = null
            },
            onDismiss = { advancedFilterSheetCategory = null }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Barra de pesquisa bem visível no topo
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = onQueryChanged,
                placeholder = {
                    Text(
                        if (state.activeTab == ExploreSearchTab.CONTENTS) {
                            "Pesquisar rotas, carros, locais..."
                        } else {
                            "Pesquisar utilizadores..."
                        }
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Pesquisar",
                        tint = colors.textSecondary
                    )
                },
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChanged("") }) {
                            Icon(imageVector = Icons.Rounded.Clear, contentDescription = "Limpar")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (state.isLoading && (state.contents.isNotEmpty() || state.users.isNotEmpty())) {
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
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                ) {
                    if (state.isOffline || state.isLowBattery || state.degradedServices.isNotEmpty()) {
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                            OfflineBanner(
                                isOffline = state.isOffline,
                                isLowBattery = state.isLowBattery,
                                batteryPercent = state.batteryPercent,
                                degradedServices = state.degradedServices
                            )
                        }
                    }

                    // Separadores Conteúdos / Utilizadores + Ordenação Editorial
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            ExploreSearchTab.entries.forEach { tab ->
                                val selected = state.activeTab == tab
                                Column(
                                    modifier = Modifier
                                        .clickable { onTabSelected(tab) }
                                        .padding(top = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = tab.labelPt,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) colors.textPrimary else colors.textSecondary
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(56.dp)
                                            .height(2.dp)
                                            .background(
                                                if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                                            )
                                    )
                                }
                            }
                        }

                        if (state.activeTab == ExploreSearchTab.CONTENTS) {
                            Box {
                                Row(
                                    modifier = Modifier
                                        .clickable { sortMenuExpanded = true }
                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Sort,
                                        contentDescription = "Ordenar",
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = state.sortOption.labelPt,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textPrimary,
                                        maxLines = 1
                                    )
                                }
                                DropdownMenu(
                                    expanded = sortMenuExpanded,
                                    onDismissRequest = { sortMenuExpanded = false }
                                ) {
                                    listOf(
                                        SortOption.RECENT,
                                        SortOption.RATING,
                                        SortOption.INTERACTIONS,
                                        SortOption.VIEWS
                                    ).forEach { option ->
                                        DropdownMenuItem(
                                            text = { Text(option.labelPt) },
                                            onClick = {
                                                sortMenuExpanded = false
                                                onSortSelected(option)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                }
            }

            if (state.activeTab == ExploreSearchTab.CONTENTS) {
                // Linha única de filtros só-ícones com pressão longa (Long Press) + ícone Tune
                item(key = "explore_icon_filters") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ContentCategory.entries.forEach { cat ->
                                val selected = cat in state.selectedCategories
                                val hasAdvDot = state.advancedFilters.hasActiveFiltersFor(cat)
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primary else colors.surfaceSecondary,
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else colors.borderSubtle
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .combinedClickable(
                                            onClick = { onToggleCategory(cat) },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                advancedFilterSheetCategory = cat
                                            }
                                        )
                                ) {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        Icon(
                                            imageVector = categoryIconVector(cat),
                                            contentDescription = "${cat.labelPt} (pressão longa para filtros)",
                                            tint = if (selected) MaterialTheme.colorScheme.onPrimary else colors.textPrimary,
                                            modifier = Modifier
                                                .size(20.dp)
                                                .align(Alignment.Center)
                                        )
                                        if (hasAdvDot) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(5.dp)
                                                    .size(6.dp)
                                                    .background(colors.accentTelemetry, CircleShape)
                                            )
                                        }
                                    }
                                }
                            }

                            // Botão discreto de afinação (Tune) para abrir filtros avançados
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (state.advancedFilters.hasAnyActive) {
                                    colors.accentTelemetry.copy(alpha = 0.14f)
                                } else {
                                    colors.surfaceSecondary
                                },
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (state.advancedFilters.hasAnyActive) {
                                        colors.accentTelemetry.copy(alpha = 0.55f)
                                    } else {
                                        colors.borderSubtle
                                    }
                                ),
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        advancedFilterSheetCategory = state.selectedCategories.firstOrNull()
                                            ?: ContentCategory.ROAD_TRIP
                                    }
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    Icon(
                                        imageVector = Icons.Rounded.Tune,
                                        contentDescription = "Filtros avançados",
                                        tint = if (state.advancedFilters.hasAnyActive) {
                                            colors.accentTelemetry
                                        } else {
                                            colors.textPrimary
                                        },
                                        modifier = Modifier
                                            .size(19.dp)
                                            .align(Alignment.Center)
                                    )
                                    if (state.advancedFilters.hasAnyActive) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(5.dp)
                                                .size(6.dp)
                                                .background(colors.accentTelemetry, CircleShape)
                                        )
                                    }
                                }
                            }
                        }

                        if (state.advancedFilters.hasAnyActive) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 8.dp, top = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Filtros avançados ativos (${state.contents.size} resultados)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.accentTelemetry
                                )
                                TextButton(
                                    onClick = onClearAdvancedFilters,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "Limpar filtros",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(10.dp))
                }

                // Grelha Editorial de 2 Colunas com fotografias grandes 3:4
                if (state.isLoading && state.contents.isEmpty()) {
                    item(key = "magazine_skeleton_grid") {
                        ExploreMagazineSkeletonGrid()
                    }
                } else if (state.contents.isEmpty()) {
                    item {
                        EmptyOrErrorState(
                            title = "Nenhum conteúdo encontrado",
                            subtitle = "Experimenta outro termo ou limpa os filtros.",
                            actionLabel = if (state.advancedFilters.hasAnyActive) "Limpar filtros" else "Atualizar",
                            onActionClick = if (state.advancedFilters.hasAnyActive) onClearAdvancedFilters else onRefresh
                        )
                    }
                } else {
                    val rows = state.contents.chunked(2)
                    itemsIndexed(
                        items = rows,
                        key = { index, pair -> "mag_${index}_${pair.first().id}" }
                    ) { _, pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ExploreMagazineCard(
                                item = pair[0],
                                onClick = { onContentClick(pair[0].id) },
                                modifier = Modifier.weight(1f)
                            )
                            if (pair.size > 1) {
                                ExploreMagazineCard(
                                    item = pair[1],
                                    onClick = { onContentClick(pair[1].id) },
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            } else {
                if (state.users.isEmpty() && !state.isLoading) {
                    item {
                        EmptyOrErrorState(
                            title = "Nenhum utilizador encontrado",
                            subtitle = "Pesquisa por outro username ou biografia.",
                            actionLabel = "Atualizar",
                            onActionClick = onRefresh
                        )
                    }
                } else {
                    items(state.users, key = { "u_${it.id}" }) { user ->
                        UserSearchRow(
                            user = user,
                            onClick = { onUserClick(user.id) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ExploreAdvancedFilterSheet(
    initialCategory: ContentCategory,
    currentFilters: ExploreAdvancedFilters,
    onApply: (ExploreAdvancedFilters) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = ApexDexThemeTokens.colors
    var isVehicleMode by remember(initialCategory) {
        mutableStateOf(
            initialCategory == ContentCategory.CAR_SPOTTING ||
                initialCategory == ContentCategory.MOTO_SPOTTING
        )
    }
    var draft by remember(currentFilters) { mutableStateOf(currentFilters) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Filtros Avançados",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary
            )

            // Alternador contextual Rotas/Spots vs Carros/Motas
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (!isVehicleMode) MaterialTheme.colorScheme.primary else colors.surfaceSecondary,
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clickable { isVehicleMode = false }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Rotas / Spots",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (!isVehicleMode) MaterialTheme.colorScheme.onPrimary else colors.textPrimary
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isVehicleMode) MaterialTheme.colorScheme.primary else colors.surfaceSecondary,
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clickable { isVehicleMode = true }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Carros / Motas",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isVehicleMode) MaterialTheme.colorScheme.onPrimary else colors.textPrimary
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

            if (!isVehicleMode) {
                // Intervalo de Distância (km)
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Distância (km)", style = MaterialTheme.typography.labelMedium, color = colors.textPrimary)
                        val maxLabel = if (draft.maxDistanceKm >= 200f) "200+ km" else "${draft.maxDistanceKm.toInt()} km"
                        Text(
                            text = "${draft.minDistanceKm.toInt()} km – $maxLabel",
                            style = TabularMetricStyle,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    RangeSlider(
                        value = draft.minDistanceKm..draft.maxDistanceKm,
                        onValueChange = { range ->
                            draft = draft.copy(minDistanceKm = range.start, maxDistanceKm = range.endInclusive)
                        },
                        valueRange = 0f..200f
                    )
                }

                // Velocidade Média mínima
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Velocidade Média mínima", style = MaterialTheme.typography.labelMedium, color = colors.textPrimary)
                        Text(
                            text = "${draft.minAvgSpeedKmh.toInt()} km/h",
                            style = TabularMetricStyle,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = draft.minAvgSpeedKmh,
                        onValueChange = { draft = draft.copy(minAvgSpeedKmh = it) },
                        valueRange = 0f..150f
                    )
                }

                // Pico G mínimo
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Pico G mínimo", style = MaterialTheme.typography.labelMedium, color = colors.textPrimary)
                        Text(
                            text = String.format(Locale.US, "%.2f G", draft.minPeakG),
                            style = TabularMetricStyle,
                            color = colors.accentTelemetry
                        )
                    }
                    Slider(
                        value = draft.minPeakG,
                        onValueChange = { draft = draft.copy(minPeakG = it) },
                        valueRange = 0f..2.0f
                    )
                }

                // Classificação mínima (0–5)
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Classificação mínima", style = MaterialTheme.typography.labelMedium, color = colors.textPrimary)
                        Text(
                            text = String.format(Locale.US, "%.1f / 5", draft.routeMinRating),
                            style = TabularMetricStyle,
                            color = colors.accentTelemetry
                        )
                    }
                    Slider(
                        value = draft.routeMinRating,
                        onValueChange = { draft = draft.copy(routeMinRating = it) },
                        valueRange = 0f..5f,
                        steps = 9
                    )
                }

                // Tipo de Piso (classificações reais do acelerómetro: Suave, Moderado, Irregular)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("SUAVIDADE DO PISO", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RoadSurfaceFilter.entries.forEach { surface ->
                            val selected = draft.surfaceType == surface
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else colors.surfaceSecondary,
                                modifier = Modifier.clickable {
                                    val next = if (selected && surface != RoadSurfaceFilter.ALL) {
                                        RoadSurfaceFilter.ALL
                                    } else {
                                        surface
                                    }
                                    draft = draft.copy(surfaceType = next)
                                }
                            ) {
                                Text(
                                    text = surface.labelPt,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else colors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }

                // Pesquisa por Localização
                OutlinedTextField(
                    value = draft.locationQuery,
                    onValueChange = { draft = draft.copy(locationQuery = it) },
                    label = { Text("Localização (ex.: Serra da Estrela, Sintra)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                // Raridade (Carros / Motas)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("RARIDADE POKÉDEX", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VehicleRarity.entries.forEach { rarity ->
                            val selected = rarity in draft.selectedRarities
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else colors.surfaceSecondary,
                                modifier = Modifier.clickable {
                                    val next = if (selected) {
                                        draft.selectedRarities - rarity
                                    } else {
                                        draft.selectedRarities + rarity
                                    }
                                    draft = draft.copy(selectedRarities = next)
                                }
                            ) {
                                Text(
                                    text = rarity.labelPt,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else colors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }

                // Classificação mínima
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Classificação mínima", style = MaterialTheme.typography.labelMedium, color = colors.textPrimary)
                        Text(
                            text = String.format(Locale.US, "%.1f / 5", draft.vehicleMinRating),
                            style = TabularMetricStyle,
                            color = colors.accentTelemetry
                        )
                    }
                    Slider(
                        value = draft.vehicleMinRating,
                        onValueChange = { draft = draft.copy(vehicleMinRating = it) },
                        valueRange = 0f..5f,
                        steps = 9
                    )
                }

                // Ano mínimo
                OutlinedTextField(
                    value = draft.minYearText,
                    onValueChange = { input ->
                        draft = draft.copy(minYearText = input.filter { it.isDigit() }.take(4))
                    },
                    label = { Text("Ano mínimo (ex.: 2018)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onClear,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colors.borderSubtle),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                ) {
                    Text("Limpar", color = colors.textPrimary)
                }
                Button(
                    onClick = { onApply(draft) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                ) {
                    Text("Aplicar")
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ExploreMagazineCard(
    item: ContentItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ApexDexThemeTokens.colors
    val context = LocalContext.current
    val targetSizePx = LocalImageTargetSizePx.current
    val resolvedImageUrl = NetworkModule.resolveMediaUrl(item.imageUrl)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(3f / 4f)
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .background(Color(0xFF111820))
        ) {
            if (resolvedImageUrl != null) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(resolvedImageUrl)
                        .size(targetSizePx / 2)
                        .crossfade(true)
                        .build(),
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Image(
                    painter = painterResource(id = categoryDefaultDrawableRes(item.category)),
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Mini-indicador vetorial discreto da categoria no canto superior direito
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFF111820).copy(alpha = 0.72f)
            ) {
                Icon(
                    imageVector = categoryIconVector(item.category),
                    contentDescription = item.category.labelPt,
                    tint = Color.White,
                    modifier = Modifier
                        .padding(5.dp)
                        .size(14.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val subtitle = listOfNotNull(
                    item.authorUsername.takeIf { it.isNotBlank() },
                    item.locationName?.takeIf { it.isNotBlank() }
                ).joinToString(" · ")
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (item.ratingsCount > 0) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = "Rating",
                            tint = colors.accentTelemetry,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = String.format(Locale.US, "%.1f", item.avgRating),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExploreMagazineSkeletonGrid(
    modifier: Modifier = Modifier
) {
    val colors = ApexDexThemeTokens.colors
    val infiniteTransition = rememberInfiniteTransition(label = "explore_magazine_shimmer")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.90f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "explore_magazine_alpha"
    )
    val placeholderColor = colors.borderSubtle.copy(alpha = pulseAlpha)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                repeat(2) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(3f / 4f)
                                .background(placeholderColor)
                        )
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.85f)
                                    .height(12.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(placeholderColor)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.55f)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(placeholderColor)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UserSearchRow(
    user: UserProfile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ApexDexThemeTokens.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            InitialsAvatar(username = user.username, sizeDp = 42)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = user.username,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!user.fullName.isNullOrBlank()) {
                    Text(
                        text = user.fullName,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!user.bio.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = user.bio,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${user.followersCount}",
                    style = TabularMetricStyle,
                    color = colors.textPrimary
                )
                Text(
                    text = "SEGUIDORES",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    maxLines = 1
                )
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}
