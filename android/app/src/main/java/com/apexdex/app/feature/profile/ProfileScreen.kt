package com.apexdex.app.feature.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FolderSpecial
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.apexdex.app.core.datastore.ThemeMode
import com.apexdex.app.core.device.LocalImageTargetSizePx
import com.apexdex.app.core.hardware.CameraAndFileHelper
import com.apexdex.app.core.network.NetworkModule
import com.apexdex.app.data.model.ContentCategory
import com.apexdex.app.data.model.ContentItem
import com.apexdex.app.data.model.GarageCollection
import com.apexdex.app.data.model.LocalDraft
import com.apexdex.app.data.model.UserDashboard
import com.apexdex.app.data.model.UserProfile
import com.apexdex.app.ui.components.CategoryFilterRow
import com.apexdex.app.ui.components.EmptyOrErrorState
import com.apexdex.app.ui.components.InitialsAvatar
import com.apexdex.app.ui.components.ShareToUserBottomSheet
import com.apexdex.app.ui.components.categoryDefaultDrawableRes
import com.apexdex.app.ui.components.categoryIconVector
import com.apexdex.app.ui.theme.ApexDexThemeTokens
import com.apexdex.app.ui.theme.KpiValueStyle
import com.apexdex.app.ui.theme.TabularMetricStyle
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProfileRoute(
    viewModel: ProfileViewModel,
    showBackButton: Boolean,
    onBackClick: () -> Unit,
    onContentClick: (Int) -> Unit,
    onAuthorClick: (Int) -> Unit,
    onOpenAuth: () -> Unit,
    onOpenInbox: () -> Unit,
    onOpenMessageThread: (Int) -> Unit,
    onOpenDashboard: (Int) -> Unit,
    onOpenCollection: (Int) -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenDraft: (Long) -> Unit = {},
    cameraHelper: CameraAndFileHelper? = null
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.refresh()
    }

    val pickCoverLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && cameraHelper != null) {
            scope.launch {
                val compressed = cameraHelper.compressUriAdaptively(uri)
                if (!compressed.isNullOrBlank()) {
                    viewModel.uploadCoverImage(compressed)
                }
            }
        }
    }

    ProfileScreen(
        state = state,
        showBackButton = showBackButton,
        onBackClick = onBackClick,
        onRefresh = viewModel::refresh,
        onToggleFollow = viewModel::toggleFollow,
        onDismissGuestPrompt = viewModel::dismissGuestPrompt,
        onToggleTheme = viewModel::toggleTheme,
        onLogout = viewModel::logout,
        onSectionTabSelected = viewModel::selectSectionTab,
        onToggleCategoryFilter = viewModel::toggleCategoryFilter,
        onPickCoverImage = {
            if (cameraHelper != null) {
                pickCoverLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
        },
        onOpenDraft = onOpenDraft,
        onDeleteDraft = viewModel::deleteDraft,
        onOpenEditProfile = viewModel::openEditProfileSheet,
        onCloseEditProfile = viewModel::closeEditProfileSheet,
        onEditFullNameChanged = viewModel::onEditFullNameChanged,
        onEditBioChanged = viewModel::onEditBioChanged,
        onToggleEditInterest = viewModel::toggleEditInterest,
        onSaveEditedProfile = viewModel::saveEditedProfile,
        onOpenFollowers = viewModel::openFollowersSheet,
        onOpenFollowing = viewModel::openFollowingSheet,
        onCloseFollowList = viewModel::closeFollowListSheet,
        onOpenShareSheet = viewModel::openShareSheet,
        onCloseShareSheet = viewModel::closeShareSheet,
        onShareNoteChanged = viewModel::onShareNoteChanged,
        onSearchShareUsers = viewModel::searchShareUsers,
        onSendShareToUser = viewModel::sendShareToUser,
        onClearSnackbar = viewModel::clearSnackbar,
        onContentClick = onContentClick,
        onAuthorClick = onAuthorClick,
        onOpenAuth = onOpenAuth,
        onOpenInbox = onOpenInbox,
        onOpenMessageThread = onOpenMessageThread,
        onOpenDashboard = onOpenDashboard,
        onOpenCollection = onOpenCollection,
        onOpenNotifications = onOpenNotifications
    )
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    state: ProfileUiState,
    showBackButton: Boolean,
    onBackClick: () -> Unit,
    onRefresh: () -> Unit,
    onToggleFollow: () -> Unit,
    onDismissGuestPrompt: () -> Unit,
    onToggleTheme: () -> Unit,
    onLogout: () -> Unit,
    onSectionTabSelected: (ProfileSectionTab) -> Unit = {},
    onToggleCategoryFilter: (ContentCategory?) -> Unit = {},
    onPickCoverImage: () -> Unit = {},
    onOpenDraft: (Long) -> Unit = {},
    onDeleteDraft: (Long) -> Unit = {},
    onOpenEditProfile: () -> Unit = {},
    onCloseEditProfile: () -> Unit = {},
    onEditFullNameChanged: (String) -> Unit = {},
    onEditBioChanged: (String) -> Unit = {},
    onToggleEditInterest: (ContentCategory) -> Unit = {},
    onSaveEditedProfile: () -> Unit = {},
    onOpenFollowers: () -> Unit = {},
    onOpenFollowing: () -> Unit = {},
    onCloseFollowList: () -> Unit = {},
    onOpenShareSheet: (ContentItem) -> Unit = {},
    onCloseShareSheet: () -> Unit = {},
    onShareNoteChanged: (String) -> Unit = {},
    onSearchShareUsers: (String) -> Unit = {},
    onSendShareToUser: (UserProfile) -> Unit = {},
    onClearSnackbar: () -> Unit = {},
    onContentClick: (Int) -> Unit,
    onAuthorClick: (Int) -> Unit,
    onOpenAuth: () -> Unit,
    onOpenInbox: () -> Unit,
    onOpenMessageThread: (Int) -> Unit,
    onOpenDashboard: (Int) -> Unit,
    onOpenCollection: (Int) -> Unit,
    onOpenNotifications: () -> Unit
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

    if (state.showEditProfileSheet) {
        ModalBottomSheet(
            onDismissRequest = onCloseEditProfile,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Editar Perfil",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary
                )
                OutlinedButton(
                    onClick = onPickCoverImage,
                    enabled = !state.isUploadingCover,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colors.borderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                ) {
                    if (state.isUploadingCover) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("A carregar capa...", maxLines = 1)
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.CameraAlt,
                            contentDescription = "Alterar capa",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Alterar Imagem de Capa", color = colors.textPrimary, maxLines = 1)
                    }
                }
                OutlinedTextField(
                    value = state.editFullNameInput,
                    onValueChange = onEditFullNameChanged,
                    label = { Text("Nome completo") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = state.editBioInput,
                    onValueChange = onEditBioChanged,
                    label = { Text("Biografia") },
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "INTERESSES",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ContentCategory.entries.forEach { cat ->
                        val selected = cat in state.editSelectedInterests
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else colors.surfaceSecondary,
                            modifier = Modifier.clickable { onToggleEditInterest(cat) }
                        ) {
                            Text(
                                text = cat.labelPt,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else colors.textPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
                Button(
                    onClick = onSaveEditedProfile,
                    enabled = !state.isSavingProfile,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    if (state.isSavingProfile) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Guardar Alterações", maxLines = 1)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (state.followListTitle != null) {
        ModalBottomSheet(
            onDismissRequest = onCloseFollowList,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = state.followListTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary
                )
                if (state.isLoadingFollowList) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(2.dp))
                } else if (state.followListUsers.isEmpty()) {
                    Text(
                        text = "Ainda sem utilizadores nesta lista.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 340.dp)
                    ) {
                        items(state.followListUsers, key = { "fl_${it.id}" }) { user ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onCloseFollowList()
                                        onAuthorClick(user.id)
                                    }
                                    .padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                InitialsAvatar(username = user.username, sizeDp = 38)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = user.fullName?.takeIf { it.isNotBlank() } ?: user.username,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "@${user.username}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (showBackButton) {
                        IconButton(onClick = onBackClick) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Voltar",
                                tint = colors.textPrimary
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = if (state.isOwnProfile) {
                            "Perfil"
                        } else {
                            state.profile?.username?.let { "@$it" } ?: "Perfil"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (state.isOwnProfile) {
                        IconButton(onClick = onOpenNotifications) {
                            Box(contentAlignment = Alignment.TopEnd) {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsNone,
                                    contentDescription = "Notificações",
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                                if (state.unreadNotificationsCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .offset(x = 1.dp, y = (-1).dp)
                                            .size(8.dp)
                                            .background(colors.accentTelemetry, CircleShape)
                                    )
                                }
                            }
                        }
                        IconButton(onClick = onOpenInbox) {
                            Icon(
                                imageVector = Icons.Outlined.MailOutline,
                                contentDescription = "Mensagens",
                                tint = colors.textPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    IconButton(onClick = onToggleTheme) {
                        Icon(
                            imageVector = if (state.themeMode == ThemeMode.DARK) {
                                Icons.Outlined.LightMode
                            } else {
                                Icons.Outlined.DarkMode
                            },
                            contentDescription = "Alternar tema claro/escuro",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    if (state.isOwnProfile) {
                        IconButton(onClick = onLogout) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "Terminar sessão",
                                tint = colors.statusError,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)

            if (state.ecoBannerMessage != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.BatterySaver,
                        contentDescription = "Modo Eco",
                        tint = colors.statusSuccess,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = state.ecoBannerMessage,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
            }

            if (state.isLoading || state.isUploadingCover) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                )
            }

            if (state.targetUserId == null && state.isGuestViewer) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(0.5.dp, colors.borderSubtle)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PersonOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Modo Visitante",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Inicia sessão para gerir o teu perfil, garagem digital e telemetria.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            Button(
                                onClick = onOpenAuth,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("Iniciar Sessão ou Criar Conta", maxLines = 1)
                            }
                        }
                    }
                }
                return
            }

            PullToRefreshBox(
                isRefreshing = state.isLoading,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize()
            ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                // 1. Driver Header com Imagem de Capa (Banner) estilo Insta/Editorial
                item {
                    val profile = state.profile
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        if (profile != null) {
                            val coverUrl = NetworkModule.resolveMediaUrl(profile.coverUrl)
                            val context = LocalContext.current
                            val targetPx = LocalImageTargetSizePx.current

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(172.dp)
                            ) {
                                // Banner de Capa (136.dp)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(136.dp)
                                        .background(Color(0xFF111820))
                                ) {
                                    if (coverUrl != null) {
                                        AsyncImage(
                                            model = ImageRequest.Builder(context)
                                                .data(coverUrl)
                                                .size(targetPx)
                                                .crossfade(true)
                                                .build(),
                                            contentDescription = "Imagem de capa",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Image(
                                            painter = painterResource(id = categoryDefaultDrawableRes(ContentCategory.ROAD_TRIP)),
                                            contentDescription = "Capa padrão",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }

                                    // Gradiente subtil na base da capa para legibilidade
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .align(Alignment.BottomCenter)
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(Color.Transparent, Color(0xFF111820).copy(alpha = 0.55f))
                                                )
                                            )
                                    )

                                    if (state.isOwnProfile) {
                                        Surface(
                                            shape = CircleShape,
                                            color = Color(0xFF111820).copy(alpha = 0.72f),
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(12.dp)
                                                .size(34.dp)
                                                .clickable(enabled = !state.isUploadingCover) { onPickCoverImage() }
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Outlined.CameraAlt,
                                                    contentDescription = "Editar imagem de capa",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(17.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                // Avatar circular sobreposto na base esquerda do banner
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(start = 16.dp)
                                        .size(76.dp)
                                        .clip(CircleShape)
                                        .border(3.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                ) {
                                    InitialsAvatar(
                                        username = profile.username,
                                        sizeDp = 76
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                val displayName = profile.fullName?.takeIf { it.isNotBlank() }
                                if (displayName != null) {
                                    Text(
                                        text = displayName,
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "@${profile.username}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                } else {
                                    Text(
                                        text = "@${profile.username}",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (!profile.bio.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = profile.bio,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textPrimary
                                    )
                                }

                                // Estatísticas simétricas (Publicações | Seguidores | A Seguir)
                                Spacer(modifier = Modifier.height(14.dp))
                                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatCounter(
                                        label = "PUBLICAÇÕES",
                                        value = state.totalPostsCount,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatCounter(
                                        label = "SEGUIDORES",
                                        value = profile.followersCount,
                                        onClick = onOpenFollowers,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatCounter(
                                        label = "A SEGUIR",
                                        value = profile.followingCount,
                                        onClick = onOpenFollowing,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

                                if (!state.isOwnProfile) {
                                    Spacer(modifier = Modifier.height(14.dp))
                                    val following = profile.isFollowing == true
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (following) {
                                            OutlinedButton(
                                                onClick = onToggleFollow,
                                                enabled = !state.isFollowActionPending,
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(1.dp, colors.borderSubtle),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(44.dp)
                                            ) {
                                                Text("A Seguir", color = colors.textPrimary, maxLines = 1)
                                            }
                                        } else {
                                            Button(
                                                onClick = onToggleFollow,
                                                enabled = !state.isFollowActionPending,
                                                shape = RoundedCornerShape(12.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = MaterialTheme.colorScheme.primary
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(44.dp)
                                            ) {
                                                Text("Seguir", maxLines = 1)
                                            }
                                        }
                                        if (!state.isGuestViewer) {
                                            OutlinedButton(
                                                onClick = { onOpenMessageThread(profile.id) },
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(1.dp, colors.borderSubtle),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(44.dp)
                                            ) {
                                                Text("Mensagem", color = colors.textPrimary, maxLines = 1)
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (state.isOwnProfile) {
                                        OutlinedButton(
                                            onClick = onOpenEditProfile,
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, colors.borderSubtle),
                                            contentPadding = PaddingValues(horizontal = 12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(42.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Edit,
                                                contentDescription = "Editar Perfil",
                                                tint = colors.textPrimary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Editar Perfil",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = colors.textPrimary,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { onOpenDashboard(profile.id) },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                                        ),
                                        border = BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                        ),
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(42.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.BarChart,
                                            contentDescription = "Dashboard",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Dashboard",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                        } else if (!state.isLoading) {
                            Box(modifier = Modifier.padding(16.dp)) {
                                EmptyOrErrorState(
                                    title = "Perfil indisponível",
                                    subtitle = state.errorMessage ?: "Não foi possível carregar este utilizador.",
                                    actionLabel = "Tentar novamente",
                                    onActionClick = onRefresh
                                )
                            }
                        }
                    }
                }

                // 1b. Resumo ao Vivo do Dashboard Analítico (recarregado em tempo real ao entrar ou puxar)
                val liveDashboard = state.dashboard
                val profileIdForDash = state.profile?.id ?: state.targetUserId
                if (liveDashboard != null && profileIdForDash != null) {
                    item(key = "profile_live_dashboard") {
                        Spacer(modifier = Modifier.height(10.dp))
                        ProfileLiveDashboardSection(
                            dashboard = liveDashboard,
                            isLocalFallback = state.isDashboardLocalFallback,
                            onOpenFullDashboard = { onOpenDashboard(profileIdForDash) }
                        )
                    }
                }

                // 2. Garagem Digital em Destaque (Cartões Panorâmicos com Capas Fotográficas Reais)
                if (state.collections.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "GARAGEM DIGITAL",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "${state.collections.size} ${if (state.collections.size == 1) "coleção" else "coleções"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(state.collections, key = { it.id }) { col ->
                                    GarageCollectionPanoramicCard(
                                        collection = col,
                                        coverUrl = state.collectionCoverUrls[col.id],
                                        onClick = { onOpenCollection(col.id) }
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Abas Planas (Publicações / Rascunhos) + Filtro Só por Ícones na grelha
                item {
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        if (state.isOwnProfile) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(24.dp)
                            ) {
                                ProfileSectionTab.entries.forEach { tab ->
                                    val selected = state.activeSectionTab == tab
                                    val count = if (tab == ProfileSectionTab.POSTS) {
                                        state.totalPostsCount
                                    } else {
                                        state.drafts.size
                                    }
                                    Column(
                                        modifier = Modifier
                                            .clickable { onSectionTabSelected(tab) }
                                            .padding(top = 14.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "${tab.labelPt} ($count)",
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                colors.textSecondary
                                            },
                                            maxLines = 1
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Box(
                                            modifier = Modifier
                                                .width(68.dp)
                                                .height(2.5.dp)
                                                .background(
                                                    color = if (selected) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        Color.Transparent
                                                    },
                                                    shape = RoundedCornerShape(2.dp)
                                                )
                                        )
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "PUBLICAÇÕES",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                                Text(
                                    text = "${state.totalPostsCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

                        // Filtro de categorias só com ícones acima da grelha de publicações
                        if (!state.isOwnProfile || state.activeSectionTab == ProfileSectionTab.POSTS) {
                            Spacer(modifier = Modifier.height(10.dp))
                            CategoryFilterRow(
                                selectedCategories = state.selectedCategories,
                                onToggleCategory = onToggleCategoryFilter,
                                iconsOnly = true
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }

                // 4. Conteúdo da Aba: Rascunhos ou Grelha 3 Colunas estilo Instagram/TikTok (3:4)
                if (state.isOwnProfile && state.activeSectionTab == ProfileSectionTab.DRAFTS) {
                    if (state.drafts.isEmpty()) {
                        item {
                            EmptyOrErrorState(
                                title = "Sem rascunhos locais",
                                subtitle = "Guarda rascunhos no ecrã Publicar para continuar mais tarde, mesmo offline."
                            )
                        }
                    } else {
                        items(state.drafts, key = { "draft_${it.localId}" }) { draft ->
                            DraftListCard(
                                draft = draft,
                                onOpen = { onOpenDraft(draft.localId) },
                                onDelete = { onDeleteDraft(draft.localId) }
                            )
                        }
                    }
                } else if (state.contents.isEmpty() && !state.isLoading) {
                    item {
                        EmptyOrErrorState(
                            title = if (state.selectedCategories.isNotEmpty()) {
                                "Sem publicações nesta categoria"
                            } else {
                                "Ainda sem publicações"
                            },
                            subtitle = if (state.selectedCategories.isNotEmpty()) {
                                "Desmarca os filtros acima para ver todas as publicações."
                            } else {
                                "Quando este utilizador partilhar rotas ou avistamentos, aparecerão aqui."
                            }
                        )
                    }
                } else {
                    val rows = state.contents.chunked(3)
                    itemsIndexed(
                        items = rows,
                        key = { idx, row -> "pgrid_${idx}_${row.first().id}" }
                    ) { _, row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            for (colIndex in 0 until 3) {
                                val item = row.getOrNull(colIndex)
                                if (item != null) {
                                    ProfilePostGridTile(
                                        item = item,
                                        onClick = { onContentClick(item.id) },
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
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

@Composable
private fun ProfileLiveDashboardSection(
    dashboard: UserDashboard,
    isLocalFallback: Boolean,
    onOpenFullDashboard: () -> Unit
) {
    val colors = ApexDexThemeTokens.colors
    val maxStarCount = (1..5).maxOfOrNull { dashboard.ratingHistogram[it] ?: 0 }?.coerceAtLeast(1) ?: 1

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "DASHBOARD ANALÍTICO",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )
                if (isLocalFallback) {
                    Text(
                        text = "Modo offline · estatísticas locais",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
            }
            Text(
                text = "Ver completo",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable(onClick = onOpenFullDashboard)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceSecondary)
                .padding(vertical = 10.dp, horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LiveProfileKpi("POSTS", dashboard.totalContents.toString(), Modifier.weight(1f))
            LiveProfileKpi("VISTOS", dashboard.totalViews.toString(), Modifier.weight(1f))
            LiveProfileKpi("GOSTOS", dashboard.totalLikes.toString(), Modifier.weight(1f))
            LiveProfileKpi("COMENT.", dashboard.totalComments.toString(), Modifier.weight(1f))
            LiveProfileKpi(
                "MÉDIA",
                if (dashboard.avgRating > 0.0) String.format(Locale.US, "%.1f", dashboard.avgRating) else "—",
                Modifier.weight(1f)
            )
        }

        // Histograma compacto de ratings 1–5 estrelas
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                text = "HISTOGRAMA DE RATINGS (1–5)",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
            (5 downTo 1).forEach { star ->
                val count = dashboard.ratingHistogram[star] ?: 0
                val fraction = (count.toFloat() / maxStarCount.toFloat()).coerceIn(0f, 1f)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.width(28.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "$star",
                            style = TabularMetricStyle,
                            color = colors.textSecondary
                        )
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = "$star estrelas",
                            tint = colors.accentTelemetry,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(colors.surfaceSecondary)
                    ) {
                        if (count > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction.coerceAtLeast(0.06f))
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        if (star >= 4) MaterialTheme.colorScheme.primary else colors.accentTelemetry
                                    )
                            )
                        }
                    }
                    Text(
                        text = count.toString(),
                        style = TabularMetricStyle,
                        color = colors.textPrimary,
                        modifier = Modifier.width(26.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveProfileKpi(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val colors = ApexDexThemeTokens.colors
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
            color = colors.textPrimary,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun ProfilePostGridTile(
    item: ContentItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val targetPx = LocalImageTargetSizePx.current
    val resolvedUrl = remember(item.imageUrl) { NetworkModule.resolveMediaUrl(item.imageUrl) }

    Box(
        modifier = modifier
            .aspectRatio(3f / 4f)
            .background(Color(0xFF111820))
            .clickable(onClick = onClick)
    ) {
        if (resolvedUrl != null) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(resolvedUrl)
                    .size((targetPx / 3).coerceAtLeast(240))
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

        // Mini-indicador discreto da categoria no canto superior direito
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(5.dp)
                .size(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF111820).copy(alpha = 0.68f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = categoryIconVector(item.category),
                contentDescription = item.category.labelPt,
                tint = Color.White,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

@Composable
private fun GarageCollectionPanoramicCard(
    collection: GarageCollection,
    coverUrl: String?,
    onClick: () -> Unit
) {
    val colors = ApexDexThemeTokens.colors
    val context = LocalContext.current
    val targetPx = LocalImageTargetSizePx.current
    val resolvedUrl = remember(coverUrl) { NetworkModule.resolveMediaUrl(coverUrl) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF111820),
        border = BorderStroke(0.5.dp, colors.borderSubtle),
        modifier = Modifier
            .width(204.dp)
            .aspectRatio(16f / 10f)
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (resolvedUrl != null) {
                val request = remember(resolvedUrl, targetPx) {
                    ImageRequest.Builder(context)
                        .data(resolvedUrl)
                        .crossfade(true)
                        .size(targetPx.coerceAtMost(560))
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = collection.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.surfaceSecondary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FolderSpecial,
                        contentDescription = collection.name,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                        modifier = Modifier.size(34.dp)
                    )
                }
            }

            // Gradiente panorâmico para título nítido sobre a capa
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                Color(0xFF111820).copy(alpha = if (resolvedUrl != null) 0.85f else 0.75f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = collection.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${collection.itemsCount} ${if (collection.itemsCount == 1) "item" else "itens"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.82f),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun DraftListCard(
    draft: LocalDraft,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ApexDexThemeTokens.colors
    val formattedDate = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(draft.updatedAtMs))
    val firstPhoto = draft.mediaPaths.firstOrNull()?.takeIf { File(it).exists() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onOpen)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (firstPhoto != null) {
                AsyncImage(
                    model = File(firstPhoto),
                    contentDescription = draft.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceSecondary)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(colors.surfaceSecondary, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EditNote,
                        contentDescription = "Rascunho",
                        tint = colors.textSecondary
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = draft.title.ifBlank { "Rascunho sem título" },
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${draft.category.labelPt} · $formattedDate",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    maxLines = 1
                )
                if (draft.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = draft.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Text(
                text = "Continuar",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpen)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Eliminar rascunho",
                    tint = colors.statusError,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun StatCounter(
    label: String,
    value: Int,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = ApexDexThemeTokens.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = if (onClick != null) {
            modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 4.dp, vertical = 4.dp)
        } else {
            modifier.padding(horizontal = 4.dp, vertical = 4.dp)
        }
    ) {
        Text(
            text = value.toString(),
            style = KpiValueStyle,
            color = colors.textPrimary,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
            maxLines = 1
        )
    }
}
