package com.example.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

data class LiquidGlassPalette(
    val fillBrush: Brush,
    val borderBrush: Brush,
    val ambientGlowColor: Color,
    val contentPrimary: Color,
    val contentSecondary: Color,
    val activePillColor: Color
)

@Composable
fun rememberHeroGlassPalette(
    transparencyPercent: Int,
    darkTheme: Boolean = isSystemInDarkTheme()
): LiquidGlassPalette {
    val clamped = transparencyPercent.coerceIn(0, 80)
    // 0% -> 1.0f (opaque), 35% -> 0.65f, 80% -> 0.20f
    val bgAlpha = (1f - clamped / 100f).coerceIn(0.20f, 1.0f)

    return remember(clamped, darkTheme) {
        val startColor = if (darkTheme) {
            Color(0xFF0C3E33).copy(alpha = bgAlpha)
        } else {
            Color(0xFF0C4E40).copy(alpha = bgAlpha)
        }
        val midColor = if (darkTheme) {
            Color(0xFF125445).copy(alpha = (bgAlpha * 0.96f).coerceIn(0.18f, 1.0f))
        } else {
            Color(0xFF156E5B).copy(alpha = (bgAlpha * 0.96f).coerceIn(0.18f, 1.0f))
        }
        val endColor = if (darkTheme) {
            Color(0xFF186A57).copy(alpha = (bgAlpha * 0.92f).coerceIn(0.18f, 1.0f))
        } else {
            Color(0xFF1B826B).copy(alpha = (bgAlpha * 0.92f).coerceIn(0.18f, 1.0f))
        }

        // Preserve sharp legibility when light-mode hero card becomes highly translucent (>52%)
        val useDarkInk = !darkTheme && clamped > 52
        val primaryInk = if (useDarkInk) Color(0xFF062E25) else Color.White
        val secondaryInk = if (useDarkInk) Color(0xFF154E41) else Color.White.copy(alpha = 0.84f)
        val pillColor = if (useDarkInk) {
            Color(0xFF0F5C4D).copy(alpha = 0.14f)
        } else {
            Color.White.copy(alpha = 0.15f)
        }

        val borderTop = if (darkTheme) {
            Color(0xFF9DF0D6).copy(alpha = 0.42f)
        } else {
            Color.White.copy(alpha = 0.65f)
        }
        val borderBottom = if (darkTheme) {
            Color(0xFF287562).copy(alpha = 0.28f)
        } else {
            Color(0xFF0F5C4D).copy(alpha = 0.25f)
        }

        LiquidGlassPalette(
            fillBrush = Brush.linearGradient(listOf(startColor, midColor, endColor)),
            borderBrush = Brush.linearGradient(listOf(borderTop, borderBottom)),
            ambientGlowColor = if (darkTheme) Color(0xFF1F7A63) else Color(0xFF4BB599),
            contentPrimary = primaryInk,
            contentSecondary = secondaryInk,
            activePillColor = pillColor
        )
    }
}

@Composable
fun rememberChromeGlassPalette(
    transparencyPercent: Int,
    darkTheme: Boolean = isSystemInDarkTheme()
): LiquidGlassPalette {
    val clamped = transparencyPercent.coerceIn(0, 80)
    val bgAlpha = (1f - clamped / 100f).coerceIn(0.20f, 1.0f)

    return remember(clamped, darkTheme) {
        val topTint = if (darkTheme) {
            Color(0xFF11332B).copy(alpha = bgAlpha)
        } else {
            Color(0xFFD9F2EA).copy(alpha = bgAlpha)
        }
        val bottomTint = if (darkTheme) {
            Color(0xFF18443A).copy(alpha = (bgAlpha * 0.95f).coerceIn(0.18f, 1.0f))
        } else {
            Color(0xFFEDF9F5).copy(alpha = (bgAlpha * 0.95f).coerceIn(0.18f, 1.0f))
        }

        val borderTop = if (darkTheme) {
            Color(0xFFA7F5DC).copy(alpha = 0.38f)
        } else {
            Color.White.copy(alpha = 0.85f)
        }
        val borderBottom = if (darkTheme) {
            Color(0xFF2B6B5A).copy(alpha = 0.30f)
        } else {
            Color(0xFF0F5C4D).copy(alpha = 0.24f)
        }

        val primaryInk = if (darkTheme) Color(0xFFE7F9F2) else Color(0xFF07382D)
        val secondaryInk = if (darkTheme) Color(0xFF9AC9BA) else Color(0xFF285F52)
        val pillColor = if (darkTheme) {
            Color(0xFF7AD9BD).copy(alpha = 0.22f)
        } else {
            Color(0xFF0F5C4D).copy(alpha = 0.14f)
        }

        LiquidGlassPalette(
            fillBrush = Brush.verticalGradient(listOf(topTint, bottomTint)),
            borderBrush = Brush.linearGradient(listOf(borderTop, borderBottom)),
            ambientGlowColor = if (darkTheme) Color(0xFF1B6553) else Color(0xFF6BC9AE),
            contentPrimary = primaryInk,
            contentSecondary = secondaryInk,
            activePillColor = pillColor
        )
    }
}

/**
 * Lightweight 120Hz-friendly emerald liquid glass container.
 * Only the subtle ambient background tint uses low-radius blur on API 31+ when translucent;
 * foreground text and icons remain completely unblurred and sharp.
 */
@Composable
fun LiquidGlassSurface(
    palette: LiquidGlassPalette,
    transparencyPercent: Int,
    shape: Shape = RoundedCornerShape(24.dp),
    elevation: Dp = 8.dp,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val useBackdropGlow = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && transparencyPercent > 0

    Box(
        modifier = modifier
            .shadow(elevation = elevation, shape = shape, clip = false, ambientColor = Color(0x220F5C4D), spotColor = Color(0x280F5C4D))
            .clip(shape)
    ) {
        if (useBackdropGlow) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = 0.16f }
                    .blur(8.dp)
                    .background(palette.ambientGlowColor)
            )
        }

        Box(
            modifier = Modifier
                .matchParentSize()
                .background(brush = palette.fillBrush, shape = shape)
                .border(width = 1.dp, brush = palette.borderBrush, shape = shape)
        )

        content()
    }
}
