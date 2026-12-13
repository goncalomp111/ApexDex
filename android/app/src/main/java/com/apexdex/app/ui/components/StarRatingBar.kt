package com.apexdex.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.apexdex.app.ui.theme.ApexDexThemeTokens
import com.apexdex.app.ui.theme.StatusWarning
import com.apexdex.app.ui.theme.TabularMetricStyle
import java.util.Locale

@Composable
fun StarRatingBar(
    rating: Double,
    ratingsCount: Int? = null,
    starSize: Dp = 16.dp,
    interactive: Boolean = false,
    onRatingSelected: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = ApexDexThemeTokens.colors
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        for (star in 1..5) {
            val filled = rating >= star - 0.3
            Icon(
                imageVector = if (filled) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = if (interactive) "$star estrelas" else null,
                tint = if (filled) StatusWarning else colors.textSecondary.copy(alpha = 0.45f),
                modifier = Modifier
                    .size(starSize)
                    .then(
                        if (interactive && onRatingSelected != null) {
                            Modifier.clickable { onRatingSelected(star) }
                        } else {
                            Modifier
                        }
                    )
            )
        }
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = String.format(Locale.US, "%.1f", rating) +
                if (ratingsCount != null) " ($ratingsCount)" else "",
            style = TabularMetricStyle,
            color = colors.textSecondary
        )
    }
}
