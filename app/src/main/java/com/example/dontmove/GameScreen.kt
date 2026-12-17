package com.example.dontmove

import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.findViewTreeLifecycleOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlin.random.Random

// 띄어쓰기는 앞 음절에 붙여 빈 글자만 기다리는 구간이 생기지 않게 한다.
private val seekerChant = listOf("무", "궁", "화", "꽃", "이 ", "피", "었", "습", "니", "다")

@Composable
fun GameScreen(onBackToMain: () -> Unit, onGameFinished: (GameResult) -> Unit, modifier: Modifier = Modifier) {
    var session by remember { mutableStateOf(0) }
    // 재시작하면 이전 상태와 모든 LaunchedEffect를 함께 폐기한다.
    key(session) {
        GameSession(onBackToMain, onGameFinished, onRestart = { session += 1 }, modifier = modifier)
    }
}

@Composable
private fun GameSession(onBackToMain: () -> Unit, onGameFinished: (GameResult) -> Unit, onRestart: () -> Unit, modifier: Modifier) {
    // 상태는 이 화면에서 소유한다. Canvas에는 그리기에 필요한 값만 전달한다.
    var playerPosition by remember { mutableStateOf(0f) }
    var isMoving by remember { mutableStateOf(false) }
    var isSeekerLooking by remember { mutableStateOf(false) }
    var countdown by remember { mutableStateOf(3) }
    var remainingTime by remember { mutableStateOf(30) }
    var gameResult by remember { mutableStateOf<GameResult?>(null) }
    var deadlineMillis by remember { mutableStateOf(0L) }
    var isPaused by remember { mutableStateOf(false) }
    var pauseStartedMillis by remember { mutableStateOf(0L) }
    var countdownDeadline by remember { mutableStateOf(SystemClock.elapsedRealtime() + 1000L) }
    var seekerDeadline by remember { mutableStateOf(0L) }
    var chantLetterCount by remember { mutableStateOf(0) }
    val speechText = if (countdown == 0 && !isSeekerLooking) {
        seekerChant.take(chantLetterCount).joinToString("")
    } else ""
    val isRunning = countdown == 0 && gameResult == null && !isPaused

    // 코루틴과 입력에서 호출하는 순간의 상태를 읽어 결과의 중복 확정을 막는다.
    fun isPlaying() = countdown == 0 && gameResult == null && !isPaused

    fun finishGame(result: GameResult) {
        if (!isPlaying()) return
        gameResult = result
        isMoving = false
        Log.d("DontMove_Result", "RESULT=$result position=$playerPosition remaining=$remainingTime")
        // 상위 화면에 결과만 전달한다. 게임 화면이 사라지면 모든 작업이 취소된다.
        onGameFinished(result)
    }

    fun pauseGame(reason: String) {
        if (isPaused || gameResult != null) return
        val now = SystemClock.elapsedRealtime()
        if (countdown == 0 && now >= deadlineMillis) {
            remainingTime = 0
            finishGame(GameResult.TIMEOUT)
            return
        }
        pauseStartedMillis = now
        isMoving = false
        isPaused = true
        if (countdown == 0) remainingTime = ((deadlineMillis - now + 999L) / 1000L).toInt()
        Log.d("DontMove_Lifecycle", "PAUSE reason=$reason position=$playerPosition remaining=$remainingTime")
    }

    fun resumeGame() {
        if (!isPaused || gameResult != null) return
        val pausedDuration = SystemClock.elapsedRealtime() - pauseStartedMillis
        // 멈춘 시간만큼 마감 시각을 미뤄 초 단위 미만의 대기 시간까지 보존한다.
        countdownDeadline += pausedDuration
        if (deadlineMillis != 0L) deadlineMillis += pausedDuration
        if (seekerDeadline != 0L) seekerDeadline += pausedDuration
        isMoving = false
        isPaused = false
        Log.d("DontMove_Lifecycle", "RESUME pausedMs=$pausedDuration position=$playerPosition remaining=$remainingTime")
    }

    val view = LocalView.current
    val lifecycleOwner = checkNotNull(view.findViewTreeLifecycleOwner())
    var isAppResumed by remember { mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    // 교재 밖의 Lifecycle API: 앱을 가리거나 백그라운드로 보내도 즉시 일시정지한다.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    isAppResumed = false
                    pauseGame("APP_BACKGROUND")
                }
                Lifecycle.Event.ON_RESUME -> isAppResumed = true
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            Log.d("DontMove_Lifecycle", "SCREEN_DISPOSED")
        }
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

    LaunchedEffect(isPaused) {
        if (isPaused || countdown == 0) return@LaunchedEffect
        logGameCoroutine("DontMove_Countdown") {
            while (countdown > 0 && !isPaused) {
                Log.d("DontMove_Countdown", "TICK countdown=$countdown")
                delay((countdownDeadline - SystemClock.elapsedRealtime()).coerceAtLeast(0L))
                if (isPaused) break
                if (countdown == 1) deadlineMillis = SystemClock.elapsedRealtime() + 30_000L
                countdown -= 1
                countdownDeadline = SystemClock.elapsedRealtime() + 1000L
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
                if (seekerDeadline == 0L) {
                    val duration = if (isSeekerLooking) {
                        Random.nextLong(1000L, 2001L)
                    } else {
                        if (chantLetterCount == 0) {
                            chantLetterCount = 1
                            Log.d("DontMove_Seeker", "CHANT text=${seekerChant.take(chantLetterCount).joinToString("")}")
                        }
                        // 마지막 다도 먼저 보여 주고 0.4초 뒤에 돌아본다.
                        // 매 음절마다 새로 뽑는다. 이미 정한 예정 시각은 일시정지 후에도 보존한다.
                        if (chantLetterCount == seekerChant.size) 400L else Random.nextLong(100L, 501L)
                    }
                    seekerDeadline = SystemClock.elapsedRealtime() + duration
                }
                val waitMillis = (seekerDeadline - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                Log.d("DontMove_Seeker", "WAIT looking=$isSeekerLooking durationMs=$waitMillis")
                delay(waitMillis)
                if (!isPlaying()) break
                if (SystemClock.elapsedRealtime() >= deadlineMillis) {
                    remainingTime = 0
                    finishGame(GameResult.TIMEOUT)
                    break
                }
                seekerDeadline = 0L
                if (!isSeekerLooking && chantLetterCount < seekerChant.size) {
                    chantLetterCount += 1
                    Log.d("DontMove_Seeker", "CHANT text=${seekerChant.take(chantLetterCount).joinToString("")}")
                    continue
                }
                isSeekerLooking = !isSeekerLooking
                chantLetterCount = 0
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
        isPaused -> "일시정지 · 계속하기를 눌러 재개하세요"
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

    // 공간이 부족하거나 글자가 커지면 스크롤한다. 조작 버튼의 크기는 유지한다.
    BoxWithConstraints(modifier = modifier) {
    val fieldHeight = (maxHeight - 300.dp).coerceIn(300.dp, 680.dp)
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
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
            OutlinedButton(onClick = { pauseGame("BUTTON") }, enabled = !isPaused && gameResult == null) { Text("일시정지") }
        }
        Text(statusText, color = statusColor, style = MaterialTheme.typography.labelLarge)
        GameField(
            playerPosition = playerPosition,
            isSeekerLooking = isSeekerLooking,
            speechText = speechText,
            modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth().height(fieldHeight).border(3.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium).clip(MaterialTheme.shapes.medium)
        )
        LinearProgressIndicator(
            progress = { playerPosition },
            modifier = Modifier.fillMaxWidth().height(6.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("출발선 → 결승선", style = MaterialTheme.typography.labelMedium)
            Text("${(playerPosition * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
        }
        Surface(
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                .semantics(mergeDescendants = true) {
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
                    isPaused -> "일시정지"
                    countdown > 0 -> "준비 · $countdown"
                    isMoving -> "이동 중 · 손을 떼면 정지"
                    else -> "길게 눌러 이동하기"
                })
            }
        }
        TextButton(onClick = { isMoving = false; onBackToMain() }) { Text("메인 화면으로") }
    }

    } // BoxWithConstraints

    if (isPaused && gameResult == null) {
        AlertDialog(
            onDismissRequest = { /* 뒤로 가기와 바깥 터치로 자동 재개하지 않는다. */ },
            title = { Text("일시정지") },
            text = { Text("시간, 술래와 플레이어가 멈췄어요.\n재개한 뒤 이동 버튼을 다시 눌러주세요.") },
            confirmButton = {
                TextButton(onClick = { resumeGame() }, enabled = isAppResumed) { Text("계속하기") }
            },
            dismissButton = {
                Column {
                    TextButton(onClick = onRestart, enabled = isAppResumed) { Text("다시 시작") }
                    TextButton(onClick = onBackToMain) { Text("메인 화면으로") }
                }
            }
        )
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