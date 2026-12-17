package com.example.dontmove.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

// 게임의 운동장 색상을 시스템 배경화면과 무관하게 유지한다.
private val PlaygroundColors = lightColorScheme(
    primary = Color(0xFF365D40), onPrimary = Color(0xFFFFF8E7),
    secondary = Color(0xFF765432), onSecondary = Color.White,
    tertiary = Color(0xFF9A462E), onTertiary = Color.White,
    background = Color(0xFFF5EBD5), onBackground = Color(0xFF302E26),
    surface = Color(0xFFFFF8E7), onSurface = Color(0xFF302E26),
    surfaceVariant = Color(0xFFE4D7BB), onSurfaceVariant = Color(0xFF514C3E),
    outline = Color(0xFF8B795C), error = Color(0xFFB3261E)
)

@Composable
fun DontmoveTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PlaygroundColors,
        typography = Typography.copy(
            titleLarge = Typography.titleLarge.copy(fontFamily = FontFamily.Monospace),
            labelLarge = Typography.labelLarge.copy(fontFamily = FontFamily.Monospace)
        ),
        shapes = Shapes(
            extraSmall = CutCornerShape(2.dp), small = CutCornerShape(3.dp),
            medium = CutCornerShape(4.dp), large = CutCornerShape(6.dp),
            extraLarge = CutCornerShape(8.dp)
        ),
        content = content
    )
}