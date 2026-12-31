package com.swordfish.libretrodroid.session

import android.graphics.RectF

/** A piece of the game picture and its place on the surface, both as fractions from the top left corner. */
data class ScreenRegion(
    val source: RectF,
    val destination: RectF,
)
