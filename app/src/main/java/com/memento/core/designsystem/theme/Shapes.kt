package com.memento.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val MementoShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(MementoDimens.CardCorner),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(MementoDimens.PillCorner),
)
