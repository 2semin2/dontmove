package com.example.dontmove

import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlin.random.Random

private enum class GameResult(val message: String) {
    WIN("승리! 결승선에 도착했어요"),
    CAUGHT("패배 · 술래가 볼 때 움직였어요"),
    TIMEOUT("패배 · 제한 시간이 끝났어요")
}

@Composable
fun GameScreen(onBackToMain: () -> Unit, modifier: Modifier = Modifier) {
    // 상태는 이 화면에서 소유한다. Canvas에는 그리기에 필요한 값만 전달한다.
    var playerPosition by remember { mutableStateOf(0f) }
    var isMoving by remember { mutableStateOf(false) }
    var isSeekerLooking by remember { mutableStateOf(false) }
    var countdown by remember { mutableStateOf(3) }
    var remainingTime by remember { mutableStateOf(30) }
    var gameResult by remember { mutableStateOf<GameResult?>(null) }
    var deadlineMillis by remember { mutableStateOf(0L) }
    val isRunning = countdown == 0 && gameResult == null

    // 코루틴과 입력에서 호출하는 순간의 상태를 읽어 결과의 중복 확정을 막는다.
    fun isPlaying() = countdown == 0 && gameResult == null

    fun finishGame(result: GameResult) {
        if (!isPlaying()) return
        gameResult = result
        isMoving = false
        Log.d("DontMove_Result", "RESULT=$result position=$playerPosition remaining=$remainingTime")
    }

    // 터치와 접근성 입력 모두 같은 이동 및 승패 판정을 거친다.
    fun advancePlayer(distance: Float) {
        if (!isPlaying()) return
        when {
            SystemClock.elapsedRealtime() >= deadlineMillis -> {
                remainingTime = 0
                finishGame(GameResult.TIMEOUT)
            }
            isSeekerLooking -> finishGame(GameResult.CAUGHT)
            else -> {
                playerPosition = (playerPosition + distance).coerceIn(0f, 1f)
                if (playerPosition >= 1f) finishGame(GameResult.WIN)
            }
        }
    }

    LaunchedEffect(Unit) {
        logGameCoroutine("DontMove_Countdown") {
            while (countdown > 0) {
                Log.d("DontMove_Countdown", "TICK countdown=$countdown")
                delay(1000)
                // 마지막 숫자가 끝나는 순간부터 제한 시간을 측정한다.
                if (countdown == 1) deadlineMillis = SystemClock.elapsedRealtime() + 30_000L
                countdown -= 1
            }
        }
    }

    LaunchedEffect(isRunning) {
        if (!isRunning) return@LaunchedEffect
        logGameCoroutine("DontMove_Timer") {
            while (isPlaying()) {
                // 실제 마감 시각과 비교하여 delay 지연이 누적되지 않도록 한다.
                val leftMillis = (deadlineMillis - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                remainingTime = ((leftMillis + 999L) / 1000L).toInt()
                Log.d("DontMove_Timer", "TICK remaining=$remainingTime")
                if (leftMillis == 0L) {
                    finishGame(GameResult.TIMEOUT)
                    break
                }
                delay(minOf(1000L, leftMillis))
            }
        }
    }

    LaunchedEffect(isRunning) {
        if (!isRunning) return@LaunchedEffect
        logGameCoroutine("DontMove_Seeker") {
            while (isPlaying()) {
                val waitMillis = if (isSeekerLooking) {
                    Random.nextLong(1000L, 2001L)
                } else {
                    Random.nextLong(1500L, 3001L)
                }
                Log.d("DontMove_Seeker", "WAIT looking=$isSeekerLooking durationMs=$waitMillis")
                delay(waitMillis)
                if (!isPlaying()) break
                if (SystemClock.elapsedRealtime() >= deadlineMillis) {
                    remainingTime = 0
                    finishGame(GameResult.TIMEOUT)
                    break
                }
                isSeekerLooking = !isSeekerLooking
                Log.d("DontMove_Seeker", "TURN looking=$isSeekerLooking")
                // 버튼을 누른 채 술래가 돌아보는 경우도 다음 이동 갱신을 기다리지 않고 판정한다.
                if (isSeekerLooking && isMoving) finishGame(GameResult.CAUGHT)
            }
        }
    }

    LaunchedEffect(isRunning, isMoving) {
        if (!isRunning || !isMoving) return@LaunchedEffect
        logGameCoroutine("DontMove_Movement") {
            var previousTime = SystemClock.elapsedRealtime()
            var lastLogTime = previousTime
            while (isPlaying() && isMoving) {
                delay(16)
                if (!isPlaying() || !isMoving) break
                val now = SystemClock.elapsedRealtime()
                val elapsedSeconds = (now - previousTime).coerceAtMost(100L) / 1000f
                previousTime = now
                advancePlayer(elapsedSeconds * 0.12f)
                if (now - lastLogTime >= 250L) {
                    Log.d("DontMove_Movement", "TICK position=$playerPosition")
                    lastLogTime = now
                }
            }
        }
    }

    val statusText = when {
        gameResult != null -> gameResult!!.message
        countdown > 0 -> "시작까지 $countdown · 준비하세요!"
        isSeekerLooking -> "● 이동 금지 · 술래가 보고 있어요!"
        else -> "● 이동 가능 · 술래가 나무를 보고 있어요"
    }
    val statusColor = when {
        gameResult == GameResult.CAUGHT || gameResult == GameResult.TIMEOUT -> Color(0xFFB3261E)
        countdown > 0 -> MaterialTheme.colorScheme.onSurface
        isRunning && isSeekerLooking -> Color(0xFFB3261E)
        else -> Color(0xFF237538)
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
            Text("남은 시간  00:${remainingTime.toString().padStart(2, '0')}", style = MaterialTheme.typography.titleMedium)
            OutlinedButton(onClick = {}, enabled = false) { Text("일시정지") }
        }
        Text(statusText, color = statusColor, style = MaterialTheme.typography.labelLarge)
        GameField(
            playerPosition = playerPosition,
            isSeekerLooking = isSeekerLooking,
            modifier = Modifier.fillMaxWidth().weight(1f)
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("출발선 → 결승선", style = MaterialTheme.typography.labelMedium)
            Text("${(playerPosition * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
        }
        Surface(
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                .semantics {
                    role = Role.Button
                    if (!isRunning) disabled()
                    onClick(label = "한 걸음 이동") {
                        if (isPlaying()) {
                            advancePlayer(0.03f)
                            true
                        } else false
                    }
                }
                // 진행 상태가 바뀌면 기존 누름 제스처도 취소하여 입력이 남지 않게 한다.
                .pointerInput(isRunning) {
                    detectTapGestures(onPress = {
                        if (isPlaying()) {
                            if (isSeekerLooking) {
                                advancePlayer(0f)
                            } else {
                                isMoving = true
                                try {
                                    tryAwaitRelease()
                                } finally {
                                    isMoving = false
                                }
                            }
                        }
                    })
                },
            shape = MaterialTheme.shapes.medium,
            color = when {
                !isRunning -> MaterialTheme.colorScheme.surfaceVariant
                isMoving -> MaterialTheme.colorScheme.tertiary
                else -> MaterialTheme.colorScheme.primary
            },
            contentColor = when {
                !isRunning -> MaterialTheme.colorScheme.onSurfaceVariant
                isMoving -> MaterialTheme.colorScheme.onTertiary
                else -> MaterialTheme.colorScheme.onPrimary
            }
        ) {
            Box(Modifier.padding(16.dp), contentAlignment = Alignment.Center) {
                Text(when {
                    gameResult != null -> "게임 종료"
                    countdown > 0 -> "준비 · $countdown"
                    isMoving -> "이동 중 · 손을 떼면 정지"
                    else -> "길게 눌러 이동하기"
                })
            }
        }
        TextButton(onClick = { isMoving = false; onBackToMain() }) { Text("메인 화면으로") }
    }
}

// 취소 예외는 다시 전달한다. 취소를 삼켜 종료 후에도 작업이 이어지는 일을 막는다.
private suspend fun logGameCoroutine(tag: String, block: suspend () -> Unit) {
    Log.d(tag, "START")
    try {
        block()
    } catch (cancelled: CancellationException) {
        Log.d(tag, "CANCELLED")
        throw cancelled
    } finally {
        Log.d(tag, "END")
    }
}