package com.example.dontmove

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun MainScreen(onStartGame: () -> Unit, modifier: Modifier = Modifier) {
    var showRules by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
    ) {
                Text("PLAYGROUND / 01", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
        Text("dontmove", fontSize = 42.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
        Text("무궁화꽃이 피었습니다", style = MaterialTheme.typography.titleMedium)
        Surface(
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
            border = BorderStroke(3.dp, MaterialTheme.colorScheme.outline),
            shape = MaterialTheme.shapes.medium
        ) {
            GameField(playerPosition = 0.1f, isSeekerLooking = false, modifier = Modifier.height(200.dp))
        }
        Text(
            "술래가 돌아보면 멈춰!\n30초 안에 결승선을 통과하세요.",
            textAlign = TextAlign.Center
        )
        Button(onClick = onStartGame, modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().heightIn(min = 52.dp)) {
            Text("게임 시작")
        }
        OutlinedButton(onClick = { showRules = true }, modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().heightIn(min = 52.dp)) {
            Text("게임 방법")
        }
    }

    if (showRules) {
        AlertDialog(
            onDismissRequest = { showRules = false },
            title = { Text("게임 방법") },
            text = {
                Text(
                    "1. 3초 카운트다운 후 게임이 시작됩니다.\n\n" +
                        "2. 술래가 나무를 바라보면 이동 버튼을 길게 눌러 전진하세요.\n\n" +
                        "3. 말풍선은 한 글자씩 나옵니다. 마지막 다가 나오면 손을 떼세요. 잠시 뒤 술래가 돌아보며 움직이면 패배합니다.\n\n" +
                        "4. 30초 안에 결승선에 도착하면 승리합니다.\n\n" +
                        "5. 일시정지 후 계속할 수 있습니다.",
                    modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())
                )
            },
            confirmButton = {
                TextButton(onClick = { showRules = false }) { Text("확인") }
            }
        )
    }
}