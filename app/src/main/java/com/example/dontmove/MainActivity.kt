package com.example.dontmove

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.example.dontmove.ui.theme.DontmoveTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DontmoveTheme {
                DontMoveApp()
            }
        }
    }
}

// 상위 컴포저블이 화면 상태를 소유하고 하위 화면에는 이벤트를 전달한다.
@Composable
fun DontMoveApp() {
    var currentScreen by remember { mutableStateOf("main") }

    BackHandler(enabled = currentScreen == "game") {
        currentScreen = "main"
    }

    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        val screenModifier = Modifier.fillMaxSize().padding(innerPadding)
        when (currentScreen) {
            "main" -> MainScreen(
                onStartGame = { currentScreen = "game" },
                modifier = screenModifier
            )
            "game" -> GameScreen(
                onBackToMain = { currentScreen = "main" },
                modifier = screenModifier
            )
        }
    }
}