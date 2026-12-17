package com.example.dontmove

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

// 2단계에서는 화면 배치만 구성한다. 게임 상태와 코루틴은 이후 단계에서 추가한다.
@Composable
fun GameScreen(onBackToMain: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("dontmove", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("남은 시간  00:30", style = MaterialTheme.typography.titleMedium)
            OutlinedButton(onClick = {}, enabled = false) { Text("일시정지") }
        }
        Text("● 이동 가능", color = Color(0xFF237538))
        // 화면 높이에 맞춰 운동장이 남은 공간을 차지한다.
        Column(
            modifier = Modifier.fillMaxWidth().weight(1f).background(Color(0xFFF0DFC0)).padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("나무", color = Color(0xFF315C2B))
            Text("술래", color = Color(0xFF553629))
            HorizontalDivider(modifier = Modifier.padding(top = 8.dp), color = Color(0xFF553629))
            Text("결승선", color = Color(0xFF553629))
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("운동장", color = Color(0xFF795B3B))
            }
            Text("플레이어", color = Color(0xFF234C89), fontWeight = FontWeight.Bold)
            HorizontalDivider(modifier = Modifier.padding(top = 8.dp), color = Color(0xFF553629))
            Text("출발선", color = Color(0xFF553629))
        }
        Button(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) { Text("이동하기") }
        Text("기본 화면 미리보기 · 게임 동작은 다음 단계에서 추가", style = MaterialTheme.typography.labelSmall)
        TextButton(onClick = onBackToMain) { Text("메인 화면으로") }
    }
}