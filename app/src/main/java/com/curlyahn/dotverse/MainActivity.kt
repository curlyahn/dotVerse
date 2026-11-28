package com.curlyahn.dotverse

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.curlyahn.dotverse.ui.DotVerseNavHost
import com.curlyahn.dotverse.ui.theme.DotVerseTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as DotVerseApp
        setContent {
            DotVerseTheme {
                DotVerseNavHost(app)
            }
        }
    }
}
