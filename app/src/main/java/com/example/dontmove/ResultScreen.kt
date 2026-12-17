package com.example.dontmove

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// 게임 화면과 결과 화면이 공유하는 확정 결과. 결과 화면에서는 판정을 다시 하지 않는다.
enum class GameResult(val message: String) {
    WIN("승리! 결승선에 도착했어요"),
    CAUGHT("패배 · 술래가 볼 때 움직였어요"),
    TIMEOUT("패배 · 제한 시간이 끝났어요")
}

@Composable
fun ResultScreen(
    result: GameResult,
    onRestart: () -> Unit,
    onBackToMain: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isWin = result == GameResult.WIN
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
    ) {
        Text("dontmove", style = MaterialTheme.typography.titleLarge)
        Text(if (isWin) "CLEAR!" else "GAME OVER", fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.secondary)
        Surface(
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
            border = BorderStroke(3.dp, MaterialTheme.colorScheme.outline),
            shape = MaterialTheme.shapes.medium
        ) {
            GameField(
                playerPosition = if (isWin) 1f else 0.25f,
                isSeekerLooking = result == GameResult.CAUGHT,
                modifier = Modifier.height(160.dp)
            )
        }
        Text(
            text = if (isWin) "승리!" else "패배",
            fontSize = 42.sp,
            fontWeight = FontWeight.Black,
            color = if (isWin) Color(0xFF237538) else Color(0xFFB3261E)
        )
        Text("결과 일러스트", style = MaterialTheme.typography.labelSmall)
        Text(result.message, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            text = when (result) {
                GameResult.WIN -> "술래의 시선을 피해 무사히 도착했어요!"
                GameResult.CAUGHT -> "말풍선의 마지막 다가 나오면 이동 버튼에서 손을 떼세요."
                GameResult.TIMEOUT -> "술래가 나무를 볼 때 전진해 30초 안에 도착하세요."
            },
            textAlign = TextAlign.Center
        )
        Button(onClick = onRestart, modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().heightIn(min = 52.dp)) { Text("다시 시작") }
        OutlinedButton(onClick = onBackToMain, modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().heightIn(min = 52.dp)) { Text("메인 화면으로") }
    }
}