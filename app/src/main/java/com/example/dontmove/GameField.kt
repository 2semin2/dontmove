package com.example.dontmove

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.min

// 이 컴포저블은 전달받은 위치를 그리기만 하고 게임 상태를 직접 변경하지 않는다.
@Composable
fun GameField(playerPosition: Float, isSeekerLooking: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier.semantics {
        contentDescription = (if (isSeekerLooking) "술래 앞모습, 이동 금지. " else "술래 뒷모습, 이동 가능. ") + "운동장. 위쪽 나무와 술래 아래 결승선, 아래쪽 출발선. 이동 진행률 ${(playerPosition * 100).toInt()}퍼센트"
    }) {
        val w = size.width
        val h = size.height
        val unit = min(w / 64f, h / 90f)
        val centerX = w / 2f
        val finishY = h * 0.36f
        val startY = h * 0.89f
        drawRect(Color(0xFFE4C992))
        // 잔디 테두리와 운동장의 작은 모래 알갱이도 사각형으로 그린다.
        drawRect(Color(0xFF6D9254), size = Size(w * 0.06f, h))
        drawRect(Color(0xFF6D9254), topLeft = Offset(w * 0.94f, 0f), size = Size(w * 0.06f, h))
        for (row in 0..17) {
            for (column in 0..9) {
                drawRect(
                    Color(0xFFC8AC76),
                    topLeft = Offset(w * (0.1f + column * 0.085f), h * (0.04f + row * 0.052f)),
                    size = Size(unit, unit)
                )
            }
        }
        // 나무 옆 울타리와 운동장 트랙을 그려 학교 운동장 분위기를 만든다.
        for (index in 0..12) {
            val x = w * (0.08f + index * 0.07f)
            drawRect(Color(0xFFB58A56), Offset(x, h * 0.08f), Size(unit, h * 0.08f))
        }
        drawRect(Color(0xFF926A43), Offset(w * 0.06f, h * 0.11f), Size(w * 0.88f, unit))
        for (lane in listOf(0.28f, 0.72f)) {
            drawRect(Color(0xFFF6E8C8), Offset(w * lane, finishY), Size(unit * 0.5f, startY - finishY))
        }
        drawPixelArt(treePixels, centerX, h * 0.025f, unit, treePalette)
        // 같은 위치에서 얼굴과 옷 무늬가 다른 도트를 선택해 앞뒤를 구별한다.
        val seekerPixels = if (isSeekerLooking) seekerFrontPixels else seekerBackPixels
        drawPixelArt(seekerPixels, centerX, h * 0.19f, unit, characterPalette)
        drawRect(Color.White, Offset(w * 0.06f, finishY), Size(w * 0.88f, unit * 2))
        // 결승선은 체크 무늬, 출발선은 흰색 실선으로 구별한다.
        for (index in 0..15) {
            drawRect(
                if (index % 2 == 0) Color(0xFF3C382E) else Color.White,
                Offset(w * 0.06f + index * w * 0.88f / 16, finishY),
                Size(w * 0.88f / 16, unit)
            )
        }
        drawRect(Color.White, Offset(w * 0.06f, startY), Size(w * 0.88f, unit * 2))
        // 발 위치를 선에 맞춘다. 정규화된 진행률 덕분에 모든 화면에서 같은 경로를 이동한다.
        val feetY = startY + (finishY - startY) * playerPosition.coerceIn(0f, 1f)
        // 위치 변화에 맞춰 두 발 모양을 교대한다. 별도의 애니메이션 코루틴은 필요 없다.
        val walkingPixels = if ((playerPosition * 70).toInt() % 2 == 0) playerPixels else playerStepPixels
        drawPixelArt(walkingPixels, centerX, feetY - walkingPixels.size * unit, unit, characterPalette)
    }
}

// 직접 만든 문자 격자를 도트로 변환한다. 점(.)은 투명한 칸이다.
private fun DrawScope.drawPixelArt(
    rows: List<String>, centerX: Float, top: Float, pixelSize: Float, palette: Map<Char, Color>
) {
    val left = centerX - rows.first().length * pixelSize / 2
    rows.forEachIndexed { y, row ->
        row.forEachIndexed { x, cell ->
            palette[cell]?.let { color ->
                drawRect(color, Offset(left + x * pixelSize, top + y * pixelSize), Size(pixelSize, pixelSize))
            }
        }
    }
}

private val characterPalette = mapOf(
    'H' to Color(0xFF382B26), 'S' to Color(0xFFF0BD8B),
    'B' to Color(0xFF356AB7), 'R' to Color(0xFFB95343),
    'P' to Color(0xFF303D54), 'W' to Color(0xFFF9EED4), 'E' to Color(0xFF191919)
)
private val treePalette = mapOf(
    'L' to Color(0xFF47753C), 'G' to Color(0xFF628F45), 'T' to Color(0xFF805131)
)
private val playerPixels = listOf(
    "..HHHH..", ".HHHHHH.", ".HSSSSH.", "..SSSS..",
    "..BBBB..", ".BBBBBB.", "S.BBBB.S", "S.BBBB.S",
    "..PPPP..", "..P..P..", "..P..P..", ".WW..WW."
)
private val playerStepPixels = playerPixels.dropLast(3) + listOf(
    ".PP..P..", ".P...PP.", ".WW...WW"
)
private val seekerFrontPixels = listOf(
    "..HHHH..", ".HHHHHH.", ".HSEESH.", "..SSSS..",
    "..RWWR..", ".RRWWRR.", "S.RRRR.S", "S.RRRR.S",
    "..PPPP..", "..P..P..", "..P..P..", ".WW..WW."
)
private val seekerBackPixels = listOf(
    "..HHHH..", ".HHHHHH.", ".HHHHHH.", "..HHHH..",
    "..RRRR..", ".RRRRRR.", "S.RRRR.S", "S.RRRR.S",
    "..PPPP..", "..P..P..", "..P..P..", ".WW..WW."
)
private val treePixels = listOf(
    ".....LLLLLL.....", "...LLGGGGLLLL...", "..LGGGGGGGGLLL..",
    ".LLGGGGGGGGGLLL.", "LLGGGGGGGGGGLLLL", "LLGGGGGGGGGLLLLL",
    ".LLLGGGGGGLLLLL.", "...LLLLLLLLLL...", "......TTTT......",
    "......TTTT......", "......TTTT......", ".....TTTTTT....."
)