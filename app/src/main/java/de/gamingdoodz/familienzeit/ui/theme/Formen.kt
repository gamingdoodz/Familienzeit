package de.gamingdoodz.familienzeit.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

// Weiche, runde Ecken.
internal val FamilienFormen = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/** Design „Klar“: knappe, ruhige Ecken. */
internal val KlareFormen = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp),
)

/** Gleiche Formen, alle Ecken um [mehr] dp runder (z. B. für das verspielte Design „Bunt“). */
internal fun Shapes.runder(mehr: Int) = Shapes(
    extraSmall = RoundedCornerShape((8 + mehr / 2).dp),
    small = RoundedCornerShape((12 + mehr / 2).dp),
    medium = RoundedCornerShape((16 + mehr).dp),
    large = RoundedCornerShape((24 + mehr).dp),
    extraLarge = RoundedCornerShape((32 + mehr).dp),
)
