package com.example.ui.theme

import androidx.compose.runtime.compositionLocalOf

/**
 * When true (Ultra Fast Home or Gaming performance mode), DeviceGuard skips
 * ambient radial glow draws and decorative animations so rendering is maximally lean.
 */
val LocalFastHomeMode = compositionLocalOf { false }
