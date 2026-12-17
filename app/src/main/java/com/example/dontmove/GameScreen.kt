package com.example.dontmove

import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.random.Random

@Composable
fun GameScreen(onBackToMain: () -> Unit, modifier: Modifier = Modifier) {
    // 0은 출발선, 1은 결승선이다. 화면의 실제 크기와 이동 상태를 분리한다.
    var playerPosition by remember { mutableStateOf(0f) }
    var isMoving by remember { mutableStateOf(false) }
    // false는 나무를 보는 뒷모습, true는 플레이어를 보는 앞모습이다.
    var isSeekerLooking by remember { mutableStateOf(false) }
    val reachedFinish = playerPosition >= 1f

    // 방향 자체를 key로 쓰지 않아 방향 전환마다 코루틴이 재시작되지 않는다.
    // 이동 버튼과 독립적으로 실행되며 결승선 도착 또는 화면 이탈 시 멈춘다.
    LaunchedEffect(reachedFinish) {
        if (reachedFinish) return@LaunchedEffect
        val tag = "DontMove_Seeker"
        isSeekerLooking = false
        Log.d(tag, "START looking=$isSeekerLooking")
        try {
            while (isActive) {
                // 이동 가능 시간은 1.5~3초, 이동 금지 시간은 1~2초다.
                val waitMillis = if (isSeekerLooking) {
                    Random.nextLong(1000L, 2001L)
                } else {
                    Random.nextLong(1500L, 3001L)
                }
                Log.d(tag, "WAIT looking=$isSeekerLooking durationMs=$waitMillis")
                delay(waitMillis)
                if (playerPosition >= 1f) break
                isSeekerLooking = !isSeekerLooking
                Log.d(tag, "TURN looking=$isSeekerLooking")
            }
        } catch (cancelled: CancellationException) {
            Log.d(tag, "CANCELLED looking=$isSeekerLooking")
            throw cancelled
        } finally {
            Log.d(tag, "END looking=$isSeekerLooking")
        }
    }

    // 누름 상태가 바뀌면 이전 작업을 취소한다. 화면 이탈 시에도 자동 취소된다.
    LaunchedEffect(isMoving) {
        if (!isMoving) return@LaunchedEffect
        val tag = "DontMove_Movement"
        Log.d(tag, "START position=$playerPosition")
        try {
            var previousTime = SystemClock.elapsedRealtime()
            var lastLogTime = previousTime
            while (isActive && playerPosition < 1f) {
                delay(16)
                if (!isMoving) break
                val now = SystemClock.elapsedRealtime()
                // 실제 경과 시간을 이용해 기기 속도에 따른 이동 속도 차이를 줄인다.
                val elapsedSeconds = (now - previousTime).coerceAtMost(100L) / 1000f
                previousTime = now
                playerPosition = (playerPosition + elapsedSeconds * 0.12f).coerceIn(0f, 1f)
                if (now - lastLogTime >= 250L) {
                    Log.d(tag, "TICK position=$playerPosition")
                    lastLogTime = now
                }
            }
        } catch (cancelled: CancellationException) {
            Log.d(tag, "CANCELLED position=$playerPosition")
            throw cancelled
        } finally {
            Log.d(tag, "END position=$playerPosition")
        }
    }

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
        Text(
            text = when {
                reachedFinish -> "결승선 도착 · 이동 연습 완료"
                isSeekerLooking -> "● 이동 금지 · 술래가 보고 있어요!"
                else -> "● 이동 가능 · 술래가 나무를 보고 있어요"
            },
            color = if (!reachedFinish && isSeekerLooking) Color(0xFFB3261E) else Color(0xFF237538),
            style = MaterialTheme.typography.labelLarge
        )
        GameField(
            playerPosition = playerPosition,
            isSeekerLooking = isSeekerLooking,
            modifier = Modifier.fillMaxWidth().weight(1f)
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("출발선 → 결승선", style = MaterialTheme.typography.labelMedium)
            Text("${(playerPosition * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
        }
        // onPress는 누르는 즉시 시작하고, 손을 떼거나 제스처가 취소되면 반드시 정지한다.
        Surface(
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                .semantics {
                    role = Role.Button
                    onClick(label = "한 걸음 이동") {
                        playerPosition = (playerPosition + 0.03f).coerceAtMost(1f)
                        true
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(onPress = {
                        isMoving = true
                        try {
                            tryAwaitRelease()
                        } finally {
                            isMoving = false
                        }
                    })
                },
            shape = MaterialTheme.shapes.medium,
            color = if (isMoving) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
            contentColor = if (isMoving) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onPrimary
        ) {
            Box(Modifier.padding(16.dp), contentAlignment = Alignment.Center) {
                Text(if (reachedFinish) "결승선 도착!" else if (isMoving) "이동 중 · 손을 떼면 정지" else "길게 눌러 이동하기")
            }
        }
        Text("술래 전환 연습 · 적발 판정과 타이머는 다음 단계에서 추가", style = MaterialTheme.typography.labelSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(onClick = { isMoving = false; playerPosition = 0f }) { Text("처음 위치로") }
            TextButton(onClick = { isMoving = false; onBackToMain() }) { Text("메인 화면으로") }
        }
    }
}