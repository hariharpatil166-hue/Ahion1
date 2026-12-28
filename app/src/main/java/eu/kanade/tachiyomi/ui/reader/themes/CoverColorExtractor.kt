@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.tachiyomi.ui.reader.themes

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import eu.kanade.tachiyomi.ui.theme.GenreColorPalette
import kotlin.math.abs

/**
 * Dependency-free cover dominant color extractor powering preset #14 ("Cover Match").
 * Samples a tiny 24x24 grid so extraction takes < 1 ms and never allocates large buffers.
 * Falls back cleanly to GenreColorPalette when no cover bitmap is loaded yet.
 */
object CoverColorExtractor {

    fun fromDrawable(drawable: Drawable?, fallbackGenres: List<String>? = null): ReaderUiPalette {
        if (drawable == null) return fromGenres(fallbackGenres)
        return runCatching {
            val tiny = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(tiny)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            val result = fromBitmap(tiny, fallbackGenres)
            tiny.recycle()
            result
        }.getOrElse { fromGenres(fallbackGenres) }
    }

    fun fromBitmap(bitmap: Bitmap?, fallbackGenres: List<String>? = null): ReaderUiPalette {
        if (bitmap == null || bitmap.width <= 0 || bitmap.height <= 0) {
            return fromGenres(fallbackGenres)
        }
        val scaled = try {
            if (bitmap.width > 24 || bitmap.height > 24) {
                Bitmap.createScaledBitmap(bitmap, 24, 24, true)
            } else {
                bitmap
            }
        } catch (_: Throwable) {
            return fromGenres(fallbackGenres)
        }

        val pixels = IntArray(scaled.width * scaled.height)
        try {
            scaled.getPixels(pixels, 0, scaled.width, 0, 0, scaled.width, scaled.height)
        } catch (_: Throwable) {
            // Hardware bitmap fallback: convert to software copy safely
            val soft = runCatching { scaled.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull()
                ?: return fromGenres(fallbackGenres)
            soft.getPixels(pixels, 0, soft.width, 0, 0, soft.width, soft.height)
            soft.recycle()
        } finally {
            if (scaled !== bitmap) scaled.recycle()
        }

        // 12 hue buckets (30 degrees each), weighted by saturation & mid-lightness
        val hueWeight = FloatArray(12)
        val hueR = FloatArray(12)
        val hueG = FloatArray(12)
        val hueB = FloatArray(12)
        val hsl = FloatArray(3)
        var avgLum = 0.0
        var opaqueCount = 0

        for (px in pixels) {
            val alpha = (px ushr 24) and 0xFF
            if (alpha < 180) continue
            ColorUtils.colorToHSL(px, hsl)
            val sat = hsl[1]
            val light = hsl[2]
            avgLum += ColorUtils.calculateLuminance(px)
            opaqueCount++

            if (sat < 0.14f || light < 0.10f || light > 0.92f) continue
            val bucket = (((hsl[0] % 360f) + 360f) % 360f / 30f).toInt().coerceIn(0, 11)
            val weight = sat * (1f - abs(light - 0.50f) * 1.3f).coerceAtLeast(0.15f)
            hueWeight[bucket] += weight
            hueR[bucket] += ((px ushr 16) and 0xFF) * weight
            hueG[bucket] += ((px ushr 8) and 0xFF) * weight
            hueB[bucket] += (px and 0xFF) * weight
        }

        var bestBucket = -1
        var bestScore = 0f
        for (i in 0 until 12) {
            if (hueWeight[i] > bestScore) {
                bestScore = hueWeight[i]
                bestBucket = i
            }
        }

        if (bestBucket < 0 || bestScore <= 0.1f) {
            return fromGenres(fallbackGenres)
        }

        val pR = (hueR[bestBucket] / bestScore).toInt().coerceIn(0, 255)
        val pG = (hueG[bestBucket] / bestScore).toInt().coerceIn(0, 255)
        val pB = (hueB[bestBucket] / bestScore).toInt().coerceIn(0, 255)
        val primaryArgb = (0xFF shl 24) or (pR shl 16) or (pG shl 8) or pB

        // Secondary bucket: highest weight at least 2 buckets away
        var secondBucket = -1
        var secondScore = 0f
        for (i in 0 until 12) {
            val dist = minOf(abs(i - bestBucket), 12 - abs(i - bestBucket))
            if (dist >= 2 && hueWeight[i] > secondScore) {
                secondScore = hueWeight[i]
                secondBucket = i
            }
        }
        val secondaryArgb = if (secondBucket >= 0 && secondScore > 0.1f) {
            val sR = (hueR[secondBucket] / secondScore).toInt().coerceIn(0, 255)
            val sG = (hueG[secondBucket] / secondScore).toInt().coerceIn(0, 255)
            val sB = (hueB[secondBucket] / secondScore).toInt().coerceIn(0, 255)
            (0xFF shl 24) or (sR shl 16) or (sG shl 8) or sB
        } else {
            ColorUtils.blendARGB(primaryArgb, 0xFFFFFFFF.toInt(), 0.25f)
        }

        val coverIsVeryLight = opaqueCount > 0 && (avgLum / opaqueCount) > 0.62
        return buildAdaptivePalette(
            primary = Color(primaryArgb),
            secondary = Color(secondaryArgb),
            preferLight = coverIsVeryLight,
        )
    }

    fun fromGenres(genres: List<String>?): ReaderUiPalette {
        val accents = GenreColorPalette.resolveColors(genres, maxColors = 2)
        val primary = accents.firstOrNull() ?: Color(0xFF38BDF8)
        val secondary = accents.getOrElse(1) { Color(0xFF818CF8) }
        return buildAdaptivePalette(
            primary = primary,
            secondary = secondary,
            preferLight = false,
        )
    }

    fun buildAdaptivePalette(
        primary: Color,
        secondary: Color,
        preferLight: Boolean,
    ): ReaderUiPalette {
        val pHsl = FloatArray(3)
        ColorUtils.colorToHSL(primary.toArgb(), pHsl)
        val tunedPrimary = if (preferLight) {
            pHsl[1] = pHsl[1].coerceIn(0.45f, 0.85f)
            pHsl[2] = pHsl[2].coerceIn(0.32f, 0.46f)
            Color(ColorUtils.HSLToColor(pHsl))
        } else {
            pHsl[1] = pHsl[1].coerceIn(0.48f, 0.90f)
            pHsl[2] = pHsl[2].coerceIn(0.56f, 0.72f)
            Color(ColorUtils.HSLToColor(pHsl))
        }

        val baseDark = 0xFF0E1016.toInt()
        val baseLight = 0xFFF7F4EE.toInt()
        val toolbarArgb = if (preferLight) {
            ColorUtils.blendARGB(baseLight, primary.toArgb(), 0.14f)
        } else {
            ColorUtils.blendARGB(baseDark, primary.toArgb(), 0.22f)
        }
        val backdropArgb = if (preferLight) {
            ColorUtils.blendARGB(baseLight, primary.toArgb(), 0.08f)
        } else {
            ColorUtils.blendARGB(0xFF090B10.toInt(), primary.toArgb(), 0.14f)
        }
        val surfaceElevatedArgb = if (preferLight) {
            ColorUtils.blendARGB(0xFFFFFFFF.toInt(), secondary.toArgb(), 0.12f)
        } else {
            ColorUtils.blendARGB(0xFF171A24.toInt(), secondary.toArgb(), 0.18f)
        }

        val toolbarColor = Color(toolbarArgb)
        val onSurface = ReaderContrastGuard.ensureReadableText(
            preferred = if (preferLight) Color(0xFF1B1917) else Color(0xFFF3F6FB),
            background = toolbarColor,
            minContrast = 4.5,
        )
        val onSurfaceMuted = onSurface.copy(alpha = 0.70f)
        val onPrimary = ReaderContrastGuard.ensureReadableText(
            preferred = if (preferLight) Color.White else Color(0xFF0A0D12),
            background = tunedPrimary,
            minContrast = 4.5,
        )
        return ReaderUiPalette(
            isDark = !preferLight,
            chromeBackdrop = Color(backdropArgb),
            toolbarSurface = toolbarColor,
            surfaceElevated = Color(surfaceElevatedArgb),
            primary = tunedPrimary,
            onPrimary = onPrimary,
            onSurface = onSurface,
            onSurfaceMuted = onSurfaceMuted,
            border = tunedPrimary.copy(alpha = 0.48f),
            secondaryAccent = secondary,
            badgeBg = tunedPrimary,
            badgeText = onPrimary,
        )
    }
}
