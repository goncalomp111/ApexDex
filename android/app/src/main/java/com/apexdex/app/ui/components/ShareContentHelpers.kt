package com.apexdex.app.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.apexdex.app.data.model.ContentItem
import com.apexdex.app.data.model.UserProfile
import com.apexdex.app.ui.theme.ApexDexThemeTokens
import java.util.Locale

fun launchNativeShare(context: Context, item: ContentItem) {
    val shareText = buildString {
        append("${item.title} — @${item.authorUsername} no ApexDex\n")
        if (!item.locationName.isNullOrBlank()) append("Local: ${item.locationName}\n")
        if (item.distanceKm > 0.0) {
            append(
                String.format(
                    Locale.US,
                    "Distância: %.1f km | Vel. Média: %.1f km/h | Pico G: %.2f G\n",
                    item.distanceKm,
                    item.avgSpeedKmh,
                    item.maxGForce
                )
            )
        }
        if (!item.vehicleMake.isNullOrBlank()) {
            append("Veículo: ${item.vehicleMake} ${item.vehicleModel ?: ""}\n")
        }
        if (item.description.isNotBlank()) append("${item.description}\n")
        append("apexdex://content/${item.id}")
    }
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, item.title)
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    context.startActivity(Intent.createChooser(sendIntent, "Partilhar publicação"))
}

fun launchGpsNavigation(
    context: Context,
    latitude: Double,
    longitude: Double,
    label: String? = null
): Boolean {
    val encodedLabel = label?.takeIf { it.isNotBlank() }?.let { "(${Uri.encode(it)})" } ?: ""
    val geoUri = Uri.parse(
        String.format(Locale.US, "geo:%.6f,%.6f?q=%.6f,%.6f%s", latitude, longitude, latitude, longitude, encodedLabel)
    )
    return try {
        context.startActivity(Intent(Intent.ACTION_VIEW, geoUri))
        true
    } catch (_: ActivityNotFoundException) {
        try {
            val webUri = Uri.parse(
                String.format(
                    Locale.US,
                    "https://www.google.com/maps/search/?api=1&query=%.6f,%.6f",
                    latitude,
                    longitude
                )
            )
            context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
            true
        } catch (_: Exception) {
            false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareToUserBottomSheet(
    title: String,
    users: List<UserProfile>,
    noteInput: String,
    onNoteChanged: (String) -> Unit,
    onSearchUsers: (String) -> Unit = {},
    onSelectUser: (UserProfile) -> Unit,
    onDismiss: () -> Unit,
    showNoteField: Boolean = true,
    actionButtonLabel: String = "Enviar",
    isBusy: Boolean = false
) {
    val colors = ApexDexThemeTokens.colors
    var searchQuery by remember { mutableStateOf("") }
    val filteredUsers = remember(users, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            users
        } else {
            users.filter { u ->
                u.username.lowercase().contains(q) ||
                    (u.fullName?.lowercase()?.contains(q) == true)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = {
                    searchQuery = it
                    onSearchUsers(it)
                },
                placeholder = { Text("Pesquisar utilizador...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Pesquisar",
                        tint = colors.textSecondary
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = {
                            searchQuery = ""
                            onSearchUsers("")
                        }) {
                            Icon(imageVector = Icons.Rounded.Clear, contentDescription = "Limpar")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (showNoteField) {
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = onNoteChanged,
                    label = { Text("Nota opcional") },
                    placeholder = { Text("Tens mesmo de ver esta estrada.") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (filteredUsers.isEmpty()) {
                Text(
                    text = "Nenhum utilizador encontrado.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredUsers, key = { it.id }) { user ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colors.surfaceSecondary,
                            border = BorderStroke(1.dp, colors.borderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isBusy) { onSelectUser(user) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    InitialsAvatar(username = user.username, sizeDp = 36)
                                    Column {
                                        Text(
                                            text = user.username,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = colors.textPrimary
                                        )
                                        if (!user.fullName.isNullOrBlank()) {
                                            Text(
                                                text = user.fullName,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.textSecondary
                                            )
                                        }
                                    }
                                }
                                Button(
                                    onClick = { onSelectUser(user) },
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = actionButtonLabel,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.size(5.dp))
                                    Text(actionButtonLabel, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
