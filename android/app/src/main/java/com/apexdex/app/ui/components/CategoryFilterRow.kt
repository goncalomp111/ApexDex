package com.apexdex.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.apexdex.app.data.model.ContentCategory
import com.apexdex.app.ui.theme.ApexDexThemeTokens

private data class CategoryFilterOption(
    val category: ContentCategory,
    val label: String,
    val icon: ImageVector
)

private val categoryFilterOptions = listOf(
    CategoryFilterOption(ContentCategory.ROAD_TRIP, "Rotas", categoryIconVector(ContentCategory.ROAD_TRIP)),
    CategoryFilterOption(ContentCategory.CAR_SPOTTING, "Carros", categoryIconVector(ContentCategory.CAR_SPOTTING)),
    CategoryFilterOption(ContentCategory.MOTO_SPOTTING, "Motas", categoryIconVector(ContentCategory.MOTO_SPOTTING)),
    CategoryFilterOption(ContentCategory.SCENIC_SPOT, "Spots", categoryIconVector(ContentCategory.SCENIC_SPOT))
)

@Composable
fun CategoryFilterRow(
    selectedCategory: ContentCategory?,
    onCategorySelected: (ContentCategory?) -> Unit,
    modifier: Modifier = Modifier,
    iconsOnly: Boolean = false
) {
    CategoryFilterRow(
        selectedCategories = setOfNotNull(selectedCategory),
        onToggleCategory = { toggled ->
            if (toggled == selectedCategory) onCategorySelected(null) else onCategorySelected(toggled)
        },
        modifier = modifier,
        iconsOnly = iconsOnly
    )
}

@Composable
fun CategoryFilterRow(
    selectedCategories: Set<ContentCategory>,
    onToggleCategory: (ContentCategory?) -> Unit,
    modifier: Modifier = Modifier,
    iconsOnly: Boolean = false
) {
    val colors = ApexDexThemeTokens.colors

    if (iconsOnly) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            categoryFilterOptions.forEach { option ->
                val selected = option.category in selectedCategories
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary else colors.surfaceSecondary,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else colors.borderSubtle
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clickable { onToggleCategory(option.category) }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = option.icon,
                            contentDescription = option.label,
                            tint = if (selected) MaterialTheme.colorScheme.onPrimary else colors.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    } else {
        LazyRow(
            modifier = modifier,
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(categoryFilterOptions, key = { it.category.name }) { option ->
                val selected = option.category in selectedCategories
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.background,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else colors.borderSubtle
                    ),
                    modifier = Modifier.clickable { onToggleCategory(option.category) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = option.icon,
                            contentDescription = option.label,
                            tint = if (selected) MaterialTheme.colorScheme.onPrimary else colors.textSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else colors.textPrimary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
