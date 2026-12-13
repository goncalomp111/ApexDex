package com.apexdex.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Landscape
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.TwoWheeler
import androidx.compose.ui.graphics.vector.ImageVector
import com.apexdex.app.R
import com.apexdex.app.data.model.ContentCategory

/**
 * Recurso drawable padrão para cada categoria quando a publicação não inclui fotografia.
 * Pode ser substituído diretamente por ficheiros JPG/PNG em `res/drawable/` com o mesmo nome:
 * - `default_road_trip`
 * - `default_car_spotting`
 * - `default_moto_spotting`
 * - `default_scenic_spot`
 */
@DrawableRes
fun categoryDefaultDrawableRes(category: ContentCategory): Int = when (category) {
    ContentCategory.ROAD_TRIP -> R.drawable.default_road_trip
    ContentCategory.CAR_SPOTTING -> R.drawable.default_car_spotting
    ContentCategory.MOTO_SPOTTING -> R.drawable.default_moto_spotting
    ContentCategory.SCENIC_SPOT -> R.drawable.default_scenic_spot
}

fun categoryIconVector(category: ContentCategory): ImageVector = when (category) {
    ContentCategory.ROAD_TRIP -> Icons.Outlined.Route
    ContentCategory.CAR_SPOTTING -> Icons.Outlined.DirectionsCar
    ContentCategory.MOTO_SPOTTING -> Icons.Outlined.TwoWheeler
    ContentCategory.SCENIC_SPOT -> Icons.Outlined.Landscape
}
