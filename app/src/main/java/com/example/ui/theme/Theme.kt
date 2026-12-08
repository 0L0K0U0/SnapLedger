package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = EmeraldOnPrimary,
    primaryContainer = EmeraldPrimaryContainer,
    onPrimaryContainer = EmeraldOnPrimaryContainer,
    secondary = AmberSecondary,
    onSecondary = AmberOnSecondary,
    secondaryContainer = AmberSecondaryContainer,
    onSecondaryContainer = AmberOnSecondaryContainer,
    tertiary = SlateTertiary,
    onTertiary = SlateOnTertiary,
    tertiaryContainer = SlateTertiaryContainer,
    onTertiaryContainer = SlateOnTertiaryContainer,
    background = WarmBackground,
    onBackground = WarmOnBackground,
    surface = WarmSurface,
    onSurface = WarmOnSurface,
    surfaceVariant = WarmSurfaceVariant,
    onSurfaceVariant = WarmOnSurfaceVariant,
    surfaceContainerLowest = WarmSurfaceContainerLowest,
    surfaceContainerLow = WarmSurfaceContainerLow,
    surfaceContainer = WarmSurfaceContainer,
    surfaceContainerHigh = WarmSurfaceContainerHigh,
    surfaceContainerHighest = WarmSurfaceContainerHighest,
    outline = WarmOutline,
    outlineVariant = WarmOutlineVariant
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkEmeraldPrimary,
    onPrimary = DarkEmeraldOnPrimary,
    primaryContainer = DarkEmeraldPrimaryContainer,
    onPrimaryContainer = DarkEmeraldOnPrimaryContainer,
    secondary = DarkAmberSecondary,
    onSecondary = DarkAmberOnSecondary,
    secondaryContainer = DarkAmberSecondaryContainer,
    onSecondaryContainer = DarkAmberOnSecondaryContainer,
    tertiary = DarkSlateTertiary,
    onTertiary = DarkSlateOnTertiary,
    tertiaryContainer = DarkSlateTertiaryContainer,
    onTertiaryContainer = DarkSlateOnTertiaryContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant
)

@Immutable
data class FinanceSemanticColors(
    val expense: Color,
    val expenseContainer: Color,
    val onExpenseContainer: Color,
    val income: Color,
    val incomeContainer: Color,
    val onIncomeContainer: Color,
    val transfer: Color,
    val transferContainer: Color,
    val onTransferContainer: Color,
    val pending: Color,
    val pendingContainer: Color,
    val onPendingContainer: Color,
    val heroCardBg: Color,
    val heroGradientStart: Color,
    val heroGradientEnd: Color,
    val heroSubCardBg: Color,
    val heroHighlight: Color,
    val heroContentPrimary: Color,
    val heroContentSecondary: Color,
    val heroExpense: Color,
    val heroIncome: Color
)

private val LightFinanceSemanticColors = FinanceSemanticColors(
    expense = ExpenseRed,
    expenseContainer = ExpenseContainer,
    onExpenseContainer = OnExpenseContainer,
    income = IncomeGreen,
    incomeContainer = IncomeContainer,
    onIncomeContainer = OnIncomeContainer,
    transfer = TransferBlue,
    transferContainer = TransferContainer,
    onTransferContainer = OnTransferContainer,
    pending = PendingAmber,
    pendingContainer = PendingContainer,
    onPendingContainer = OnPendingContainer,
    heroCardBg = LightHeroCardBg,
    heroGradientStart = LightHeroGradientStart,
    heroGradientEnd = LightHeroGradientEnd,
    heroSubCardBg = LightHeroSubCardBg,
    heroHighlight = LightHeroHighlight,
    heroContentPrimary = LightHeroContentPrimary,
    heroContentSecondary = LightHeroContentSecondary,
    heroExpense = LightHeroExpense,
    heroIncome = LightHeroIncome
)

private val DarkFinanceSemanticColors = FinanceSemanticColors(
    expense = DarkExpenseRed,
    expenseContainer = DarkExpenseContainer,
    onExpenseContainer = DarkOnExpenseContainer,
    income = DarkIncomeGreen,
    incomeContainer = DarkIncomeContainer,
    onIncomeContainer = DarkOnIncomeContainer,
    transfer = DarkTransferBlue,
    transferContainer = DarkTransferContainer,
    onTransferContainer = DarkOnTransferContainer,
    pending = DarkPendingAmber,
    pendingContainer = DarkPendingContainer,
    onPendingContainer = DarkOnPendingContainer,
    heroCardBg = DarkHeroCardBg,
    heroGradientStart = DarkHeroGradientStart,
    heroGradientEnd = DarkHeroGradientEnd,
    heroSubCardBg = DarkHeroSubCardBg,
    heroHighlight = DarkHeroHighlight,
    heroContentPrimary = DarkHeroContentPrimary,
    heroContentSecondary = DarkHeroContentSecondary,
    heroExpense = DarkHeroExpense,
    heroIncome = DarkHeroIncome
)

val LocalFinanceColors = staticCompositionLocalOf { LightFinanceSemanticColors }

object AppCorners {
    val Unified = 28.dp
    val Badge = Unified
    val Control = Unified
    val Card = Unified
    val Hero = Unified

    val UnifiedShape = RoundedCornerShape(Unified)
    val BadgeShape = UnifiedShape
    val ControlShape = UnifiedShape
    val CardShape = UnifiedShape
    val HeroShape = UnifiedShape
}

val AppShapes = Shapes(
    extraSmall = AppCorners.UnifiedShape,
    small = AppCorners.UnifiedShape,
    medium = AppCorners.UnifiedShape,
    large = AppCorners.UnifiedShape,
    extraLarge = AppCorners.UnifiedShape
)

@Composable
fun SuishoujiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val financeColors = if (darkTheme) DarkFinanceSemanticColors else LightFinanceSemanticColors

    CompositionLocalProvider(LocalFinanceColors provides financeColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
