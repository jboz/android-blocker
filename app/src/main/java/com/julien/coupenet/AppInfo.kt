package com.julien.coupenet

import android.graphics.drawable.Drawable

data class AppInfo(
    val packageName: String,
    val label: String,
    val icon: Drawable,
    val isSystem: Boolean,
    val usesInternet: Boolean,
    val canOpen: Boolean,
)
