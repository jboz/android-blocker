package com.banan4.androidblocker

import android.graphics.drawable.Drawable

data class AppInfo(
    val packageName: String,
    val label: String,
    val icon: Drawable,
    val isSystem: Boolean,
    val usesInternet: Boolean,
    val canOpen: Boolean,
)
