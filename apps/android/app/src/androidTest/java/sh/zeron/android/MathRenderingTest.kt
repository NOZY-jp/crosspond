package sh.zeron.android

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.material3.lightColorScheme
import java.io.File
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import sh.zeron.android.core.Fonts
import sh.zeron.android.core.MathSettings
import sh.zeron.android.core.TextEngine
import sh.zeron.android.design.TranscriptPalette
import sh.zeron.android.transcript.RowModel
import sh.zeron.android.transcript.StyleFonts
import uniffi.zeron_core.DebugEntry
import uniffi.zeron_core.LayoutFrame
import uniffi.zeron_core.LayoutListener
import uniffi.zeron_core.MathFace
import uniffi.zeron_core.RowDisplay
import uniffi.zeron_core.TranscriptView

/** Inline/block math paint through the Android glyph path and turn off to source. */
@RunWith(AndroidJUnit4::class)
class MathRenderingTest {
    private val markdown =
        "Inline \$E = mc^2\$ and \$\\frac{a}{b}\$ grow their line.\n\n" +
            "\$\$\\int_0^1 x^2\\,dx = \\frac{1}{3}\$\$"

    private fun displays(frame: LayoutFrame): List<RowDisplay> =
        (0u until frame.rowCount()).mapNotNull { frame.display(it) }

    private fun waitFor(engine: TranscriptView, predicate: (LayoutFrame) -> Boolean): LayoutFrame {
        val deadline = System.currentTimeMillis() + 10_000
        while (System.currentTimeMillis() < deadline) {
            val frame = engine.frame()
            if (frame.rowCount() > 0u && predicate(frame)) return frame
            Thread.sleep(25)
        }
        error("layout did not settle: ${engine.frame().plainText().take(200)}")
    }

    private fun hasInk(bitmap: Bitmap): Boolean {
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                if (bitmap.getPixel(x, y) != 0) return true
            }
        }
        return false
    }

    /** Draw rows to a PNG in the app's files directory (pulled for visual evidence). */
    private fun render(app: ZeronApplication, frame: LayoutFrame, rows: List<RowDisplay>, name: String) {
        val fonts = StyleFonts().also { it.update(frame.styles(), 2f) }
        val palette = TranscriptPalette(false, lightColorScheme())
        val gap = 8
        val bitmap = Bitmap.createBitmap(
            maxOf(1, rows.maxOf { (it.width * 2).toInt() }),
            maxOf(1, rows.sumOf { (it.height * 2).toInt() } + gap * (rows.size - 1)),
            Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(bitmap)
        var y = 0f
        for (row in rows) {
            val model = RowModel(row)
            canvas.save()
            canvas.translate(0f, y)
            for (layer in 0 until model.layers) {
                canvas.save()
                if (layer > 0) {
                    val s = row.scrollers[layer - 1]
                    canvas.translate(s.x * 2, s.y * 2)
                    canvas.clipRect(0f, 0f, s.w * 2, s.h * 2)
                }
                model.draw(canvas, layer, 2f, fonts, palette)
                canvas.restore()
            }
            canvas.restore()
            y += row.height * 2 + gap
        }
        assertTrue("formula glyphs paint pixels", hasInk(bitmap))
        File(app.filesDir, name).outputStream().use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
    }

    @Test
    fun inline_and_block_math_render_and_toggle_shows_readable_source() {
        val app = ApplicationProvider.getApplicationContext<ZeronApplication>()
        Fonts.init(app.assets)
        val engine = TranscriptView(
            TextEngine.shared,
            object : LayoutListener {
                override fun frameReady(revision: ULong) {}
            },
        )
        try {
            engine.setViewport(360f, 1f)
            engine.setMath(true, MathFace.FIRA, 100u)
            engine.setDebugEntries(listOf(DebugEntry("math", false, markdown, false)), false)

            val on = waitFor(engine) { frame -> displays(frame).any { it.glyphs.isNotEmpty() } }
            val rows = displays(on)
            val glyphs = rows.flatMap { it.glyphs }
            val mathRows = rows.filter { it.glyphs.isNotEmpty() }
            assertTrue("inline and block math paint glyphs", glyphs.size > 10 && mathRows.size >= 2)
            assertTrue("glyph fonts are one of the six bundled faces", glyphs.all { it.font.toInt() in 0..5 })
            assertTrue(
                "rendered formulas do not show raw TeX",
                mathRows.none { it.text.contains("\\frac") },
            )
            assertNotNull("mathFontData supplies the face bytes", Fonts.mathFont(glyphs.first().font.toInt()))

            // Walk the painter too: a real Canvas draw of the row's display list.
            render(app, on, mathRows, "math-render-on.png")

            engine.setMath(false, MathFace.FIRA, 100u)
            val off = waitFor(engine) { frame ->
                val ds = displays(frame)
                ds.none { it.glyphs.isNotEmpty() } && ds.any { it.text.contains("\\frac") }
            }
            val offRows = displays(off)
            assertTrue(offRows.flatMap { it.glyphs }.isEmpty())
            val sourceRows = offRows.filter { it.text.contains("\$") || it.text.contains("\\frac") }
            assertTrue(sourceRows.isNotEmpty())
            render(app, off, sourceRows, "math-render-off.png")
        } finally {
            engine.close()
        }
    }

    @Test
    fun app_model_persists_the_math_settings() {
        val app = ApplicationProvider.getApplicationContext<ZeronApplication>()
        val model = app.model
        val original = model.math.value
        val chosen = MathSettings(render = false, face = MathFace.STIX_TWO, size = 135)
        try {
            model.setMath(chosen)
            assertEquals(chosen, model.math.value)
            // What the next process reads from the same preferences file.
            assertEquals(chosen, MathSettings.load(app.getSharedPreferences("settings", 0)))
            assertFalse(chosen.render)
        } finally {
            model.setMath(original)
        }
    }
}
