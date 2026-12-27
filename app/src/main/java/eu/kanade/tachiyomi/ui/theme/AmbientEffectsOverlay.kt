@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.tachiyomi.ui.theme

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class AmbientEffectType(
    val label: String,
    val subtitle: String,
    val accentColor: Color,
) {
    NONE("None", "No ambient overlay", Color(0xFF64748B)),
    RAIN("Rain", "Diagonal rainfall with cool mist", Color(0xFF38BDF8)),
    FIRE("Fire Embers", "Rising glowing sparks & warm flicker", Color(0xFFF97316)),
    SNOW("Snowfall", "Soft layered snowflakes drifting down", Color(0xFFE0F2FE)),
    THUNDER("Thunderstorm", "Heavy rain with lightning & sky flash", Color(0xFF818CF8)),
    SAKURA("Sakura Petals", "Drifting pink cherry blossoms", Color(0xFFF472B6)),
    FIREFLIES("Mystic Fireflies", "Floating glowing golden & cyan orbs", Color(0xFFFACC15)),
    AURORA("Northern Aurora", "Flowing emerald & violet light waves", Color(0xFF34D399)),
    STARFALL("Starfall & Meteors", "Twinkling night stars & shooting meteors", Color(0xFF93C5FD)),
    CYBER_RAIN("Cyber Neon", "Falling electric cyan light streaks", Color(0xFF06B6D4)),
}

enum class EffectIntensity(val label: String, val multiplier: Float) {
    LOW("Subtle", 0.55f),
    MEDIUM("Balanced", 1.0f),
    HIGH("Vivid", 1.45f),
}

internal object AmbientEffectStore {
    private const val PREFS_NAME = "tsundoku_ambient_effects"
    private const val KEY_LIB_EFFECTS = "lib_effects"
    private const val KEY_CAT_EFFECTS = "cat_effects"
    private const val KEY_MANGA_EFFECTS = "manga_effects"
    private const val KEY_INTENSITY = "intensity"

    @Volatile
    private var initialized = false

    val libraryEffects = MutableStateFlow<Map<Int, AmbientEffectType>>(emptyMap())
    val categoryEffects = MutableStateFlow<Map<Long, AmbientEffectType>>(emptyMap())
    val mangaEffects = MutableStateFlow<Map<Long, AmbientEffectType>>(emptyMap())
    val intensity = MutableStateFlow(EffectIntensity.MEDIUM)

    fun ensureLoaded(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

            libraryEffects.value = prefs.getStringSet(KEY_LIB_EFFECTS, emptySet())
                .orEmpty()
                .mapNotNull { entry ->
                    val parts = entry.split(':')
                    if (parts.size != 2) return@mapNotNull null
                    val id = parts[0].toIntOrNull() ?: return@mapNotNull null
                    val type = AmbientEffectType.entries.firstOrNull { it.name == parts[1] } ?: return@mapNotNull null
                    id to type
                }
                .toMap()

            categoryEffects.value = prefs.getStringSet(KEY_CAT_EFFECTS, emptySet())
                .orEmpty()
                .mapNotNull { entry ->
                    val parts = entry.split(':')
                    if (parts.size != 2) return@mapNotNull null
                    val id = parts[0].toLongOrNull() ?: return@mapNotNull null
                    val type = AmbientEffectType.entries.firstOrNull { it.name == parts[1] } ?: return@mapNotNull null
                    id to type
                }
                .toMap()

            mangaEffects.value = prefs.getStringSet(KEY_MANGA_EFFECTS, emptySet())
                .orEmpty()
                .mapNotNull { entry ->
                    val parts = entry.split(':')
                    if (parts.size != 2) return@mapNotNull null
                    val id = parts[0].toLongOrNull() ?: return@mapNotNull null
                    val type = AmbientEffectType.entries.firstOrNull { it.name == parts[1] } ?: return@mapNotNull null
                    id to type
                }
                .toMap()

            val savedIntensity = prefs.getString(KEY_INTENSITY, null)
                ?.let { name -> EffectIntensity.entries.firstOrNull { it.name == name } }
                ?: EffectIntensity.MEDIUM
            intensity.value = savedIntensity

            initialized = true
        }
    }

    fun setLibraryEffect(context: Context, libraryId: Int, effect: AmbientEffectType?) {
        synchronized(this) {
            ensureLoaded(context)
            val updated = libraryEffects.value.toMutableMap()
            if (effect == null || effect == AmbientEffectType.NONE) {
                updated.remove(libraryId)
            } else {
                updated[libraryId] = effect
            }
            libraryEffects.value = updated
            saveMap(context, KEY_LIB_EFFECTS, updated.entries.mapTo(HashSet()) { "${it.key}:${it.value.name}" })
        }
    }

    fun setCategoryEffect(context: Context, categoryId: Long, effect: AmbientEffectType?) {
        synchronized(this) {
            ensureLoaded(context)
            val updated = categoryEffects.value.toMutableMap()
            if (effect == null) {
                updated.remove(categoryId)
            } else {
                updated[categoryId] = effect
            }
            categoryEffects.value = updated
            saveMap(context, KEY_CAT_EFFECTS, updated.entries.mapTo(HashSet()) { "${it.key}:${it.value.name}" })
        }
    }

    fun setMangaEffect(context: Context, mangaId: Long, effect: AmbientEffectType?) {
        synchronized(this) {
            ensureLoaded(context)
            val updated = mangaEffects.value.toMutableMap()
            if (effect == null) {
                updated.remove(mangaId)
            } else {
                updated[mangaId] = effect
            }
            mangaEffects.value = updated
            saveMap(context, KEY_MANGA_EFFECTS, updated.entries.mapTo(HashSet()) { "${it.key}:${it.value.name}" })
        }
    }

    fun setIntensity(context: Context, value: EffectIntensity) {
        intensity.value = value
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_INTENSITY, value.name)
            .apply()
    }

    fun resolveEffect(
        libraryId: Int?,
        categoryIds: List<Long>,
        mangaId: Long?,
        libMap: Map<Int, AmbientEffectType> = libraryEffects.value,
        catMap: Map<Long, AmbientEffectType> = categoryEffects.value,
        mangaMap: Map<Long, AmbientEffectType> = mangaEffects.value,
    ): AmbientEffectType {
        if (mangaId != null) {
            mangaMap[mangaId]?.let { return it }
        }
        for (catId in categoryIds) {
            catMap[catId]?.let { return it }
        }
        if (libraryId != null) {
            libMap[libraryId]?.let { return it }
        }
        return AmbientEffectType.NONE
    }

    private fun saveMap(context: Context, key: String, serialized: Set<String>) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(key, serialized)
            .apply()
    }
}

private data class ParticleSeed(
    val x: Float,
    val y: Float,
    val speed: Float,
    val size: Float,
    val phase: Float,
    val drift: Float,
    val alpha: Float,
)

@Composable
fun AmbientEffectsOverlay(
    effect: AmbientEffectType,
    intensity: EffectIntensity = EffectIntensity.MEDIUM,
    modifier: Modifier = Modifier,
) {
    if (effect == AmbientEffectType.NONE) return

    val seeds = remember(effect) {
        val rng = Random(effect.ordinal * 7919 + 42)
        val count = when (effect) {
            AmbientEffectType.RAIN, AmbientEffectType.THUNDER -> 78
            AmbientEffectType.SNOW -> 68
            AmbientEffectType.FIRE -> 56
            AmbientEffectType.SAKURA -> 36
            AmbientEffectType.FIREFLIES -> 34
            AmbientEffectType.STARFALL -> 64
            AmbientEffectType.CYBER_RAIN -> 52
            AmbientEffectType.AURORA -> 12
            AmbientEffectType.NONE -> 0
        }
        List(count) {
            ParticleSeed(
                x = rng.nextFloat(),
                y = rng.nextFloat(),
                speed = 0.45f + rng.nextFloat() * 0.95f,
                size = 0.5f + rng.nextFloat() * 1.1f,
                phase = rng.nextFloat() * (2f * PI.toFloat()),
                drift = (rng.nextFloat() - 0.5f) * 2f,
                alpha = 0.35f + rng.nextFloat() * 0.65f,
            )
        }
    }

    var timeSec by remember(effect) { mutableFloatStateOf(0f) }

    LaunchedEffect(effect) {
        var startNanos = -1L
        while (true) {
            withFrameNanos { frameNanos ->
                if (startNanos < 0L) startNanos = frameNanos
                timeSec = ((frameNanos - startNanos) / 1_000_000_000.0).toFloat()
            }
        }
    }

    val mult = intensity.multiplier

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        when (effect) {
            AmbientEffectType.RAIN -> drawRain(seeds, timeSec, mult, heavy = false)
            AmbientEffectType.THUNDER -> {
                drawRain(seeds, timeSec, mult * 1.15f, heavy = true)
                drawThunder(timeSec, mult)
            }
            AmbientEffectType.FIRE -> drawFireEmbers(seeds, timeSec, mult)
            AmbientEffectType.SNOW -> drawSnowfall(seeds, timeSec, mult)
            AmbientEffectType.SAKURA -> drawSakuraPetals(seeds, timeSec, mult)
            AmbientEffectType.FIREFLIES -> drawFireflies(seeds, timeSec, mult)
            AmbientEffectType.AURORA -> drawAurora(timeSec, mult)
            AmbientEffectType.STARFALL -> drawStarfall(seeds, timeSec, mult)
            AmbientEffectType.CYBER_RAIN -> drawCyberRain(seeds, timeSec, mult)
            AmbientEffectType.NONE -> Unit
        }
    }
}

private fun DrawScope.drawRain(
    seeds: List<ParticleSeed>,
    t: Float,
    mult: Float,
    heavy: Boolean,
) {
    val w = size.width
    val h = size.height
    val count = (seeds.size * mult.coerceAtMost(1.3f)).toInt().coerceAtMost(seeds.size)
    val baseColor = if (heavy) Color(0xFF93C5FD) else Color(0xFF7DD3FC)

    drawRect(
        brush = Brush.verticalGradient(
            0f to Color.Transparent,
            0.78f to Color.Transparent,
            1f to baseColor.copy(alpha = (0.08f * mult).coerceAtMost(0.18f)),
        ),
    )

    for (i in 0 until count) {
        val p = seeds[i]
        val fallSpeed = (if (heavy) 1.55f else 1.15f) * p.speed
        val ny = (p.y + t * fallSpeed) % 1.15f - 0.1f
        val nx = (p.x - ny * 0.14f + 1.2f) % 1.1f - 0.05f
        val startX = nx * w
        val startY = ny * h
        val dropLen = (24f + p.size * 22f) * (if (heavy) 1.25f else 1f)
        val alpha = (0.16f + p.alpha * 0.24f) * mult.coerceAtMost(1.25f)
        drawLine(
            color = baseColor.copy(alpha = alpha.coerceIn(0.05f, 0.55f)),
            start = Offset(startX, startY),
            end = Offset(startX - dropLen * 0.16f, startY + dropLen),
            strokeWidth = 1.2f + p.size * 0.8f,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawThunder(t: Float, mult: Float) {
    val cycle = 5.4f
    val phase = t % cycle
    val flashAlpha = when {
        phase in 0.0f..0.11f -> (1f - phase / 0.11f) * 0.30f
        phase in 0.15f..0.24f -> (1f - (phase - 0.15f) / 0.09f) * 0.20f
        else -> 0f
    } * mult.coerceAtMost(1.25f)

    if (flashAlpha <= 0.005f) return

    drawRect(color = Color(0xFFE0E7FF).copy(alpha = flashAlpha.coerceAtMost(0.36f)))

    val strikeIndex = (t / cycle).toInt()
    val boltRng = Random(strikeIndex * 313 + 7)
    var curX = size.width * (0.2f + boltRng.nextFloat() * 0.6f)
    var curY = 0f
    val path = Path().apply { moveTo(curX, curY) }
    val segments = 7
    val segH = (size.height * 0.42f) / segments
    for (s in 1..segments) {
        curX += (boltRng.nextFloat() - 0.5f) * size.width * 0.14f
        curY += segH
        path.lineTo(curX, curY)
    }
    val boltAlpha = (flashAlpha * 2.6f).coerceIn(0f, 0.85f)
    drawPath(
        path = path,
        color = Color(0xFF818CF8).copy(alpha = boltAlpha * 0.45f),
        style = Stroke(width = 10f, cap = StrokeCap.Round),
    )
    drawPath(
        path = path,
        color = Color(0xFFF8FAFC).copy(alpha = boltAlpha),
        style = Stroke(width = 3f, cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawFireEmbers(
    seeds: List<ParticleSeed>,
    t: Float,
    mult: Float,
) {
    val w = size.width
    val h = size.height
    val glowPulse = 0.08f + 0.03f * sin(t * 3.2f)
    drawRect(
        brush = Brush.verticalGradient(
            0f to Color.Transparent,
            0.65f to Color.Transparent,
            1f to Color(0xFFEA580C).copy(alpha = (glowPulse * mult).coerceAtMost(0.24f)),
        ),
    )

    val count = (seeds.size * mult.coerceAtMost(1.3f)).toInt().coerceAtMost(seeds.size)
    for (i in 0 until count) {
        val p = seeds[i]
        val progress = (p.y + t * (0.14f + p.speed * 0.18f)) % 1.0f
        val y = h * (1.04f - progress * 1.12f)
        val sway = sin(t * 2.2f + p.phase) * 28f * p.drift
        val x = ((p.x * w + sway) % w + w) % w
        val lifeAlpha = sin(progress * PI.toFloat()).coerceIn(0f, 1f)
        val flicker = 0.65f + 0.35f * sin(t * 8f + p.phase * 3f)
        val a = (lifeAlpha * flicker * p.alpha * 0.78f * mult).coerceIn(0f, 0.92f)
        val radius = 2.2f + p.size * 3.0f
        val emberColor = if (i % 3 == 0) Color(0xFFFACC15) else if (i % 2 == 0) Color(0xFFFB923C) else Color(0xFFEF4444)

        drawCircle(
            color = emberColor.copy(alpha = a * 0.28f),
            radius = radius * 2.6f,
            center = Offset(x, y),
        )
        drawCircle(
            color = emberColor.copy(alpha = a),
            radius = radius,
            center = Offset(x, y),
        )
    }
}

private fun DrawScope.drawSnowfall(
    seeds: List<ParticleSeed>,
    t: Float,
    mult: Float,
) {
    val w = size.width
    val h = size.height
    val count = (seeds.size * mult.coerceAtMost(1.3f)).toInt().coerceAtMost(seeds.size)
    for (i in 0 until count) {
        val p = seeds[i]
        val fall = (p.y + t * (0.06f + p.speed * 0.09f)) % 1.08f - 0.04f
        val sway = sin(t * (0.9f + p.speed * 0.6f) + p.phase) * (18f + p.size * 14f)
        val x = ((p.x * w + sway) % w + w) % w
        val y = fall * h
        val radius = 2.0f + p.size * 3.4f
        val a = (0.24f + p.alpha * 0.42f) * mult.coerceAtMost(1.25f)
        drawCircle(
            color = Color(0xFFE0F2FE).copy(alpha = (a * 0.35f).coerceAtMost(0.45f)),
            radius = radius * 1.9f,
            center = Offset(x, y),
        )
        drawCircle(
            color = Color.White.copy(alpha = a.coerceIn(0.08f, 0.85f)),
            radius = radius,
            center = Offset(x, y),
        )
    }
}

private fun DrawScope.drawSakuraPetals(
    seeds: List<ParticleSeed>,
    t: Float,
    mult: Float,
) {
    val w = size.width
    val h = size.height
    val count = (seeds.size * mult.coerceAtMost(1.3f)).toInt().coerceAtMost(seeds.size)
    for (i in 0 until count) {
        val p = seeds[i]
        val progress = (p.y + t * (0.07f + p.speed * 0.08f)) % 1.1f - 0.05f
        val x = ((p.x * w + t * 24f * (0.4f + p.size * 0.3f) + sin(t * 1.4f + p.phase) * 32f) % w + w) % w
        val y = progress * h
        val angle = (t * (35f + p.speed * 45f) + p.phase * 57f) % 360f
        val pw = 8f + p.size * 6f
        val ph = pw * 0.56f
        val petalColor = if (i % 2 == 0) Color(0xFFF9A8D4) else Color(0xFFF472B6)
        val a = (0.28f + p.alpha * 0.36f) * mult.coerceAtMost(1.25f)

        rotate(degrees = angle, pivot = Offset(x, y)) {
            drawOval(
                color = petalColor.copy(alpha = a.coerceIn(0.1f, 0.78f)),
                topLeft = Offset(x - pw / 2f, y - ph / 2f),
                size = Size(pw, ph),
            )
        }
    }
}

private fun DrawScope.drawFireflies(
    seeds: List<ParticleSeed>,
    t: Float,
    mult: Float,
) {
    val w = size.width
    val h = size.height
    val count = (seeds.size * mult.coerceAtMost(1.3f)).toInt().coerceAtMost(seeds.size)
    for (i in 0 until count) {
        val p = seeds[i]
        val x = ((p.x * w + cos(t * (0.35f + p.speed * 0.25f) + p.phase) * 48f) % w + w) % w
        val y = ((p.y * h + sin(t * (0.28f + p.speed * 0.22f) + p.phase * 1.3f) * 44f) % h + h) % h
        val pulse = 0.25f + 0.75f * ((sin(t * (1.8f + p.speed) + p.phase) + 1f) * 0.5f)
        val a = (pulse * p.alpha * 0.75f * mult).coerceIn(0.04f, 0.9f)
        val r = 2.4f + p.size * 2.6f
        val orbColor = if (i % 4 == 0) Color(0xFF38BDF8) else Color(0xFFFDE047)

        drawCircle(
            color = orbColor.copy(alpha = a * 0.22f),
            radius = r * 3.8f,
            center = Offset(x, y),
        )
        drawCircle(
            color = orbColor.copy(alpha = a),
            radius = r,
            center = Offset(x, y),
        )
    }
}

private fun DrawScope.drawAurora(t: Float, mult: Float) {
    val w = size.width
    val h = size.height
    val alphaBase = (0.14f * mult).coerceIn(0.06f, 0.26f)
    val shift1 = sin(t * 0.45f) * w * 0.22f
    val shift2 = cos(t * 0.35f) * w * 0.18f

    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF10B981).copy(alpha = alphaBase),
                Color(0xFF06B6D4).copy(alpha = alphaBase * 0.85f),
                Color(0xFF7C3AED).copy(alpha = alphaBase * 0.65f),
                Color.Transparent,
            ),
            start = Offset(shift1, 0f),
            end = Offset(w * 0.7f + shift2, h * 0.52f),
        ),
        size = Size(w, h * 0.58f),
    )

    val waveColors = listOf(Color(0xFF34D399), Color(0xFF38BDF8), Color(0xFFA855F7))
    waveColors.forEachIndexed { idx, col ->
        val path = Path()
        val baseY = h * (0.10f + idx * 0.08f)
        val steps = 16
        for (s in 0..steps) {
            val fx = s.toFloat() / steps
            val px = fx * w
            val py = baseY + sin(fx * 4.5f + t * (0.7f + idx * 0.25f) + idx) * (28f + idx * 10f)
            if (s == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        drawPath(
            path = path,
            color = col.copy(alpha = (alphaBase * 0.9f).coerceAtMost(0.32f)),
            style = Stroke(width = 24f + idx * 8f, cap = StrokeCap.Round),
        )
    }
}

private fun DrawScope.drawStarfall(
    seeds: List<ParticleSeed>,
    t: Float,
    mult: Float,
) {
    val w = size.width
    val h = size.height
    val count = (seeds.size * mult.coerceAtMost(1.3f)).toInt().coerceAtMost(seeds.size)
    for (i in 0 until count) {
        val p = seeds[i]
        val twinkle = 0.2f + 0.8f * ((sin(t * (1.6f + p.speed * 2f) + p.phase) + 1f) * 0.5f)
        val a = (twinkle * p.alpha * 0.65f * mult).coerceIn(0.04f, 0.85f)
        drawCircle(
            color = Color(0xFFE0F2FE).copy(alpha = a),
            radius = 1.2f + p.size * 1.4f,
            center = Offset(p.x * w, p.y * h * 0.75f),
        )
    }

    val meteorCycle = 4.2f
    val mp = (t % meteorCycle) / 0.85f
    if (mp in 0f..1f) {
        val idx = (t / meteorCycle).toInt()
        val mRng = Random(idx * 977 + 13)
        val sx = w * (0.25f + mRng.nextFloat() * 0.7f)
        val sy = h * (0.04f + mRng.nextFloat() * 0.22f)
        val dist = w * 0.55f
        val headX = sx - mp * dist
        val headY = sy + mp * dist * 0.65f
        val tailX = headX + 90f
        val tailY = headY - 58f
        val ma = sin(mp * PI.toFloat()).coerceIn(0f, 1f) * 0.8f
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(Color.White.copy(alpha = ma), Color(0xFF38BDF8).copy(alpha = ma * 0.5f), Color.Transparent),
                start = Offset(headX, headY),
                end = Offset(tailX, tailY),
            ),
            start = Offset(headX, headY),
            end = Offset(tailX, tailY),
            strokeWidth = 3.2f,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawCyberRain(
    seeds: List<ParticleSeed>,
    t: Float,
    mult: Float,
) {
    val w = size.width
    val h = size.height
    val count = (seeds.size * mult.coerceAtMost(1.3f)).toInt().coerceAtMost(seeds.size)
    for (i in 0 until count) {
        val p = seeds[i]
        val ny = (p.y + t * (0.38f + p.speed * 0.45f)) % 1.2f - 0.1f
        val x = p.x * w
        val y = ny * h
        val len = 36f + p.size * 48f
        val col = if (i % 3 == 0) Color(0xFF38BDF8) else Color(0xFF06B6D4)
        val a = (0.16f + p.alpha * 0.30f) * mult.coerceAtMost(1.25f)

        drawLine(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, col.copy(alpha = a.coerceIn(0.05f, 0.55f)), Color.White.copy(alpha = a.coerceAtMost(0.75f))),
                startY = y - len,
                endY = y,
            ),
            start = Offset(x, y - len),
            end = Offset(x, y),
            strokeWidth = 2.0f + p.size * 1.2f,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun AmbientEffectPickerDialog(
    title: String,
    subtitle: String? = null,
    selected: AmbientEffectType?,
    allowInherit: Boolean,
    inheritLabel: String = "Inherit (Use Library/Category)",
    onSelect: (AmbientEffectType?) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(text = title, style = MaterialTheme.typography.titleLarge)
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (allowInherit) {
                    EffectOptionRow(
                        label = inheritLabel,
                        description = "Follows parent effect setting",
                        dotColor = Color(0xFF94A3B8),
                        isSelected = selected == null,
                        onClick = {
                            onSelect(null)
                            onDismiss()
                        },
                    )
                }
                AmbientEffectType.entries.forEach { effect ->
                    val isSelected = if (allowInherit) {
                        selected == effect
                    } else {
                        (selected ?: AmbientEffectType.NONE) == effect
                    }
                    EffectOptionRow(
                        label = effect.label,
                        description = effect.subtitle,
                        dotColor = effect.accentColor,
                        isSelected = isSelected,
                        onClick = {
                            onSelect(effect)
                            onDismiss()
                        },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}

@Composable
private fun EffectOptionRow(
    label: String,
    description: String,
    dotColor: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) dotColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) dotColor.copy(alpha = 0.7f) else Color.Transparent,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (isSelected) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = dotColor,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
