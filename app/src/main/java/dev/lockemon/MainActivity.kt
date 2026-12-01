package dev.lockemon

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import dev.lockemon.ui.AppNav
import dev.lockemon.ui.theme.LockemonTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { LockemonTheme { Surface { AppNav() } } }
    }
}
