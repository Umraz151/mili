package com.mili.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import com.mili.app.ui.MiliRoot
import com.mili.app.ui.MiliTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent {
            var themeMode by remember { mutableStateOf(Graph.prefs.themeMode) }
            MiliTheme(themeMode) {
                MiliRoot(
                    themeMode = themeMode,
                    onThemeChange = { mode ->
                        themeMode = mode
                        Graph.prefs.themeMode = mode
                    },
                    startAt = intent?.getStringExtra("mili_screen")
                )
            }
        }
    }
}
