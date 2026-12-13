package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class ZapChatPalette(
    val chatWallpaper: Color,
    val outgoingBubble: Color,
    val incomingBubble: Color,
    val tickRead: Color,
    val tickDelivered: Color,
    val mentionColor: Color,
    val liveGreen: Color,
    val subtleText: Color
)

val LocalZapPalette = staticCompositionLocalOf {
    ZapChatPalette(
        chatWallpaper = ChatWallpaperLight,
        outgoingBubble = OutgoingBubbleLight,
        incomingBubble = IncomingBubbleLight,
        tickRead = TickBlueRead,
        tickDelivered = TickGray,
        mentionColor = MentionAccent,
        liveGreen = LiveGreen,
        subtleText = TextSecondaryLight
    )
}

private val LightColorScheme = lightColorScheme(
    primary = EmeraldDeep,
    onPrimary = Color.White,
    primaryContainer = MintSoft,
    onPrimaryContainer = EmeraldDeep,
    secondary = MintElectric,
    onSecondary = Color(0xFF002116),
    secondaryContainer = SageSurfaceVariant,
    onSecondaryContainer = TextPrimaryLight,
    tertiary = MentionAccent,
    onTertiary = Color.White,
    background = IvoryCanvas,
    onBackground = TextPrimaryLight,
    surface = PureWhiteSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = SageSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    error = CoralAlert,
    onError = Color.White,
    outline = Color(0xFFD0D8D4)
)

private val DarkColorScheme = darkColorScheme(
    primary = MintElectric,
    onPrimary = Color(0xFF002116),
    primaryContainer = MintDarkContainer,
    onPrimaryContainer = MintSoft,
    secondary = EmeraldPrimary,
    onSecondary = Color.White,
    secondaryContainer = SlateElevated,
    onSecondaryContainer = TextPrimaryDark,
    tertiary = MentionAccent,
    onTertiary = Color.White,
    background = ObsidianCanvas,
    onBackground = TextPrimaryDark,
    surface = SlateSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = SlateElevated,
    onSurfaceVariant = TextSecondaryDark,
    error = CoralAlert,
    onError = Color.White,
    outline = Color(0xFF2A3942)
)

private val ZapShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun ZapLivreTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val zapPalette = if (darkTheme) {
        ZapChatPalette(
            chatWallpaper = ChatWallpaperDark,
            outgoingBubble = OutgoingBubbleDark,
            incomingBubble = IncomingBubbleDark,
            tickRead = TickBlueRead,
            tickDelivered = TickGray,
            mentionColor = Color(0xFF53BDEB),
            liveGreen = LiveGreen,
            subtleText = TextSecondaryDark
        )
    } else {
        ZapChatPalette(
            chatWallpaper = ChatWallpaperLight,
            outgoingBubble = OutgoingBubbleLight,
            incomingBubble = IncomingBubbleLight,
            tickRead = TickBlueRead,
            tickDelivered = TickGray,
            mentionColor = MentionAccent,
            liveGreen = LiveGreen,
            subtleText = TextSecondaryLight
        )
    }

    CompositionLocalProvider(LocalZapPalette provides zapPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = ZapShapes,
            content = content
        )
    }
}
