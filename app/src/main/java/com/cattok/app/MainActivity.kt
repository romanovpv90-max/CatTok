
package com.cattok.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CatTokApp()
        }
    }
}

data class CatClip(
    val title: String,
    val description: String,
    val emoji: String
)

@Composable
fun CatTokApp() {

    val clips = listOf(
        CatClip("Кот дня", "Добро пожаловать в CatTok!", "🐈"),
        CatClip("Пушистый исследователь", "Скоро здесь появятся видео", "🐈‍⬛"),
        CatClip("Маленький проказник", "Только коты и ничего лишнего", "😺")
    )

    var current by remember { mutableIntStateOf(0) }
    var drag by remember { mutableFloatStateOf(0f) }

    val clip = clips[current]

    MaterialTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF090A0F))
                .pointerInput(current) {
                    detectVerticalDragGestures(
                        onVerticalDrag = { _, amount ->
                            drag += amount
                        },
                        onDragEnd = {
                            if (drag < -45f) {
                                current = (current + 1) % clips.size
                            }
                            if (drag > 45f) {
                                current =
                                    (current - 1 + clips.size) % clips.size
                            }
                            drag = 0f
                        }
                    )
                }
        ) {

            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(20.dp)
            ) {
                Text(
                    "CatTok",
                    color = Color.White,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Black
                )

                Text(
                    "Только коты. Ничего лишнего.",
                    color = Color.LightGray,
                    fontSize = 13.sp
                )
            }

            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(clip.emoji, fontSize = 90.sp)

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    clip.title,
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    clip.description,
                    color = Color.LightGray,
                    fontSize = 14.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    "Видео скоро появятся",
                    color = Color.Gray,
                    fontSize = 12.sp
                )
            }

            Text(
                "Свайп вверх / вниз",
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 30.dp),
                color = Color.LightGray,
                fontSize = 12.sp
            )
        }
    }
}
