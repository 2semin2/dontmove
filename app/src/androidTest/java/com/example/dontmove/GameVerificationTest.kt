package com.example.dontmove

import android.os.SystemClock
import android.util.Log
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.io.File

class GameVerificationTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    // Compose의 프레임 시간과 실제 SystemClock을 함께 진행시킨다.
    private fun pump(milliseconds: Long) {
        val end = SystemClock.elapsedRealtime() + milliseconds
        while (SystemClock.elapsedRealtime() < end) {
            rule.mainClock.advanceTimeBy(16)
            SystemClock.sleep(16)
        }
        rule.waitForIdle()
    }

    private fun start() {
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("게임 시작").performClick()
        pump(3800)
        rule.onNodeWithText("길게 눌러 이동하기").assertExists()
    }

    private fun screenshot(name: String) {
        val instrumentation = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
        val image = instrumentation.uiAutomation.takeScreenshot()
        val folder = File(instrumentation.targetContext.getExternalFilesDir(null), "verification")
        folder.mkdirs()
        File(folder, "$name.png").outputStream().use {
            image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        image.recycle()
    }

    @Test fun observeTimerAndPause() {
        start()
        pump(4200)
        screenshot("playing")
        rule.onNodeWithText("일시정지").performClick()
        pump(150)
        rule.onNodeWithText("계속하기").assertExists()
        val frozen = rule.onNode(hasText("남은 시간", substring = true)).fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].toString()
        screenshot("paused")
        pump(1500)
        val after = rule.onNode(hasText("남은 시간", substring = true)).fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].toString()
        assertEquals("일시정지 중 남은 시간 유지", frozen, after)
        rule.onNodeWithText("계속하기").performClick()
        pump(2200)
        rule.onNodeWithText("메인 화면으로").performClick()
        pump(700)
        rule.onNodeWithText("게임 시작").assertExists()
        Log.d("DontMove_Verification", "PASS timer observation, pause freeze, resume, screen exit")
    }

    @Test fun countdownPauseAndRestart() {
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("게임 시작").performClick()
        pump(350)
        val before = rule.onNode(hasText("시작까지", substring = true)).fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].toString()
        rule.onNodeWithText("일시정지").performClick()
        pump(150)
        pump(1800)
        rule.onNodeWithText("계속하기").assertExists()
        rule.onNodeWithText("계속하기").performClick()
        pump(100)
        val after = rule.onNode(hasText("시작까지", substring = true)).fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].toString()
        assertEquals("재개 직후 카운트다운 값 유지", before, after)
        rule.onNodeWithText("일시정지").performClick()
        pump(100)
        rule.onNodeWithText("다시 시작").performClick()
        pump(150)
        rule.onNodeWithText("준비 · 3").assertExists()
        pump(3800)
        rule.onNodeWithText("길게 눌러 이동하기").assertExists()
        Log.d("DontMove_Verification", "PASS countdown freeze and fresh restart")
    }

    @Test fun caughtAndWinResultRestart() {
        start()
        // 술래가 돌아볼 때 접근성 클릭도 같은 패배 판정을 거치는지 확인한다.
        val limit = SystemClock.elapsedRealtime() + 5000
        while (rule.onAllNodes(hasText("이동 금지", substring = true)).fetchSemanticsNodes().isEmpty()) {
            check(SystemClock.elapsedRealtime() < limit)
            pump(100)
        }
        rule.onNodeWithText("길게 눌러 이동하기").performSemanticsAction(SemanticsActions.OnClick)
        pump(150)
        rule.onNodeWithText("패배").assertExists()
        screenshot("caught")
        rule.onNodeWithText("다시 시작").performClick()
        pump(150)
        rule.onNodeWithText("준비 · 3").assertExists()
        pump(3800)
        // 접근성 한 걸음 입력 34회로 결승선 판정과 결과 중복 방지를 검사한다.
        repeat(34) {
            rule.onNodeWithText("길게 눌러 이동하기").performSemanticsAction(SemanticsActions.OnClick)
        }
        pump(150)
        rule.onNodeWithText("승리!").assertExists()
        screenshot("win")
        rule.onNodeWithText("메인 화면으로").performClick()
        pump(150)
        rule.onNodeWithText("게임 시작").assertExists()
        Log.d("DontMove_Verification", "PASS caught result, restart, accessibility-step win, main return")
    }
    @Test fun backgroundPauseAndTouchRelease() {
        start()
        rule.onNodeWithText("길게 눌러 이동하기").performTouchInput { down(center) }
        pump(250)
        rule.onNodeWithText("이동 중 · 손을 떼면 정지").performTouchInput { up() }
        pump(100)
        val stopped = rule.onNode(hasText("%", substring = true)).fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].toString()
        pump(200)
        assertEquals(stopped, rule.onNode(hasText("%", substring = true)).fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].toString())
        rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
        pump(1200)
        rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        pump(150)
        rule.onNodeWithText("계속하기").assertExists()
        screenshot("background-paused")
        Log.d("DontMove_Verification", "PASS real touch release and lifecycle background pause")
    }
    @Test fun timeoutWithoutMovement() {
        start()
        pump(31_000)
        rule.onNodeWithText("패배").assertExists()
        rule.onNodeWithText("패배 · 제한 시간이 끝났어요").assertExists()
        screenshot("timeout")
        Log.d("DontMove_Verification", "PASS 30-second timeout without movement")
    }
    @Test fun repeatedPauseResume() {
        start()
        repeat(3) {
            rule.onNodeWithText("일시정지").performClick()
            pump(100)
            val frozen = rule.onNode(hasText("남은 시간", substring = true)).fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].toString()
            pump(300)
            assertEquals(frozen, rule.onNode(hasText("남은 시간", substring = true)).fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].toString())
            rule.onNodeWithText("계속하기").performClick()
            pump(300)
        }
        rule.onNodeWithText("메인 화면으로").performClick()
        pump(300)
        Log.d("DontMove_Verification", "PASS three pause-resume cycles and exit")
    }
}