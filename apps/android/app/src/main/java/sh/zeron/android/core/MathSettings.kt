package sh.zeron.android.core

import android.content.SharedPreferences
import uniffi.zeron_core.MathFace

/**
 * How transcripts show LaTeX math, local to this phone (iOS `MathSettings`):
 * rendered in one of the core's six bundled faces or as its TeX source.
 */
data class MathSettings(
    val render: Boolean = true,
    val face: MathFace = MathFace.FIRA,
    val size: Int = 100,
) {
    companion object {
        /** The core's math faces, in its table order (`math_font_data`). */
        val allFaces: List<MathFace> = listOf(
            MathFace.FIRA,
            MathFace.STIX_TWO,
            MathFace.COMPUTER_MODERN,
            MathFace.LIBERTINUS,
            MathFace.PAGELLA,
            MathFace.EULER,
        )

        /** Formula size as a percent of the text around it (Rust clamps to 75–200). */
        val allSizes: List<Int> = listOf(90, 100, 110, 120, 135, 150)

        private fun key(face: MathFace): String = when (face) {
            MathFace.FIRA -> "fira"
            MathFace.STIX_TWO -> "stixTwo"
            MathFace.COMPUTER_MODERN -> "computerModern"
            MathFace.LIBERTINUS -> "libertinus"
            MathFace.PAGELLA -> "pagella"
            MathFace.EULER -> "euler"
        }

        /** Stored by key; anything unknown reads as Fira Math. */
        fun faceOf(stored: String?): MathFace = allFaces.firstOrNull { key(it) == stored } ?: MathFace.FIRA

        fun label(face: MathFace): String = when (face) {
            MathFace.FIRA -> "Fira Math"
            MathFace.STIX_TWO -> "STIX Two"
            MathFace.COMPUTER_MODERN -> "Computer Modern"
            MathFace.LIBERTINUS -> "Libertinus"
            MathFace.PAGELLA -> "Palatino"
            MathFace.EULER -> "Euler"
        }

        fun detail(face: MathFace): String = when (face) {
            MathFace.FIRA -> "A sans that sits beside the interface font."
            MathFace.STIX_TWO -> "A serif with the Times-like TeX look."
            MathFace.COMPUTER_MODERN -> "The classic LaTeX look."
            MathFace.LIBERTINUS -> "A warm book serif."
            MathFace.PAGELLA -> "TeX Gyre Pagella, a Palatino serif."
            MathFace.EULER -> "Zapf's upright, hand-drawn math."
        }

        fun load(prefs: SharedPreferences): MathSettings = MathSettings(
            render = prefs.getBoolean("mathRender", true),
            face = faceOf(prefs.getString("mathFont", null)),
            size = prefs.getInt("mathSize", 100),
        )

        fun save(prefs: SharedPreferences, value: MathSettings) {
            prefs.edit()
                .putBoolean("mathRender", value.render)
                .putString("mathFont", key(value.face))
                .putInt("mathSize", value.size)
                .apply()
        }
    }
}
