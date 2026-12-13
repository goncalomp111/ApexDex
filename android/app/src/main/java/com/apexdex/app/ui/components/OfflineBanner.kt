package com.apexdex.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.apexdex.app.ui.theme.ApexDexThemeTokens

@Composable
fun OfflineBanner(
    isOffline: Boolean,
    isLowBattery: Boolean,
    batteryPercent: Int,
    degradedServices: List<String> = emptyList(),
    modifier: Modifier = Modifier
) {
    if (!isOffline && !isLowBattery && degradedServices.isEmpty()) return

    val colors = ApexDexThemeTokens.colors
    val message = when {
        isOffline -> "Modo Offline ativo — a mostrar dados em cache local."
        degradedServices.isNotEmpty() -> "Modo de degradação graciosa (${degradedServices.joinToString()})."
        else -> "Bateria a $batteryPercent% — modo adaptativo de poupança ativo."
    }
    val icon = when {
        isOffline -> Icons.Outlined.CloudOff
        degradedServices.isNotEmpty() -> Icons.Outlined.WarningAmber
        else -> Icons.Outlined.BatteryAlert
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = colors.statusWarning.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, colors.statusWarning.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "Estado do sistema",
                tint = colors.statusWarning,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textPrimary
            )
        }
    }
}
