package com.apexdex.app.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.apexdex.app.data.model.ContentItem
import com.apexdex.app.ui.theme.ApexDexThemeTokens

fun copyContentDetailsToClipboard(context: Context, item: ContentItem) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    val details = buildString {
        append(item.title)
        if (!item.locationName.isNullOrBlank()) {
            append(" · ${item.locationName}")
        }
        append("\n")
        append("apexdex://content/${item.id}")
    }
    clipboard.setPrimaryClip(ClipData.newPlainText("ApexDex Publicação", details))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostOptionsBottomSheet(
    item: ContentItem,
    isOwnPost: Boolean,
    onDismiss: () -> Unit,
    onShareExternal: () -> Unit,
    onCopyDetails: () -> Unit,
    onViewAuthor: () -> Unit,
    onEditClick: (() -> Unit)? = null,
    onRequestDelete: (() -> Unit)? = null,
    onExportGpx: (() -> Unit)? = null
) {
    val colors = ApexDexThemeTokens.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Text(
                text = "Opções da Publicação",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

            if (isOwnPost) {
                if (onEditClick != null) {
                    PostOptionRow(
                        icon = Icons.Outlined.Edit,
                        label = "Editar publicação",
                        tint = colors.textPrimary,
                        onClick = {
                            onDismiss()
                            onEditClick()
                        }
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                }
                if (onRequestDelete != null) {
                    PostOptionRow(
                        icon = Icons.Outlined.DeleteOutline,
                        label = "Apagar publicação",
                        tint = colors.statusError,
                        onClick = {
                            onDismiss()
                            onRequestDelete()
                        }
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                }
            }

            PostOptionRow(
                icon = Icons.Rounded.Share,
                label = "Partilhar externamente",
                tint = colors.textPrimary,
                onClick = {
                    onDismiss()
                    onShareExternal()
                }
            )
            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

            PostOptionRow(
                icon = Icons.Outlined.ContentCopy,
                label = "Copiar link / detalhes",
                tint = colors.textPrimary,
                onClick = {
                    onDismiss()
                    onCopyDetails()
                }
            )

            if (onExportGpx != null) {
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                PostOptionRow(
                    icon = Icons.Outlined.Download,
                    label = "Exportar ficheiro GPX",
                    tint = colors.textPrimary,
                    onClick = {
                        onDismiss()
                        onExportGpx()
                    }
                )
            }

            if (!isOwnPost) {
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                PostOptionRow(
                    icon = Icons.Outlined.PersonOutline,
                    label = "Ver perfil de @${item.authorUsername}",
                    tint = colors.textPrimary,
                    onClick = {
                        onDismiss()
                        onViewAuthor()
                    }
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun PostOptionRow(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(21.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = tint
        )
    }
}

@Composable
fun DeletePostConfirmationDialog(
    postTitle: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = ApexDexThemeTokens.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        title = {
            Text(
                text = "Apagar publicação?",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary
            )
        },
        text = {
            Text(
                text = "A publicação \"$postTitle\" será eliminada permanentemente.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = colors.statusError)
            ) {
                Text("Apagar", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = colors.textSecondary)
            }
        }
    )
}
