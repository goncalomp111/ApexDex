package com.apexdex.app.feature.social

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.apexdex.app.core.device.LocalImageTargetSizePx
import com.apexdex.app.core.network.NetworkModule
import com.apexdex.app.data.model.ContentItem
import com.apexdex.app.data.model.UserProfile
import com.apexdex.app.ui.components.EmptyOrErrorState
import com.apexdex.app.ui.components.InitialsAvatar
import com.apexdex.app.ui.components.ShareToUserBottomSheet
import com.apexdex.app.ui.theme.ApexDexThemeTokens
import com.apexdex.app.ui.theme.TabularMetricStyle

@Composable
fun MessagesRoute(
    viewModel: MessagesViewModel,
    onBackClick: () -> Unit,
    onContentClick: (Int) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    MessagesScreen(
        state = state,
        onBackClick = {
            if (state.activeOtherUserId != null) {
                viewModel.backToInbox()
            } else {
                onBackClick()
            }
        },
        onRefresh = viewModel::refresh,
        onOpenNewMessage = viewModel::openNewMessageSheet,
        onCloseNewMessage = viewModel::closeNewMessageSheet,
        onSearchUsers = viewModel::searchUsersForNewMessage,
        onSelectUserForChat = viewModel::startConversationWith,
        onOpenThread = viewModel::openThread,
        onMessageInputChanged = viewModel::onMessageInputChanged,
        onSendReply = viewModel::sendReply,
        onContentClick = onContentClick
    )
}

@Composable
fun MessagesScreen(
    state: MessagesUiState,
    onBackClick: () -> Unit,
    onRefresh: () -> Unit,
    onOpenNewMessage: () -> Unit = {},
    onCloseNewMessage: () -> Unit = {},
    onSearchUsers: (String) -> Unit = {},
    onSelectUserForChat: (UserProfile) -> Unit = {},
    onOpenThread: (Int) -> Unit,
    onMessageInputChanged: (String) -> Unit,
    onSendReply: () -> Unit,
    onContentClick: (Int) -> Unit
) {
    val colors = ApexDexThemeTokens.colors

    if (state.showNewMessageSheet) {
        ShareToUserBottomSheet(
            title = "Nova Mensagem",
            users = state.availableUsers,
            noteInput = "",
            onNoteChanged = {},
            onSearchUsers = onSearchUsers,
            onSelectUser = onSelectUserForChat,
            onDismiss = onCloseNewMessage,
            showNoteField = false,
            actionButtonLabel = "Abrir"
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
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
                    text = if (state.activeOtherUserId != null) {
                        state.activeOtherUser?.username ?: "Utilizador ${state.activeOtherUserId}"
                    } else {
                        "Mensagens & Partilhas"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (state.activeOtherUserId == null && !state.isGuest) {
                    IconButton(onClick = onOpenNewMessage) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = "Nova mensagem",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                IconButton(onClick = onRefresh) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Atualizar",
                        tint = colors.textPrimary
                    )
                }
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

        if (state.activeOtherUserId == null) {
            if (state.inboxThreads.isEmpty() && !state.isLoading) {
                EmptyOrErrorState(
                    title = "Sem mensagens",
                    subtitle = state.errorMessage
                        ?: "Inicia uma nova conversa ou partilha uma rota com outro piloto.",
                    actionLabel = "Nova Mensagem",
                    onActionClick = onOpenNewMessage
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.inboxThreads, key = { it.otherUserId }) { thread ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenThread(thread.otherUserId) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, colors.borderSubtle)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                InitialsAvatar(
                                    username = thread.otherUsername ?: "U${thread.otherUserId}",
                                    sizeDp = 44
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = thread.otherUsername ?: "user_${thread.otherUserId}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = thread.lastMessage.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${thread.messagesCount}",
                                    style = TabularMetricStyle,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.threadMessages, key = { it.id }) { msg ->
                    val isMine = msg.senderId == state.currentUserId
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isMine) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = if (isMine) null else BorderStroke(1.dp, colors.borderSubtle),
                            modifier = Modifier.fillMaxWidth(0.84f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = msg.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isMine) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        colors.textPrimary
                                    }
                                )
                                if (msg.contentId != null) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    SharedContentMiniCard(
                                        contentId = msg.contentId,
                                        content = state.sharedContentsById[msg.contentId],
                                        isMine = isMine,
                                        onClick = { onContentClick(msg.contentId) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = state.messageInput,
                    onValueChange = onMessageInputChanged,
                    placeholder = { Text("Escreve uma mensagem...") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onSendReply,
                    enabled = state.messageInput.isNotBlank() && !state.isSending
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Enviar",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun SharedContentMiniCard(
    contentId: Int,
    content: ContentItem?,
    isMine: Boolean,
    onClick: () -> Unit
) {
    val colors = ApexDexThemeTokens.colors
    val context = LocalContext.current
    val targetSizePx = LocalImageTargetSizePx.current
    val thumbUrl = content?.let { NetworkModule.resolveMediaUrl(it.imageUrl) }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isMine) {
            MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f)
        } else {
            colors.surfaceSecondary
        },
        border = BorderStroke(
            0.5.dp,
            if (isMine) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f) else colors.borderSubtle
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (thumbUrl != null) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(thumbUrl)
                        .size(targetSizePx / 4)
                        .crossfade(true)
                        .build(),
                    contentDescription = content.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.borderSubtle)
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isMine) {
                        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.background
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DirectionsCar,
                        contentDescription = "Publicação partilhada",
                        tint = if (isMine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = content?.category?.labelPt?.uppercase() ?: "PUBLICAÇÃO #$contentId",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isMine) {
                        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = content?.title ?: "Ver publicação #$contentId",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isMine) MaterialTheme.colorScheme.onPrimary else colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
