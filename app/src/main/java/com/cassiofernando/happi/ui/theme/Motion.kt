package com.cassiofernando.happi.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring

val ExpressiveEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
val StandardEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
val ChipEasing = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)

const val PRESSED_SCALE = 0.96f

val PressSpring = spring<Float>(
    dampingRatio = Spring.DampingRatioMediumBouncy,
    stiffness = Spring.StiffnessMedium,
)
