package com.curlyahn.dotverse.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Navy = Color(0xFF2F4B7C)
private val Gold = Color(0xFFF2C14E)

private val Light = lightColorScheme(
    primary = Navy, onPrimary = Color.White,
    secondary = Color(0xFF8A6D1F), secondaryContainer = Color(0xFFFFF1C9),
    primaryContainer = Color(0xFFDCE4F5), onPrimaryContainer = Color(0xFF0E2245),
    background = Color(0xFFFBFAF7), surface = Color(0xFFFBFAF7)
)
private val Dark = darkColorScheme(
    primary = Color(0xFFAFC3EA), onPrimary = Color(0xFF0E2245),
    secondary = Gold, secondaryContainer = Color(0xFF4A3B10),
    primaryContainer = Color(0xFF203760), onPrimaryContainer = Color(0xFFDCE4F5)
)

@Composable
fun DotVerseTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}
