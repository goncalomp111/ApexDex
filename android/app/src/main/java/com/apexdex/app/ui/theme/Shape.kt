package com.apexdex.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

// Formas editoriais consistentes (8.dp etiquetas/chips, 12.dp imagens/inputs/botões, 16.dp cartões)
val ApexDexShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),      // Etiquetas de categoria e chips
    medium = RoundedCornerShape(12.dp),    // Imagens, botões e campos de texto
    large = RoundedCornerShape(16.dp),     // Cartões editoriais e painéis
    extraLarge = RoundedCornerShape(20.dp) // Bottom sheets e modais
)
