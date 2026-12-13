package com.apexdex.app.feature.notifications

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apexdex.app.data.model.AppNotification
import com.apexdex.app.ui.components.EmptyOrErrorState
import com.apexdex.app.ui.theme.ApexDexThemeTokens

@Composable
fun NotificationsRoute(
    viewModel: NotificationsViewModel,
    onBackClick: () -> Unit,
    onContentClick: (Int) -> Unit,
    onProfileClick: (Int) -> Unit,
    onMessagesClick: () -> Unit,
    onMessageThreadClick: (Int) -> Unit = { onMessagesClick() }
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var hasSystemNotifPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasSystemNotifPermission = granted
    }

    NotificationsScreen(
        state = state,
        showEnableSystemNotificationsCard = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasSystemNotifPermission,
        onRequestSystemNotifications = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        },
        onBackClick = onBackClick,
        onRefresh = viewModel::refresh,
        onNotificationClick = { notif ->
            if (!notif.isRead) {
                viewModel.markAsRead(notif.id)
            }
            val refId = notif.referenceId
            when (notif.type.uppercase()) {
                "FOLLOW" -> if (refId != null) onProfileClick(refId)
                "MESSAGE" -> if (refId != null) onMessageThreadClick(refId) else onMessagesClick()
                "SHARE" -> if (refId != null) onContentClick(refId) else onMessagesClick()
                "LIKE", "COMMENT", "RATE", "NEW_CONTENT" -> if (refId != null) onContentClick(refId)
                else -> Unit
            }
        }
    )
}

@Composable
fun NotificationsScreen(
    state: NotificationsUiState,
    showEnableSystemNotificationsCard: Boolean = false,
    onRequestSystemNotifications: () -> Unit = {},
    onBackClick: () -> Unit,
    onRefresh: () -> Unit,
    onNotificationClick: (AppNotification) -> Unit
) {
    val colors = ApexDexThemeTokens.colors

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
                    text = "Notificações (${state.unreadCount})",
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

        if (showEnableSystemNotificationsCard) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                shape = RoundedCornerShape(12.dp),
                color = colors.surfaceSecondary,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsActive,
                            contentDescription = "Notificações do sistema",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Recebe alertas de novos posts, mensagens e interações mesmo com a app fechada.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textPrimary
                        )
                    }
                    Button(
                        onClick = onRequestSystemNotifications,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Ativar Notificações do Sistema")
                    }
                }
            }
        }

        if (state.notifications.isEmpty() && !state.isLoading) {
            EmptyOrErrorState(
                title = "Sem notificações",
                subtitle = state.errorMessage
                    ?: "Novas publicações de seguidos, gostos, comentários, avaliações e mensagens aparecerão aqui.",
                actionLabel = "Atualizar",
                onActionClick = onRefresh
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.notifications, key = { it.id }) { notif ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNotificationClick(notif) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (!notif.isRead) {
                            colors.surfaceSecondary
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            1.dp,
                            if (!notif.isRead) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                            } else {
                                colors.borderSubtle
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = notificationIcon(notif.type),
                                contentDescription = notif.type,
                                tint = if (!notif.isRead) MaterialTheme.colorScheme.primary else colors.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = notif.title,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = if (!notif.isRead) FontWeight.Bold else FontWeight.SemiBold
                                    ),
                                    color = colors.textPrimary
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = notif.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                            }
                            if (!notif.isRead) {
                                Spacer(modifier = Modifier.width(10.dp))
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .background(colors.accentTelemetry, CircleShape)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun notificationIcon(type: String): ImageVector = when (type.uppercase()) {
    "NEW_CONTENT" -> Icons.Rounded.Explore
    "MESSAGE" -> Icons.Outlined.MailOutline
    "SHARE" -> Icons.Rounded.Share
    "FOLLOW" -> Icons.Outlined.PersonAdd
    "LIKE" -> Icons.Outlined.FavoriteBorder
    "COMMENT" -> Icons.Outlined.ChatBubbleOutline
    "RATE" -> Icons.Outlined.StarOutline
    else -> Icons.Outlined.NotificationsActive
}
