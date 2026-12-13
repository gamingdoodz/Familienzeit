package de.gamingdoodz.familienzeit.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween

/** Gemeinsame, weiche Animationen für die ganze App. */
object Bewegung {
    private val Weich = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    const val DAUER = 350

    fun <T> weich(dauer: Int = DAUER): FiniteAnimationSpec<T> = tween(dauer, easing = Weich)
}
