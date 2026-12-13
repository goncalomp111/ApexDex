package com.apexdex.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.apexdex.app.data.model.VehicleRarity
import com.apexdex.app.ui.theme.ApexDexThemeTokens
import com.apexdex.app.ui.theme.RarityCommonDark
import com.apexdex.app.ui.theme.RarityCommonLight
import com.apexdex.app.ui.theme.RarityEpicDark
import com.apexdex.app.ui.theme.RarityEpicLight
import com.apexdex.app.ui.theme.RarityLegendaryDark
import com.apexdex.app.ui.theme.RarityLegendaryLight
import com.apexdex.app.ui.theme.RarityRareDark
import com.apexdex.app.ui.theme.RarityRareLight

fun rarityIndicatorColor(rarity: VehicleRarity, isDark: Boolean): Color = when (rarity) {
    VehicleRarity.COMMON -> if (isDark) RarityCommonDark else RarityCommonLight
    VehicleRarity.RARE -> if (isDark) RarityRareDark else RarityRareLight
    VehicleRarity.EPIC -> if (isDark) RarityEpicDark else RarityEpicLight
    VehicleRarity.LEGENDARY -> if (isDark) RarityLegendaryDark else RarityLegendaryLight
}

@Composable
fun RarityBadge(
    rarity: VehicleRarity,
    modifier: Modifier = Modifier
) {
    val colors = ApexDexThemeTokens.colors
    val dotColor = rarityIndicatorColor(rarity, colors.isDark)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = colors.surfaceSecondary,
        border = BorderStroke(1.dp, colors.borderSubtle)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(dotColor, CircleShape)
            )
            Text(
                text = rarity.labelPt.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary
            )
        }
    }
}
