package com.apexdex.app.feature.profile

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apexdex.app.data.model.ContentItem
import com.apexdex.app.data.model.UserProfile
import com.apexdex.app.ui.components.ContentCard
import com.apexdex.app.ui.components.EmptyOrErrorState
import com.apexdex.app.ui.components.ShareToUserBottomSheet
import com.apexdex.app.ui.theme.ApexDexThemeTokens

@Composable
fun CollectionDetailRoute(
    viewModel: CollectionDetailViewModel,
    onBackClick: () -> Unit,
    onContentClick: (Int) -> Unit,
    onAuthorClick: (Int) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    CollectionDetailScreen(
        state = state,
        onBackClick = onBackClick,
        onRefresh = viewModel::refresh,
        onRemoveItem = viewModel::removeItem,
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
fun CollectionDetailScreen(
    state: CollectionDetailUiState,
    onBackClick: () -> Unit,
    onRefresh: () -> Unit,
    onRemoveItem: (Int) -> Unit,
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
    val col = state.collection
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
    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBackClick) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Voltar",
                    tint = colors.textPrimary
                )
            }
            Text(
                text = col?.name ?: "Garagem",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary
            )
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
            if (col != null) {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, colors.borderSubtle)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = col.name,
                                style = MaterialTheme.typography.headlineMedium,
                                color = colors.textPrimary
                            )
                            if (!col.description.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = col.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "${col.itemsCount} item(s) · ${col.username}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
                }
            }

            if (state.items.isEmpty() && !state.isLoading) {
                item {
                    EmptyOrErrorState(
                        title = "Garagem vazia",
                        subtitle = "Abre qualquer Road Trip ou Spotting e toca em 'Garagem'.",
                        actionLabel = "Atualizar",
                        onActionClick = onRefresh
                    )
                }
            } else {
                items(state.items, key = { it.id }) { item ->
                    Column {
                        ContentCard(
                            item = item,
                            onContentClick = onContentClick,
                            onAuthorClick = onAuthorClick,
                            onSendMessageClick = { onOpenShareSheet(item) }
                        )
                        if (state.isOwner) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = { onRemoveItem(item.id) }) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Remover da garagem",
                                        tint = colors.statusError,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Remover da garagem", color = colors.statusError)
                                }
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
                        }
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
