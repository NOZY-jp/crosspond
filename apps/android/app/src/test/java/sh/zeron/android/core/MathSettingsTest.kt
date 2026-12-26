package sh.zeron.android.core

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.zeron_core.MathFace
import java.lang.reflect.Proxy

/** Math rendering settings mirror iOS: the same six faces, sizes and keys. */
class MathSettingsTest {
    private class FakePrefs {
        val values = HashMap<String, Any?>()
        private val editor: SharedPreferences.Editor = Proxy.newProxyInstance(
            SharedPreferences.Editor::class.java.classLoader,
            arrayOf(SharedPreferences.Editor::class.java),
        ) { _, method, args ->
            when (method.name) {
                "putBoolean", "putString", "putInt" -> {
                    values[args[0] as String] = args[1]
                    editor
                }
                "apply" -> null
                "commit" -> true
                else -> error("unexpected SharedPreferences.Editor.${method.name}")
            }
        } as SharedPreferences.Editor
        val prefs: SharedPreferences = Proxy.newProxyInstance(
            SharedPreferences::class.java.classLoader,
            arrayOf(SharedPreferences::class.java),
        ) { _, method, args ->
            when (method.name) {
                "getBoolean" -> (values[args[0] as String] as? Boolean) ?: (args[1] as Boolean)
                "getString" -> (values[args[0] as String] as? String) ?: (args[1] as String?)
                "getInt" -> (values[args[0] as String] as? Int) ?: (args[1] as Int)
                "edit" -> editor
                else -> error("unexpected SharedPreferences.${method.name}")
            }
        } as SharedPreferences
    }

    @Test
    fun defaults_and_saved_values_survive_a_restart() {
        val prefs = FakePrefs()
        assertEquals(MathSettings(true, MathFace.FIRA, 100), MathSettings.load(prefs.prefs))
        val chosen = MathSettings(render = false, face = MathFace.EULER, size = 135)
        MathSettings.save(prefs.prefs, chosen)
        assertEquals(chosen, MathSettings.load(prefs.prefs))
        assertFalse(MathSettings.load(prefs.prefs).render)
        assertEquals("euler", prefs.values["mathFont"])
        assertEquals(135, prefs.values["mathSize"])
    }

    @Test
    fun the_options_match_ios() {
        assertEquals(
            listOf(MathFace.FIRA, MathFace.STIX_TWO, MathFace.COMPUTER_MODERN, MathFace.LIBERTINUS, MathFace.PAGELLA, MathFace.EULER),
            MathSettings.allFaces,
        )
        assertEquals(listOf(90, 100, 110, 120, 135, 150), MathSettings.allSizes)
        assertEquals(
            listOf("Fira Math", "STIX Two", "Computer Modern", "Libertinus", "Palatino", "Euler"),
            MathSettings.allFaces.map(MathSettings::label),
        )
    }

    @Test
    fun stored_font_keys_read_back_and_unknown_reads_as_fira() {
        assertEquals(MathFace.FIRA, MathSettings.faceOf("fira"))
        assertEquals(MathFace.STIX_TWO, MathSettings.faceOf("stixTwo"))
        assertEquals(MathFace.COMPUTER_MODERN, MathSettings.faceOf("computerModern"))
        assertEquals(MathFace.LIBERTINUS, MathSettings.faceOf("libertinus"))
        assertEquals(MathFace.PAGELLA, MathSettings.faceOf("pagella"))
        assertEquals(MathFace.EULER, MathSettings.faceOf("euler"))
        assertEquals(MathFace.FIRA, MathSettings.faceOf("unknown"))
        assertEquals(MathFace.FIRA, MathSettings.faceOf(null))
    }

    @Test
    fun every_face_has_a_short_description() {
        for (face in MathSettings.allFaces) assertTrue(MathSettings.detail(face).isNotBlank())
    }
}
