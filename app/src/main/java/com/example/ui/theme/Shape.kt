package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),   // method badge
    small = RoundedCornerShape(12.dp),       // segment item
    medium = RoundedCornerShape(16.dp),      // buttons, code block, tiles, segmented control
    large = RoundedCornerShape(18.dp),       // cards
    extraLarge = RoundedCornerShape(28.dp),  // bottom sheets, dialogs
)
