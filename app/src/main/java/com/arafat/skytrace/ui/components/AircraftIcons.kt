package com.arafat.skytrace.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.arafat.skytrace.R
import com.arafat.skytrace.data.model.AircraftCategory

object AircraftIcons {

    private val quadJetCodes = setOf(
        "A388", "B741", "B742", "B743", "B744", "B748", "B74F", "B74S", "B74R",
        "A342", "A343", "A345", "A346", "IL96", "IL86", "A124", "A400", "C17", "IL76", "B703"
    )

    private val militaryCodes = setOf(
        "F16", "F15", "F18", "F22", "F35", "EUFI", "RFAL", "SU27", "SU30", "SU35", "MG29", "MIR2", "TEJA", "M346"
    )

    @DrawableRes
    fun drawableFor(
        category: AircraftCategory,
        icaoTypeCode: String? = null,
        openSkyCategory: Int? = null
    ): Int {
        val code = icaoTypeCode?.trim()?.uppercase().orEmpty()
        if (code in quadJetCodes) return R.drawable.ic_ac_quadjet
        if (code in militaryCodes) return R.drawable.ic_ac_military

        return when (openSkyCategory) {
            9 -> R.drawable.ic_ac_glider
            14 -> R.drawable.ic_ac_drone
            7 -> R.drawable.ic_ac_military
            else -> when (category) {
                AircraftCategory.WIDEBODY -> R.drawable.ic_ac_widebody
                AircraftCategory.NARROWBODY -> R.drawable.ic_ac_narrowbody
                AircraftCategory.CARGO -> R.drawable.ic_ac_cargo
                AircraftCategory.REGIONAL -> R.drawable.ic_ac_regional
                AircraftCategory.BUSINESS -> R.drawable.ic_ac_bizjet
                AircraftCategory.HELICOPTER -> R.drawable.ic_ac_helicopter
                AircraftCategory.LIGHT_GA -> R.drawable.ic_ac_light_ga
                else -> R.drawable.ic_ac_narrowbody
            }
        }
    }

    fun accentFor(category: AircraftCategory): Color = when (category) {
        AircraftCategory.WIDEBODY -> Color(0xFF818CF8)   // Indigo
        AircraftCategory.NARROWBODY -> Color(0xFF0EA5E9) // Sky Blue
        AircraftCategory.CARGO -> Color(0xFFF59E0B)      // Amber
        AircraftCategory.REGIONAL -> Color(0xFF10B981)   // Emerald
        AircraftCategory.BUSINESS -> Color(0xFF38BDF8)   // Cyan
        AircraftCategory.HELICOPTER -> Color(0xFFF43F5E) // Rose
        AircraftCategory.LIGHT_GA -> Color(0xFF2DD4BF)   // Teal
        else -> Color(0xFF94A3B8)                        // Slate
    }
}
