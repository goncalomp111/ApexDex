package com.apexdex.app.feature.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apexdex.app.data.model.ContentCategory
import com.apexdex.app.data.model.ContentItem
import com.apexdex.app.data.model.GarageCollection
import com.apexdex.app.data.model.SortOption
import com.apexdex.app.data.model.UserProfile
import com.apexdex.app.ui.components.CategoryFilterRow
import com.apexdex.app.ui.components.ContentCard
import com.apexdex.app.ui.components.EmptyOrErrorState
import com.apexdex.app.ui.components.InitialsAvatar
import com.apexdex.app.ui.components.OfflineBanner
import com.apexdex.app.ui.components.ShareToUserBottomSheet
import com.apexdex.app.ui.components.SkeletonPostPlaceholder
import com.apexdex.app.ui.theme.ApexDexThemeTokens

@Composable
fun FeedRoute(
    viewModel: FeedViewModel,
    onContentClick: (Int) -> Unit,
    onAuthorClick: (Int) -> Unit,
    onOpenAuth: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenMessages: () -> Unit = {},
    onOpenExplore: () -> Unit = {},
    onEditContent: (Int) -> Unit = {},
    reTapTick: Int = 0
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    FeedScreen(
        state = state,
        reTapTick = reTapTick,
        onRefresh = viewModel::refresh,
        onSyncPendingNow = { viewModel.syncPendingUploadsNow(silent = false) },
        onTabSelected = viewModel::selectTab,
        onToggleCategory = viewModel::toggleCategory,
        onSortSelected = viewModel::selectSortOption,
        onDismissGuestPrompt = viewModel::dismissGuestPrompt,
        onContentClick = onContentClick,
        onAuthorClick = onAuthorClick,
        onOpenAuth = onOpenAuth,
        onOpenNotifications = onOpenNotifications,
        onOpenMessages = onOpenMessages,
        onOpenExplore = onOpenExplore,
        onEditContent = onEditContent,
        onDeleteContent = viewModel::deleteContent,
        onShowFeedback = viewModel::showFeedback,
        onToggleLike = viewModel::toggleLike,
        onOpenCommentsSheet = viewModel::openCommentsSheet,
        onCloseCommentsSheet = viewModel::closeCommentsSheet,
        onCommentInputChanged = viewModel::onCommentInputChanged,
        onSubmitComment = viewModel::submitComment,
        onOpenBookmarkSheet = viewModel::openBookmarkSheet,
        onCloseBookmarkSheet = viewModel::closeBookmarkSheet,
        onToggleItemInCollection = viewModel::toggleItemInCollection,
        onNewCollectionNameChanged = viewModel::onNewCollectionNameChanged,
        onCreateCollectionAndAdd = viewModel::createCollectionAndAdd,
        onOpenShareSheet = viewModel::openShareSheet,
        onCloseShareSheet = viewModel::closeShareSheet,
        onShareNoteChanged = viewModel::onShareNoteChanged,
        onSearchShareUsers = viewModel::searchShareUsers,
        onSendShareToUser = viewModel::sendShareToUser,
        onClearSnackbar = viewModel::clearSnackbar
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    state: FeedUiState,
    reTapTick: Int = 0,
    onRefresh: () -> Unit,
    onSyncPendingNow: () -> Unit = {},
    onTabSelected: (FeedTabMode) -> Unit,
    onToggleCategory: (ContentCategory?) -> Unit,
    onSortSelected: (SortOption) -> Unit,
    onDismissGuestPrompt: () -> Unit,
    onContentClick: (Int) -> Unit,
    onAuthorClick: (Int) -> Unit,
    onOpenAuth: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenMessages: () -> Unit = {},
    onOpenExplore: () -> Unit = {},
    onEditContent: (Int) -> Unit = {},
    onDeleteContent: (Int) -> Unit = {},
    onShowFeedback: (String) -> Unit = {},
    onToggleLike: (ContentItem) -> Unit = {},
    onOpenCommentsSheet: (ContentItem) -> Unit = {},
    onCloseCommentsSheet: () -> Unit = {},
    onCommentInputChanged: (String) -> Unit = {},
    onSubmitComment: () -> Unit = {},
    onOpenBookmarkSheet: (ContentItem) -> Unit = {},
    onCloseBookmarkSheet: () -> Unit = {},
    onToggleItemInCollection: (GarageCollection) -> Unit = {},
    onNewCollectionNameChanged: (String) -> Unit = {},
    onCreateCollectionAndAdd: () -> Unit = {},
    onOpenShareSheet: (ContentItem) -> Unit = {},
    onCloseShareSheet: () -> Unit = {},
    onShareNoteChanged: (String) -> Unit = {},
    onSearchShareUsers: (String) -> Unit = {},
    onSendShareToUser: (UserProfile) -> Unit = {},
    onClearSnackbar: () -> Unit = {}
) {
    val colors = ApexDexThemeTokens.colors
    var sortMenuExpanded by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()

    LaunchedEffect(reTapTick) {
        if (reTapTick > 0) {
            if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
                listState.animateScrollToItem(0)
            } else {
                onRefresh()
            }
        }
    }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onClearSnackbar()
        }
    }

    // Aviso de Visitante sempre visível na base do ecrã, independentemente da posição de scroll
    LaunchedEffect(state.guestPromptMessage) {
        val msg = state.guestPromptMessage
        if (!msg.isNullOrBlank()) {
            val result = snackbarHostState.showSnackbar(
                message = msg,
                actionLabel = "Entrar",
                withDismissAction = true,
                duration = SnackbarDuration.Short
            )
            onDismissGuestPrompt()
            if (result == SnackbarResult.ActionPerformed) {
                onOpenAuth()
            }
        }
    }

    if (state.shareTargetItem != null) {
        ShareToUserBottomSheet(
            title = "Enviar por Mensagem",
            users = state.availableUsers,
            noteInput = state.shareNoteInput,
            onNoteChanged = onShareNoteChanged,
            onSearchUsers = onSearchShareUsers,
            onSelectUser = onSendShareToUser,
            onDismiss = onCloseShareSheet,
            isBusy = state.isShareBusy
        )
    }

    if (state.commentsTargetItem != null) {
        ModalBottomSheet(
            onDismissRequest = onCloseCommentsSheet,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Comentários (${state.commentsList.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

                if (state.isLoadingComments) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                    )
                } else if (state.commentsList.isEmpty()) {
                    Text(
                        text = "Ainda sem comentários.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                    ) {
                        items(state.commentsList, key = { "fc_${it.id}" }) { comment ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                InitialsAvatar(username = comment.username, sizeDp = 28)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = comment.username,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.textPrimary
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = comment.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textPrimary
                                    )
                                }
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                if (state.isGuest) {
                    TextButton(
                        onClick = {
                            onCloseCommentsSheet()
                            onOpenAuth()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Iniciar sessão para comentar")
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = state.commentInput,
                            onValueChange = onCommentInputChanged,
                            placeholder = { Text("Escreve um comentário...") },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onSubmitComment,
                            enabled = !state.isSubmittingComment && state.commentInput.isNotBlank()
                        ) {
                            if (state.isSubmittingComment) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Enviar comentário",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
            }
        }
    }

    val bookmarkTarget = state.bookmarkTargetItem
    if (bookmarkTarget != null) {
        ModalBottomSheet(
            onDismissRequest = onCloseBookmarkSheet,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Guardar em Lista",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

                if (state.userCollections.isEmpty()) {
                    Text(
                        text = "Sem listas criadas. Cria uma abaixo.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                    ) {
                        items(state.userCollections, key = { "fb_${it.id}" }) { col ->
                            val isSaved = bookmarkTarget.id in col.contentIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !state.isCollectionBusy) {
                                        onToggleItemInCollection(col)
                                    }
                                    .padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = col.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${col.itemsCount} item(s)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary
                                    )
                                }
                                Icon(
                                    imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    contentDescription = if (isSaved) "Guardado" else "Guardar",
                                    tint = if (isSaved) MaterialTheme.colorScheme.primary else colors.textSecondary
                                )
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = state.newCollectionName,
                        onValueChange = onNewCollectionNameChanged,
                        placeholder = { Text("Nova lista...") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = onCreateCollectionAndAdd,
                        enabled = !state.isCollectionBusy && state.newCollectionName.trim().length >= 2,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text("Criar")
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // TopBar minimalista (superfície editorial branca sobre Porcelain)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .height(52.dp)
                    .padding(start = 16.dp, end = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ApexDex",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.5.sp
                    ),
                    color = colors.textPrimary
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            if (state.isGuest) onOpenAuth() else onOpenNotifications()
                        }
                    ) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            Icon(
                                imageVector = Icons.Outlined.NotificationsNone,
                                contentDescription = "Notificações",
                                tint = colors.textPrimary,
                                modifier = Modifier.size(23.dp)
                            )
                            if (!state.isGuest && state.unreadNotificationsCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .offset(x = 1.dp, y = (-1).dp)
                                        .size(8.dp)
                                        .background(colors.accentTelemetry, CircleShape)
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = {
                            if (state.isGuest) onOpenAuth() else onOpenMessages()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MailOutline,
                            contentDescription = "Mensagens",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

            if (state.isRefreshing && state.items.isNotEmpty()) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                )
            }

            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize()
            ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                // Linha fina discreta de pendentes offline (sem caixas pesadas)
                if (state.pendingUploadsCount > 0) {
                    item(key = "pending_sync_strip") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CloudUpload,
                                    contentDescription = "Pendente",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                val label = if (state.pendingUploadsCount == 1) {
                                    "1 publicação pendente de envio"
                                } else {
                                    "${state.pendingUploadsCount} publicações pendentes de envio"
                                }
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (state.isSyncingPending) {
                                CircularProgressIndicator(
                                    modifier = Modifier
                                        .padding(horizontal = 12.dp)
                                        .size(16.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                TextButton(
                                    onClick = onSyncPendingNow,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "Sincronizar agora",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            }
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }

                if (state.isOffline || state.isLowBattery || state.degradedServices.isNotEmpty()) {
                    item(key = "offline_banner") {
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            OfflineBanner(
                                isOffline = state.isOffline,
                                isLowBattery = state.isLowBattery,
                                batteryPercent = state.batteryPercent,
                                degradedServices = state.degradedServices
                            )
                        }
                    }
                }

                if (state.isGuest) {
                    item(key = "guest_strip") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Modo Visitante · ${state.sortOption.labelPt}",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                            TextButton(
                                onClick = onOpenAuth,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "Entrar",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }

                // Tabs planos (Para Ti / Explorar) + Ordenação idêntica em ambos os separadores
                item(key = "feed_tabs") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            FeedTabMode.entries.forEach { tab ->
                                val selected = state.activeTab == tab
                                Column(
                                    modifier = Modifier
                                        .clickable { onTabSelected(tab) }
                                        .padding(top = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = tab.labelPt,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) colors.textPrimary else colors.textSecondary
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(44.dp)
                                            .height(2.dp)
                                            .background(
                                                if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                                            )
                                    )
                                }
                            }
                        }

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
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                }

                item(key = "category_chips") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        Spacer(modifier = Modifier.height(10.dp))
                        CategoryFilterRow(
                            selectedCategories = state.selectedCategories,
                            onToggleCategory = onToggleCategory
                        )
                        if (!state.isGuest && state.activeTab == FeedTabMode.FOR_YOU && state.selectedCategories.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (state.isUsingFavoritePreset) {
                                        "Pré-selecionado pelos teus interesses"
                                    } else {
                                        "${state.selectedCategories.size} categoria(s) ativa(s)"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                                Text(
                                    text = "Limpar",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.clickable { onToggleCategory(null) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }

                if (state.isRefreshing && state.items.isEmpty()) {
                    items(3) {
                        SkeletonPostPlaceholder()
                    }
                } else if (state.items.isEmpty()) {
                    item {
                        if (!state.isGuest && state.activeTab == FeedTabMode.FOR_YOU && !state.isFollowingAnyone) {
                            EmptyOrErrorState(
                                title = "Ainda não segues ninguém",
                                subtitle = "Descobre condutores e entusiastas no Explorar para veres as suas publicações aqui.",
                                actionLabel = "Descobrir no Explorar",
                                onActionClick = onOpenExplore
                            )
                        } else {
                            EmptyOrErrorState(
                                title = "Sem publicações",
                                subtitle = state.errorMessage ?: "Ajusta os filtros ou atualiza.",
                                actionLabel = "Atualizar",
                                onActionClick = onRefresh
                            )
                        }
                    }
                } else {
                    items(state.items, key = { it.id }) { item ->
                        Spacer(modifier = Modifier.height(8.dp))
                        val isOwn = state.currentUserId != null && item.authorId == state.currentUserId
                        ContentCard(
                            item = item,
                            onContentClick = onContentClick,
                            onAuthorClick = onAuthorClick,
                            isOwnPost = isOwn,
                            isLiked = item.id in state.likedContentIds,
                            isBookmarked = item.id in state.bookmarkedContentIds,
                            onLikeClick = { onToggleLike(item) },
                            onCommentClick = { onOpenCommentsSheet(item) },
                            onBookmarkClick = { onOpenBookmarkSheet(item) },
                            onSendMessageClick = { onOpenShareSheet(item) },
                            onEditClick = if (isOwn) { { onEditContent(item.id) } } else null,
                            onDeleteClick = if (isOwn) { { onDeleteContent(item.id) } } else null,
                            onCopiedFeedback = onShowFeedback
                        )
                    }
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
