@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.tachiyomi.ui.theme

import androidx.compose.ui.unit.Dp
import kotlin.math.abs
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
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
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

enum class EffectCategory(val label: String) {
    ALL("All"),
    REALISTIC("Realistic"),
    STORM_FIRE("Storm & Fire"),
    NATURE("Nature"),
    COSMIC("Cosmic"),
    NEON_DARK("Neon & Dark"),
}

enum class AmbientEffectType(
    val label: String,
    val subtitle: String,
    val accentColor: Color,
    val category: EffectCategory = EffectCategory.NATURE,
) {
    NONE("None", "No ambient overlay", Color(0xFF64748B), EffectCategory.ALL),

    // Realistic Suite (8)
    REALISTIC_THUNDER("Realistic Thunder", "Forked cloud-to-ground lightning, storm clouds & rain", Color(0xFF93C5FD), EffectCategory.REALISTIC),
    REALISTIC_FIRE("Realistic Fire", "Layered dancing flames, heat haze & rising embers", Color(0xFFFF6B00), EffectCategory.REALISTIC),
    REALISTIC_RAINSTORM("Realistic Rainstorm", "Heavy slanted downpour with glass ripples & mist", Color(0xFF38BDF8), EffectCategory.REALISTIC),
    REALISTIC_BLIZZARD("Realistic Blizzard", "Wind-whipped multi-depth snow gusts & frost", Color(0xFFE0F2FE), EffectCategory.REALISTIC),
    REALISTIC_FOG("Realistic Mist & Fog", "Slow-rolling volumetric atmospheric fog banks", Color(0xFFCBD5E1), EffectCategory.REALISTIC),
    REALISTIC_SUNBEAMS("Realistic Sunbeams", "Volumetric golden god-rays & floating dust motes", Color(0xFFFDE047), EffectCategory.REALISTIC),
    REALISTIC_OCEAN("Realistic Ocean Glow", "Underwater light caustics & rising micro-bubbles", Color(0xFF0EA5E9), EffectCategory.REALISTIC),
    REALISTIC_VOLCANIC_ASH("Realistic Volcanic Ash", "Drifting charcoal ash, smoke & magma sparks", Color(0xFFEF4444), EffectCategory.REALISTIC),

    // Storm & Fire (8)
    RAIN("Rain", "Diagonal rainfall with cool mist", Color(0xFF38BDF8), EffectCategory.STORM_FIRE),
    FIRE("Fire Embers", "Rising glowing sparks & warm flicker", Color(0xFFF97316), EffectCategory.STORM_FIRE),
    THUNDER("Thunderstorm", "Heavy rain with lightning & sky flash", Color(0xFF818CF8), EffectCategory.STORM_FIRE),
    BLUE_THUNDER("Blue Thunder", "Electric blue arcs converging to center from all sides", Color(0xFF0EA5E9), EffectCategory.STORM_FIRE),
    ELECTRIC_AURA("Edge Lightning", "Crackling electric arcs hugging screen borders", Color(0xFF60A5FA), EffectCategory.STORM_FIRE),
    PLASMA_STORM("Plasma Storm", "Crackling magenta & cyan high-voltage arcs", Color(0xFFE879F9), EffectCategory.STORM_FIRE),
    SOLAR_FLARE("Solar Flare", "Radiant golden-orange corona arcs & plasma sparks", Color(0xFFFB923C), EffectCategory.STORM_FIRE),
    CANDLE_FLICKER("Warm Candlelight", "Cozy flickering amber hearth glow & bokeh", Color(0xFFF59E0B), EffectCategory.STORM_FIRE),

    // Nature & Atmospheric (9)
    SNOW("Snowfall", "Soft layered snowflakes drifting down", Color(0xFFE0F2FE), EffectCategory.NATURE),
    SAKURA("Sakura Petals", "Drifting pink cherry blossoms", Color(0xFFF472B6), EffectCategory.NATURE),
    FIREFLIES("Mystic Fireflies", "Floating glowing golden & cyan orbs", Color(0xFFFACC15), EffectCategory.NATURE),
    FROST_SHARDS("Frost Crystals", "Icy cyan crystal glints & freezing mist", Color(0xFF67E8F9), EffectCategory.NATURE),
    AUTUMN_LEAVES("Autumn Leaves", "Tumbling amber, crimson & gold leaves", Color(0xFFEA580C), EffectCategory.NATURE),
    DANDELION_SEEDS("Dandelion Breeze", "Delicate floating white seeds on a soft wind", Color(0xFFF1F5F9), EffectCategory.NATURE),
    FALLING_FEATHERS("Angel Feathers", "Graceful slow-swaying luminous white feathers", Color(0xFFE2E8F0), EffectCategory.NATURE),
    LANTERN_SKY("Floating Lanterns", "Warm glowing sky lanterns drifting upward", Color(0xFFFBBF24), EffectCategory.NATURE),
    WATER_RIPPLES("Water Ripples", "Expanding concentric raindrop rings on dark water", Color(0xFF22D3EE), EffectCategory.NATURE),

    // Cosmic & Magic (7)
    AURORA("Northern Aurora", "Flowing emerald & violet light waves", Color(0xFF34D399), EffectCategory.COSMIC),
    STARFALL("Starfall & Meteors", "Twinkling night stars & shooting meteors", Color(0xFF93C5FD), EffectCategory.COSMIC),
    METEOR_SHOWER("Meteor Shower", "Fast streaking meteors with glowing starlight tails", Color(0xFFBAE6FD), EffectCategory.COSMIC),
    GALAXY_NEBULA("Galaxy Nebula", "Deep cosmic indigo & rose nebula with stars", Color(0xFFC084FC), EffectCategory.COSMIC),
    BLACK_HOLE("Event Horizon", "Orbiting accretion disk sparks around a dark core", Color(0xFFFDBA74), EffectCategory.COSMIC),
    SUPERNOVA("Supernova Burst", "Radiant cosmic shockwaves & outward starlight", Color(0xFFFEF08A), EffectCategory.COSMIC),
    GOLDEN_DUST("Golden Dust", "Shimmering luxury gold bokeh & stardust", Color(0xFFFBBF24), EffectCategory.COSMIC),

    // Neon & Dark (8)
    CYBER_RAIN("Cyber Neon", "Falling electric cyan light streaks", Color(0xFF06B6D4), EffectCategory.NEON_DARK),
    VOID_RIFT("Void Rift", "Swirling violet dimensional sparks & rings", Color(0xFFA855F7), EffectCategory.NEON_DARK),
    BLOOD_MOON("Crimson Eclipse", "Dark crimson mist & rising red ash", Color(0xFFDC2626), EffectCategory.NEON_DARK),
    MATRIX_CODE("Digital Rain", "Cascading emerald cyber streams & glowing tips", Color(0xFF22C55E), EffectCategory.NEON_DARK),
    NEON_PULSE("Synthwave Pulse", "Breathing neon cyan & magenta scanline glow", Color(0xFFF43F5E), EffectCategory.NEON_DARK),
    TOXIC_SPORES("Emerald Spores", "Glowing neon-green forest spores & eerie mist", Color(0xFF4ADE80), EffectCategory.NEON_DARK),
    SHADOW_SMOKE("Shadow Wisps", "Dark phantom smoke tendrils & silver sparks", Color(0xFF94A3B8), EffectCategory.NEON_DARK),
    DIAMOND_SPARKLE("Diamond Shimmer", "Crisp 4-point crystal glints & luxury sparkles", Color(0xFFE0F2FE), EffectCategory.NEON_DARK),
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
    val currentActiveLibraryId = MutableStateFlow(1)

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

            val savedIntensity = prefs.getString(KEY_INTENSITY, EffectIntensity.MEDIUM.name)
            intensity.value = EffectIntensity.entries.firstOrNull { it.name == savedIntensity }
                ?: EffectIntensity.MEDIUM

            initialized = true
        }
    }

    fun setLibraryEffect(context: Context, libraryId: Int, effect: AmbientEffectType) {
        ensureLoaded(context)
        val updated = libraryEffects.value.toMutableMap()
        if (effect == AmbientEffectType.NONE) updated.remove(libraryId) else updated[libraryId] = effect
        libraryEffects.value = updated
        saveMap(context, KEY_LIB_EFFECTS, updated.entries.map { "${it.key}:${it.value.name}" }.toSet())
    }

    fun setCategoryEffect(context: Context, categoryId: Long, effect: AmbientEffectType?) {
        ensureLoaded(context)
        val updated = categoryEffects.value.toMutableMap()
        if (effect == null) updated.remove(categoryId) else updated[categoryId] = effect
        categoryEffects.value = updated
        saveMap(context, KEY_CAT_EFFECTS, updated.entries.map { "${it.key}:${it.value.name}" }.toSet())
    }

    fun setMangaEffect(context: Context, mangaId: Long, effect: AmbientEffectType?) {
        ensureLoaded(context)
        val updated = mangaEffects.value.toMutableMap()
        if (effect == null) updated.remove(mangaId) else updated[mangaId] = effect
        mangaEffects.value = updated
        saveMap(context, KEY_MANGA_EFFECTS, updated.entries.map { "${it.key}:${it.value.name}" }.toSet())
    }

    fun setIntensity(context: Context, newIntensity: EffectIntensity) {
        ensureLoaded(context)
        intensity.value = newIntensity
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_INTENSITY, newIntensity.name)
            .apply()
    }

    fun resolveEffect(
        libraryId: Int,
        categoryIds: Collection<Long> = emptyList(),
        mangaId: Long? = null,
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
        return libMap[libraryId] ?: AmbientEffectType.NONE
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
            AmbientEffectType.RAIN,
            AmbientEffectType.THUNDER,
            AmbientEffectType.REALISTIC_THUNDER,
            AmbientEffectType.REALISTIC_RAINSTORM,
            -> 84
            AmbientEffectType.SNOW,
            AmbientEffectType.REALISTIC_BLIZZARD,
            -> 80
            AmbientEffectType.FIRE,
            AmbientEffectType.REALISTIC_FIRE,
            AmbientEffectType.REALISTIC_VOLCANIC_ASH,
            -> 66
            AmbientEffectType.SAKURA,
            AmbientEffectType.AUTUMN_LEAVES,
            AmbientEffectType.FALLING_FEATHERS,
            -> 38
            AmbientEffectType.FIREFLIES,
            AmbientEffectType.DANDELION_SEEDS,
            AmbientEffectType.LANTERN_SKY,
            AmbientEffectType.CANDLE_FLICKER,
            -> 36
            AmbientEffectType.STARFALL,
            AmbientEffectType.METEOR_SHOWER,
            AmbientEffectType.GALAXY_NEBULA,
            -> 70
            AmbientEffectType.CYBER_RAIN,
            AmbientEffectType.MATRIX_CODE,
            -> 58
            AmbientEffectType.BLUE_THUNDER,
            AmbientEffectType.ELECTRIC_AURA,
            AmbientEffectType.PLASMA_STORM,
            -> 44
            AmbientEffectType.VOID_RIFT,
            AmbientEffectType.BLACK_HOLE,
            AmbientEffectType.SUPERNOVA,
            -> 56
            AmbientEffectType.GOLDEN_DUST,
            AmbientEffectType.DIAMOND_SPARKLE,
            AmbientEffectType.REALISTIC_SUNBEAMS,
            -> 54
            AmbientEffectType.BLOOD_MOON,
            AmbientEffectType.TOXIC_SPORES,
            AmbientEffectType.SHADOW_SMOKE,
            -> 52
            AmbientEffectType.FROST_SHARDS,
            AmbientEffectType.REALISTIC_OCEAN,
            -> 48
            AmbientEffectType.WATER_RIPPLES -> 16
            AmbientEffectType.REALISTIC_FOG,
            AmbientEffectType.AURORA,
            AmbientEffectType.NEON_PULSE,
            AmbientEffectType.SOLAR_FLARE,
            -> 22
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
            // Existing 14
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
            AmbientEffectType.BLUE_THUNDER -> drawBlueThunderConverge(seeds, timeSec, mult)
            AmbientEffectType.VOID_RIFT -> drawVoidRift(seeds, timeSec, mult)
            AmbientEffectType.GOLDEN_DUST -> drawGoldenDust(seeds, timeSec, mult)
            AmbientEffectType.BLOOD_MOON -> drawBloodMoon(seeds, timeSec, mult)
            AmbientEffectType.FROST_SHARDS -> drawFrostShards(seeds, timeSec, mult)

            // New 8 Realistic Effects
            AmbientEffectType.REALISTIC_THUNDER -> drawRealisticThunder(seeds, timeSec, mult)
            AmbientEffectType.REALISTIC_FIRE -> drawRealisticFire(seeds, timeSec, mult)
            AmbientEffectType.REALISTIC_RAINSTORM -> drawRealisticRainstorm(seeds, timeSec, mult)
            AmbientEffectType.REALISTIC_BLIZZARD -> drawRealisticBlizzard(seeds, timeSec, mult)
            AmbientEffectType.REALISTIC_FOG -> drawRealisticFog(seeds, timeSec, mult)
            AmbientEffectType.REALISTIC_SUNBEAMS -> drawRealisticSunbeams(seeds, timeSec, mult)
            AmbientEffectType.REALISTIC_OCEAN -> drawRealisticOcean(seeds, timeSec, mult)
            AmbientEffectType.REALISTIC_VOLCANIC_ASH -> drawRealisticVolcanicAsh(seeds, timeSec, mult)

            // New 18 Distinct Atmospheric / Cosmic / Neon Effects
            AmbientEffectType.METEOR_SHOWER -> drawMeteorShower(seeds, timeSec, mult)
            AmbientEffectType.SOLAR_FLARE -> drawSolarFlare(seeds, timeSec, mult)
            AmbientEffectType.PLASMA_STORM -> drawPlasmaStorm(seeds, timeSec, mult)
            AmbientEffectType.MATRIX_CODE -> drawMatrixCode(seeds, timeSec, mult)
            AmbientEffectType.NEON_PULSE -> drawNeonPulse(timeSec, mult)
            AmbientEffectType.AUTUMN_LEAVES -> drawAutumnLeaves(seeds, timeSec, mult)
            AmbientEffectType.DANDELION_SEEDS -> drawDandelionSeeds(seeds, timeSec, mult)
            AmbientEffectType.FALLING_FEATHERS -> drawFallingFeathers(seeds, timeSec, mult)
            AmbientEffectType.LANTERN_SKY -> drawLanternSky(seeds, timeSec, mult)
            AmbientEffectType.CANDLE_FLICKER -> drawCandleFlicker(seeds, timeSec, mult)
            AmbientEffectType.GALAXY_NEBULA -> drawGalaxyNebula(seeds, timeSec, mult)
            AmbientEffectType.BLACK_HOLE -> drawBlackHole(seeds, timeSec, mult)
            AmbientEffectType.SUPERNOVA -> drawSupernova(seeds, timeSec, mult)
            AmbientEffectType.ELECTRIC_AURA -> drawElectricAura(timeSec, mult)
            AmbientEffectType.TOXIC_SPORES -> drawToxicSpores(seeds, timeSec, mult)
            AmbientEffectType.SHADOW_SMOKE -> drawShadowSmoke(seeds, timeSec, mult)
            AmbientEffectType.DIAMOND_SPARKLE -> drawDiamondSparkle(seeds, timeSec, mult)
            AmbientEffectType.WATER_RIPPLES -> drawWaterRipples(seeds, timeSec, mult)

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


private fun DrawScope.drawBlueThunderConverge(
    seeds: List<ParticleSeed>,
    t: Float,
    mult: Float,
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.5f
    val maxR = kotlin.math.hypot(cx.toDouble(), cy.toDouble()).toFloat()

    // Pulsing electric blue energy core at center
    val corePulse = 0.55f + 0.45f * sin(t * 5.2f)
    val coreAlpha = (0.16f * corePulse * mult).coerceIn(0.05f, 0.34f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFE0F2FE).copy(alpha = coreAlpha * 1.3f),
                Color(0xFF38BDF8).copy(alpha = coreAlpha),
                Color(0xFF0284C7).copy(alpha = coreAlpha * 0.45f),
                Color.Transparent,
            ),
            center = Offset(cx, cy),
            radius = maxR * 0.34f,
        ),
        radius = maxR * 0.34f,
        center = Offset(cx, cy),
    )

    // Expanding electric shockwave ring from center
    val ringProgress = (t * 0.65f) % 1.0f
    val ringAlpha = (1f - ringProgress) * 0.24f * mult.coerceAtMost(1.25f)
    if (ringAlpha > 0.01f) {
        drawCircle(
            color = Color(0xFF38BDF8).copy(alpha = ringAlpha.coerceAtMost(0.35f)),
            radius = maxR * 0.08f + ringProgress * maxR * 0.42f,
            center = Offset(cx, cy),
            style = Stroke(width = 2.5f),
        )
    }

    // 8 lightning bolts converging inward from all 4 sides & 4 corners toward center
    val boltCount = 8
    val tick = (t * 7.5f).toInt()
    for (b in 0 until boltCount) {
        val cycle = 1.7f + (b % 3) * 0.45f
        val localPhase = (t + b * 0.37f) % cycle
        if (localPhase > 0.52f) continue
        val intensityFactor = sin((localPhase / 0.52f) * PI.toFloat()).coerceIn(0f, 1f)
        val alpha = (0.35f + intensityFactor * 0.55f) * mult.coerceAtMost(1.25f)

        val rng = Random(tick * 97 + b * 131 + 17)
        val start = when (b % 8) {
            0 -> Offset(w * (0.25f + rng.nextFloat() * 0.5f), 0f)
            1 -> Offset(w * (0.25f + rng.nextFloat() * 0.5f), h)
            2 -> Offset(0f, h * (0.25f + rng.nextFloat() * 0.5f))
            3 -> Offset(w, h * (0.25f + rng.nextFloat() * 0.5f))
            4 -> Offset(0f, 0f)
            5 -> Offset(w, 0f)
            6 -> Offset(0f, h)
            else -> Offset(w, h)
        }

        val segments = 8
        val dx = cx - start.x
        val dy = cy - start.y
        val len = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
        val perpX = -dy / len
        val perpY = dx / len

        val path = Path().apply { moveTo(start.x, start.y) }
        for (s in 1 until segments) {
            val f = s.toFloat() / segments
            val jitter = (rng.nextFloat() - 0.5f) * 58f * (1f - f * 0.55f)
            val px = start.x + dx * f + perpX * jitter
            val py = start.y + dy * f + perpY * jitter
            path.lineTo(px, py)
        }
        path.lineTo(cx, cy)

        drawPath(
            path = path,
            color = Color(0xFF0EA5E9).copy(alpha = (alpha * 0.40f).coerceIn(0f, 0.55f)),
            style = Stroke(width = 10f, cap = StrokeCap.Round),
        )
        drawPath(
            path = path,
            color = Color(0xFF38BDF8).copy(alpha = (alpha * 0.78f).coerceIn(0f, 0.85f)),
            style = Stroke(width = 4.2f, cap = StrokeCap.Round),
        )
        drawPath(
            path = path,
            color = Color(0xFFE0F2FE).copy(alpha = alpha.coerceIn(0f, 0.95f)),
            style = Stroke(width = 1.8f, cap = StrokeCap.Round),
        )
    }

    // Inward-rushing blue sparks converging toward the center
    val sparkCount = (seeds.size * mult.coerceAtMost(1.25f)).toInt().coerceAtMost(seeds.size)
    for (i in 0 until sparkCount) {
        val p = seeds[i]
        val angle = p.phase + t * 0.15f * p.drift
        val distFrac = 1f - ((p.y + t * (0.32f + p.speed * 0.35f)) % 1f)
        val r = distFrac * maxR
        val x = cx + cos(angle) * r
        val y = cy + sin(angle) * r
        val a = (sin(distFrac * PI.toFloat()).coerceIn(0f, 1f) * p.alpha * 0.75f * mult).coerceIn(0f, 0.9f)
        drawCircle(
            color = Color(0xFF38BDF8).copy(alpha = a * 0.35f),
            radius = (3f + p.size * 3.5f),
            center = Offset(x, y),
        )
        drawCircle(
            color = Color(0xFFE0F2FE).copy(alpha = a),
            radius = (1.3f + p.size * 1.4f),
            center = Offset(x, y),
        )
    }
}

private fun DrawScope.drawVoidRift(
    seeds: List<ParticleSeed>,
    t: Float,
    mult: Float,
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.45f
    val maxR = kotlin.math.min(w, h) * 0.55f

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF7C3AED).copy(alpha = (0.16f * mult).coerceAtMost(0.28f)),
                Color(0xFF4C1D95).copy(alpha = (0.08f * mult).coerceAtMost(0.16f)),
                Color.Transparent,
            ),
            center = Offset(cx, cy),
            radius = maxR,
        ),
        radius = maxR,
        center = Offset(cx, cy),
    )

    val count = (seeds.size * mult.coerceAtMost(1.3f)).toInt().coerceAtMost(seeds.size)
    for (i in 0 until count) {
        val p = seeds[i]
        val spiralAngle = p.phase + t * (0.55f + p.speed * 0.45f)
        val radius = ((p.y + t * 0.08f) % 1f) * maxR * 1.35f
        val x = cx + cos(spiralAngle) * radius
        val y = cy + sin(spiralAngle) * radius
        val col = if (i % 3 == 0) Color(0xFFE879F9) else Color(0xFFA855F7)
        val a = (0.22f + p.alpha * 0.45f) * mult.coerceAtMost(1.25f)
        drawCircle(
            color = col.copy(alpha = a.coerceIn(0.05f, 0.8f)),
            radius = 1.8f + p.size * 2.5f,
            center = Offset(x, y),
        )
    }
}

private fun DrawScope.drawGoldenDust(
    seeds: List<ParticleSeed>,
    t: Float,
    mult: Float,
) {
    val w = size.width
    val h = size.height
    val count = (seeds.size * mult.coerceAtMost(1.3f)).toInt().coerceAtMost(seeds.size)
    for (i in 0 until count) {
        val p = seeds[i]
        val yFrac = (p.y - t * (0.04f + p.speed * 0.05f)) % 1.0f
        val y = ((yFrac + 1f) % 1f) * h
        val x = ((p.x * w + sin(t * 0.9f + p.phase) * 30f) % w + w) % w
        val shimmer = 0.35f + 0.65f * ((sin(t * (2.2f + p.speed) + p.phase) + 1f) * 0.5f)
        val a = (shimmer * p.alpha * 0.65f * mult).coerceIn(0.04f, 0.82f)
        val r = 2.0f + p.size * 3.8f
        val col = if (i % 2 == 0) Color(0xFFFDE68A) else Color(0xFFF59E0B)

        drawCircle(
            color = col.copy(alpha = a * 0.22f),
            radius = r * 2.8f,
            center = Offset(x, y),
        )
        drawCircle(
            color = col.copy(alpha = a),
            radius = r,
            center = Offset(x, y),
        )
    }
}

private fun DrawScope.drawBloodMoon(
    seeds: List<ParticleSeed>,
    t: Float,
    mult: Float,
) {
    val w = size.width
    val h = size.height
    val pulse = 0.09f + 0.03f * sin(t * 1.8f)
    drawRect(
        brush = Brush.verticalGradient(
            0f to Color(0xFF991B1B).copy(alpha = (pulse * mult).coerceAtMost(0.22f)),
            0.45f to Color.Transparent,
            1f to Color(0xFF7F1D1D).copy(alpha = (pulse * 1.1f * mult).coerceAtMost(0.24f)),
        ),
    )

    val count = (seeds.size * mult.coerceAtMost(1.3f)).toInt().coerceAtMost(seeds.size)
    for (i in 0 until count) {
        val p = seeds[i]
        val prog = (p.y + t * (0.08f + p.speed * 0.12f)) % 1f
        val y = h * (1.05f - prog * 1.1f)
        val x = ((p.x * w + sin(t * 1.6f + p.phase) * 34f) % w + w) % w
        val a = (sin(prog * PI.toFloat()).coerceIn(0f, 1f) * p.alpha * 0.72f * mult).coerceIn(0f, 0.88f)
        val col = if (i % 3 == 0) Color(0xFFF87171) else Color(0xFFDC2626)
        drawCircle(
            color = col.copy(alpha = a * 0.3f),
            radius = (2.5f + p.size * 3.2f) * 2.2f,
            center = Offset(x, y),
        )
        drawCircle(
            color = col.copy(alpha = a),
            radius = 2.0f + p.size * 2.4f,
            center = Offset(x, y),
        )
    }
}

private fun DrawScope.drawFrostShards(
    seeds: List<ParticleSeed>,
    t: Float,
    mult: Float,
) {
    val w = size.width
    val h = size.height
    drawRect(
        brush = Brush.verticalGradient(
            0f to Color(0xFF06B6D4).copy(alpha = (0.08f * mult).coerceAtMost(0.16f)),
            0.3f to Color.Transparent,
            0.8f to Color.Transparent,
            1f to Color(0xFF38BDF8).copy(alpha = (0.08f * mult).coerceAtMost(0.16f)),
        ),
    )

    val count = (seeds.size * mult.coerceAtMost(1.3f)).toInt().coerceAtMost(seeds.size)
    for (i in 0 until count) {
        val p = seeds[i]
        val y = ((p.y + t * (0.05f + p.speed * 0.08f)) % 1.08f - 0.04f) * h
        val x = ((p.x * w + sin(t * 1.1f + p.phase) * 20f) % w + w) % w
        val twinkle = 0.3f + 0.7f * ((sin(t * 3.2f + p.phase) + 1f) * 0.5f)
        val a = (twinkle * p.alpha * 0.72f * mult).coerceIn(0.05f, 0.88f)
        val s = 4f + p.size * 5f
        val col = if (i % 2 == 0) Color(0xFFCFFAFE) else Color(0xFF67E8F9)
        drawLine(
            color = col.copy(alpha = a),
            start = Offset(x - s, y),
            end = Offset(x + s, y),
            strokeWidth = 1.6f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = col.copy(alpha = a),
            start = Offset(x, y - s),
            end = Offset(x, y + s),
            strokeWidth = 1.6f,
            cap = StrokeCap.Round,
        )
    }
}


// ============================================================================
// REALISTIC EFFECTS SUITE (8)
// ============================================================================

private fun DrawScope.drawRealisticThunder(
    seeds: List<ParticleSeed>,
    t: Float,
    mult: Float,
) {
    val w = size.width
    val h = size.height

    // 1. Stormy dark cloud canopy at top
    drawRect(
        brush = Brush.verticalGradient(
            0f to Color(0xFF0B1120).copy(alpha = (0.34f * mult).coerceAtMost(0.45f)),
            0.28f to Color(0xFF1E293B).copy(alpha = (0.14f * mult).coerceAtMost(0.22f)),
            0.55f to Color.Transparent,
        ),
    )

    // 2. Wind-slanted heavy storm rain
    val rainCount = (seeds.size * mult.coerceAtMost(1.25f)).toInt().coerceAtMost(seeds.size)
    for (i in 0 until rainCount) {
        val p = seeds[i]
        val fall = (p.y + t * (1.25f + p.speed * 0.95f)) % 1.15f - 0.08f
        val y = fall * h
        val x = ((p.x * w - fall * w * 0.22f) % w + w) % w
        val len = 26f + p.size * 24f
        val alpha = (0.12f + p.alpha * 0.22f) * mult.coerceAtMost(1.2f)
        drawLine(
            color = Color(0xFFBAE6FD).copy(alpha = alpha.coerceIn(0f, 0.42f)),
            start = Offset(x, y),
            end = Offset(x - len * 0.26f, y + len),
            strokeWidth = 1.2f + p.size * 0.6f,
            cap = StrokeCap.Round,
        )
    }

    // 3. Realistic multi-pulse forked lightning strike (double-flicker realism)
    val cycle = 3.8f
    val phase = t % cycle
    val boltIndex = (t / cycle).toInt()
    val flashIntensity = when {
        phase in 0.0f..0.11f -> sin((phase / 0.11f) * PI.toFloat())
        phase in 0.16f..0.34f -> sin(((phase - 0.16f) / 0.18f) * PI.toFloat()) * 0.85f
        phase in 0.37f..0.44f -> sin(((phase - 0.37f) / 0.07f) * PI.toFloat()) * 0.45f
        else -> 0f
    }

    if (flashIntensity > 0.02f) {
        val rng = Random(boltIndex * 1009 + 73)
        val originX = w * (0.18f + rng.nextFloat() * 0.64f)

        // Cloud illumination glow around strike origin
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFE0F2FE).copy(alpha = (0.34f * flashIntensity * mult).coerceAtMost(0.45f)),
                    Color(0xFF60A5FA).copy(alpha = (0.16f * flashIntensity * mult).coerceAtMost(0.24f)),
                    Color.Transparent,
                ),
                center = Offset(originX, h * 0.05f),
                radius = w * 0.72f,
            ),
            radius = w * 0.72f,
            center = Offset(originX, h * 0.05f),
        )

        // Subtle atmospheric sky flash
        drawRect(
            color = Color(0xFFE0F2FE).copy(alpha = (0.14f * flashIntensity * mult).coerceAtMost(0.22f)),
        )

        // Main jagged trunk from top cloud to lower screen
        val mainPoints = mutableListOf<Offset>()
        var curX = originX
        var curY = 0f
        mainPoints.add(Offset(curX, curY))
        val steps = 14
        val endY = h * (0.72f + rng.nextFloat() * 0.24f)
        for (s in 1..steps) {
            curY = (endY / steps) * s
            curX += (rng.nextFloat() - 0.48f) * w * 0.14f
            curX = curX.coerceIn(w * 0.05f, w * 0.95f)
            mainPoints.add(Offset(curX, curY))
        }

        val mainPath = Path().apply {
            moveTo(mainPoints[0].x, mainPoints[0].y)
            for (k in 1 until mainPoints.size) lineTo(mainPoints[k].x, mainPoints[k].y)
        }

        val a = flashIntensity.coerceIn(0f, 1f)
        // Wide atmospheric blue-violet halo
        drawPath(mainPath, Color(0xFF3B82F6).copy(alpha = (a * 0.28f).coerceAtMost(0.45f)), style = Stroke(18f, cap = StrokeCap.Round))
        // Mid electric cyan glow
        drawPath(mainPath, Color(0xFF93C5FD).copy(alpha = (a * 0.68f).coerceAtMost(0.85f)), style = Stroke(7f, cap = StrokeCap.Round))
        // White-hot plasma core
        drawPath(mainPath, Color(0xFFFFFFFF).copy(alpha = (a * 0.96f).coerceAtMost(0.98f)), style = Stroke(2.4f, cap = StrokeCap.Round))

        // Forked secondary branches off main trunk
        for (b in 0 until 4) {
            val anchorIdx = 2 + rng.nextInt((steps - 4).coerceAtLeast(1))
            val anchor = mainPoints[anchorIdx]
            val dir = if (b % 2 == 0) 1f else -1f
            var bx = anchor.x
            var by = anchor.y
            val bPath = Path().apply { moveTo(bx, by) }
            val branchSteps = 5 + rng.nextInt(3)
            for (bs in 1..branchSteps) {
                bx += dir * (w * 0.035f + rng.nextFloat() * w * 0.05f) + (rng.nextFloat() - 0.5f) * 24f
                by += h * (0.04f + rng.nextFloat() * 0.04f)
                bPath.lineTo(bx, by)
            }
            drawPath(bPath, Color(0xFF60A5FA).copy(alpha = a * 0.45f), style = Stroke(4.5f, cap = StrokeCap.Round))
            drawPath(bPath, Color(0xFFE0F2FE).copy(alpha = a * 0.80f), style = Stroke(1.5f, cap = StrokeCap.Round))
        }
    }
}

private fun DrawScope.drawRealisticFire(
    seeds: List<ParticleSeed>,
    t: Float,
    mult: Float,
) {
    val w = size.width
    val h = size.height

    // 1. Warm bottom hearth glow & flickering radiance
    val flicker = 0.82f + 0.18f * sin(t * 9.5f) * cos(t * 4.3f)
    drawRect(
        brush = Brush.verticalGradient(
            0.0f to Color.Transparent,
            0.52f to Color.Transparent,
            0.78f to Color(0xFF9A3412).copy(alpha = (0.12f * flicker * mult).coerceAtMost(0.24f)),
            0.92f to Color(0xFFEA580C).copy(alpha = (0.24f * flicker * mult).coerceAtMost(0.36f)),
            1.0f to Color(0xFFFACC15).copy(alpha = (0.22f * flicker * mult).coerceAtMost(0.34f)),
        ),
    )

    // 2. Layered volumetric dancing flame tongues along bottom edge
    val tongueCount = 14
    for (i in 0 until tongueCount) {
        val frac = (i + 0.5f) / tongueCount
        val baseX = frac * w
        val wave1 = sin(t * (3.6f + (i % 4) * 0.7f) + i * 1.4f)
        val wave2 = cos(t * (5.2f + (i % 3) * 0.9f) + i * 2.1f)
        val flameH = h * (0.11f + 0.07f * ((wave1 + 1f) * 0.5f) + 0.03f * wave2) * mult.coerceIn(0.6f, 1.35f)
        val flameW = (w / tongueCount) * 1.45f
        val tipX = baseX + wave1 * 26f + wave2 * 12f
        val tipY = h - flameH

        // Outer red-orange flame
        val outerPath = Path().apply {
            moveTo(baseX - flameW * 0.65f, h + 10f)
            quadraticTo(baseX - flameW * 0.35f + wave2 * 14f, h - flameH * 0.52f, tipX, tipY)
            quadraticTo(baseX + flameW * 0.35f + wave1 * 14f, h - flameH * 0.48f, baseX + flameW * 0.65f, h + 10f)
            close()
        }
        drawPath(
            path = outerPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFDC2626).copy(alpha = (0.26f * mult).coerceAtMost(0.38f)),
                    Color(0xFFF97316).copy(alpha = (0.34f * mult).coerceAtMost(0.46f)),
                    Color(0xFFF59E0B).copy(alpha = (0.30f * mult).coerceAtMost(0.42f)),
                ),
                startY = tipY,
                endY = h,
            ),
        )

        // Bright yellow-white inner core tongue
        val innerH = flameH * 0.58f
        val innerPath = Path().apply {
            moveTo(baseX - flameW * 0.32f, h + 6f)
            quadraticTo(baseX - flameW * 0.12f + wave1 * 8f, h - innerH * 0.55f, baseX + wave2 * 10f, h - innerH)
            quadraticTo(baseX + flameW * 0.12f + wave2 * 8f, h - innerH * 0.55f, baseX + flameW * 0.32f, h + 6f)
            close()
        }
        drawPath(
            path = innerPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFFDE047).copy(alpha = (0.28f * mult).coerceAtMost(0.40f)),
                    Color(0xFFFFFBEB).copy(alpha = (0.34f * mult).coerceAtMost(0.45f)),
                ),
                startY = h - innerH,
                endY = h,
            ),
        )
    }

    // 3. Rising turbulent glowing embers & drifting smoke wisps
    val count = (seeds.size * mult.coerceAtMost(1.3f)).toInt().coerceAtMost(seeds.size)
    for (i in 0 until count) {
        val p = seeds[i]
        val prog = (p.y + t * (0.14f + p.speed * 0.22f)) % 1.0f
        val y = h * (1.02f - prog * 1.05f)
        val sway = sin(t * (2.6f + p.speed) + p.phase) * (24f + prog * 36f)
        val x = ((p.x * w + sway) % w + w) % w
        val fade = sin(prog * PI.toFloat()).coerceIn(0f, 1f)

        if (i % 5 == 0) {
            // Soft rising smoke puff
            val smokeA = (fade * 0.08f * mult).coerceIn(0f, 0.14f)
            drawCircle(
                color = Color(0xFF94A3B8).copy(alpha = smokeA),
                radius = 12f + prog * 28f * p.size,
                center = Offset(x, y),
            )
        } else {
            // Glowing ember spark
            val emberA = (fade * p.alpha * 0.85f * mult).coerceIn(0f, 0.95f)
            val col = when (i % 3) {
                0 -> Color(0xFFFEF08A)
                1 -> Color(0xFFFB923C)
                else -> Color(0xFFEF4444)
            }
            val r = (1.6f + p.size * 2.2f) * (1f - prog * 0.35f)
            drawCircle(col.copy(alpha = emberA * 0.28f), radius = r * 2.6f, center = Offset(x, y))
            drawCircle(col.copy(alpha = emberA), radius = r, center = Offset(x, y))
        }
    }
}

private fun DrawScope.drawRealisticRainstorm(
    seeds: List<ParticleSeed>,
    t: Float,
    mult: Float,
) {
    val w = size.width
    val h = size.height

    // Atmospheric misty glass vignette
    drawRect(
        brush = Brush.verticalGradient(
            0f to Color(0xFF0F172A).copy(alpha = (0.14f * mult).coerceAtMost(0.24f)),
            0.5f to Color.Transparent,
            1f to Color(0xFF38BDF8).copy(alpha = (0.12f * mult).coerceAtMost(0.20f)),
        ),
    )

    val count = (seeds.size * mult.coerceAtMost(1.3f)).toInt().coerceAtMost(seeds.size)
    for (i in 0 until count) {
        val p = seeds[i]
        val depth = 0.5f + (i % 3) * 0.35f
        val fall = (p.y + t * (1.1f + p.speed * 0.9f) * depth) % 1.15f - 0.07f
        val y = fall * h
        val x = ((p.x * w - fall * w * 0.20f) % w + w) % w
        val len = (18f + p.size * 22f) * depth
        val a = (0.12f + p.alpha * 0.26f) * depth * mult.coerceAtMost(1.2f)
        drawLine(
            color = Color(0xFFBAE6FD).copy(alpha = a.coerceIn(0f, 0.45f)),
            start = Offset(x, y),
            end = Offset(x - len * 0.22f, y + len),
            strokeWidth = 0.9f + depth * 0.8f,
            cap = StrokeCap.Round,
        )
    }

    // Subtle raindrop splash ripples hitting glass
    for (r in 0 until 8) {
        val p = seeds[r]
        val prog = (t * (0.6f + p.speed * 0.35f) + p.phase) % 1.0f
        val rx = p.x * w
        val ry = p.y * h
        val alpha = ((1f - prog) * 0.26f * mult).coerceIn(0f, 0.35f)
        drawCircle(
            color = Color(0xFFE0F2FE).copy(alpha = alpha),
            radius = 4f + prog * 26f,
            center = Offset(rx, ry),
            style = Stroke(width = 1.4f),
        )
    }
}

private fun DrawScope.drawRealisticBlizzard(
    seeds: List<ParticleSeed>,
    t: Float,
    mult: Float,
) {
    val w = size.width
    val h = size.height

    // Freezing whiteout edge haze
    drawRect(
        brush = Brush.verticalGradient(
            0f to Color(0xFFE0F2FE).copy(alpha = (0.12f * mult).coerceAtMost(0.20f)),
            0.35f to Color.Transparent,
            0.75f to Color.Transparent,
            1f to Color(0xFFBAE6FD).copy(alpha = (0.14f * mult).coerceAtMost(0.22f)),
        ),
    )

    val gust = sin(t * 0.9f) * 0.25f + 0.55f
    val count = (seeds.size * mult.coerceAtMost(1.3f)).toInt().coerceAtMost(seeds.size)
    for (i in 0 until count) {
        val p = seeds[i]
        val layer = i % 3 // 0=far, 1=mid, 2=near
        val speedFactor = 0.5f + layer * 0.45f
        val y = ((p.y + t * (0.18f + p.speed * 0.24f) * speedFactor) % 1.08f - 0.04f) * h
        val x = ((p.x * w + t * w * 0.32f * gust * speedFactor + sin(t * 2.5f + p.phase) * 18f) % w + w) % w
        val r = (1.5f + p.size * 2.2f) * (0.65f + layer * 0.55f)
        val a = (p.alpha * (0.35f + layer * 0.18f) * mult).coerceIn(0.06f, 0.85f)
        drawCircle(Color(0xFFE0F2FE).copy(alpha = a * 0.28f), radius = r * 2.1f, center = Offset(x, y))
        drawCircle(Color.White.copy(alpha = a), radius = r, center = Offset(x, y))
    }
}

private fun DrawScope.drawRealisticFog(
    seeds: List<ParticleSeed>,
    t: Float,
    mult: Float,
) {
    val w = size.width
    val h = size.height
    val bankCount = 10.coerceAtMost(seeds.size)
    for (i in 0 until bankCount) {
        val p = seeds[i]
        val dir = if (i % 2 == 0) 1f else -1f
        val cx = ((p.x * w + dir * t * (18f + p.speed * 22f)) % (w * 1.6f) + w * 1.6f) % (w * 1.6f) - w * 0.3f
        val cy = p.y * h + sin(t * 0.35f + p.phase) * 24f
        val rad = w * (0.38f + p.size * 0.28f)
        val a = (0.08f + p.alpha * 0.06f) * mult.coerceAtMost(1.35f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFCBD5E1).copy(alpha = a.coerceAtMost(0.20f)),
                    Color(0xFF94A3B8).copy(alpha = (a * 0.45f).coerceAtMost(0.10f)),
                    Color.Transparent,
                ),
                center = Offset(cx, cy),
                radius = rad,
            ),
            radius = rad,
            center = Offset(cx, cy),
        )
    }
}

private fun DrawScope.drawRealisticSunbeams(
    seeds: List<ParticleSeed>,
    t: Float,
    mult: Float,
) {
    val w = size.width
    val h = size.height
    val origin = Offset(w * 0.12f, -h * 0.08f)

    // Warm sun corner glow
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFEF08A).copy(alpha = (0.22f * mult).coerceAtMost(0.32f)),
                Color(0xFFF59E0B).copy(alpha = (0.09f * mult).coerceAtMost(0.15f)),
                Color.Transparent,
            ),
            center = Offset(w * 0.12f, 0f),
            radius = w * 0.7f,
        ),
        radius = w * 0.7f,
        center = Offset(w * 0.12f, 0f),
    )

    // 6 volumetric diagonal god-rays
    for (r in 0 until 6) {
        val sway = sin(t * (0.35f + r * 0.08f) + r * 1.3f) * w * 0.06f
        val spread = w * (0.14f + r * 0.17f) + sway
        val beamW = w * (0.09f + (r % 2) * 0.05f)
        val beamAlpha = (0.06f + 0.03f * sin(t * 0.9f + r)) * mult.coerceAtMost(1.35f)
        val path = Path().apply {
            moveTo(origin.x, origin.y)
            lineTo(spread - beamW * 0.5f, h * 1.05f)
            lineTo(spread + beamW * 0.5f, h * 1.05f)
            close()
        }
        drawPath(
            path = path,
            brush = Brush.verticalGradient(
                0f to Color(0xFFFEF08A).copy(alpha = beamAlpha.coerceAtMost(0.16f)),
                0.65f to Color(0xFFFDE68A).copy(alpha = (beamAlpha * 0.45f).coerceAtMost(0.08f)),
                1f to Color.Transparent,
            ),
        )
    }

    // Floating sunlit dust motes
    val count = (seeds.size * mult.coerceAtMost(1.2f)).toInt().coerceAtMost(seeds.size)
    for (i in 0 until count) {
        val p = seeds[i]
        val x = ((p.x * w + sin(t * 0.55f + p.phase) * 24f) % w + w) % w
        val y = ((p.y * h + cos(t * 0.45f + p.phase) * 20f) % h + h) % h
        val a = (0.2f + 0.45f * ((sin(t * 1.8f + p.phase) + 1f) * 0.5f)) * mult.coerceAtMost(1.2f)
        drawCircle(Color(0xFFFEF9C3).copy(alpha = a.coerceIn(0f, 0.7f)), radius = 1.4f + p.size * 1.8f, center = Offset(x, y))
    }
}

private fun DrawScope.drawRealisticOcean(
    seeds: List<ParticleSeed>,
    t: Float,
    mult: Float,
) {
    val w = size.width
    val h = size.height

    // Underwater caustic light bands
    for (b in 0 until 5) {
        val yBase = h * (0.12f + b * 0.2f)
        val path = Path()
        path.moveTo(0f, yBase)
        var x = 0f
        while (x <= w + 40f) {
            val y = yBase + sin(x * 0.012f + t * (0.9f + b * 0.15f) + b) * 18f
            path.lineTo(x, y)
            x += 40f
        }
        drawPath(
            path = path,
            color = Color(0xFF38BDF8).copy(alpha = (0.09f * mult).coerceAtMost(0.16f)),
            style = Stroke(width = 14f, cap = StrokeCap.Round),
        )
    }

    // Rising micro-bubbles
    val count = (seeds.size * mult.coerceAtMost(1.25f)).toInt().coerceAtMost(seeds.size)
    for (i in 0 until count) {
        val p = seeds[i]
        val prog = (p.y + t * (0.07f + p.speed * 0.10f)) % 1f
        val y = h * (1.04f - prog * 1.08f)
        val x = ((p.x * w + sin(t * 1.8f + p.phase) * 16f) % w + w) % w
        val r = 2.2f + p.size * 4.5f
        val a = (sin(prog * PI.toFloat()).coerceIn(0f, 1f) * p.alpha * 0.55f * mult).coerceIn(0f, 0.72f)
        drawCircle(Color(0xFFBAE6FD).copy(alpha = a), radius = r, center = Offset(x, y), style = Stroke(width = 1.3f))
        drawCircle(Color.White.copy(alpha = a * 0.7f), radius = r * 0.28f, center = Offset(x - r * 0.3f, y - r * 0.3f))
    }
}

private fun DrawScope.drawRealisticVolcanicAsh(
    seeds: List<ParticleSeed>,
    t: Float,
    mult: Float,
) {
    val w = size.width
    val h = size.height

    drawRect(
        brush = Brush.verticalGradient(
            0f to Color(0xFF1C1917).copy(alpha = (0.16f * mult).coerceAtMost(0.24f)),
            0.7f to Color.Transparent,
            1f to Color(0xFF7F1D1D).copy(alpha = (0.18f * mult).coerceAtMost(0.28f)),
        ),
    )

    val count = (seeds.size * mult.coerceAtMost(1.3f)).toInt().coerceAtMost(seeds.size)
    for (i in 0 until count) {
        val p = seeds[i]
        val isSpark = i % 4 == 0
        if (isSpark) {
            val prog = (p.y + t * (0.11f + p.speed * 0.14f)) % 1f
            val y = h * (1.03f - prog * 1.06f)
            val x = ((p.x * w + sin(t * 2.1f + p.phase) * 32f) % w + w) % w
            val a = (sin(prog * PI.toFloat()).coerceIn(0f, 1f) * 0.85f * mult).coerceIn(0f, 0.92f)
            drawCircle(Color(0xFFF97316).copy(alpha = a), radius = 1.8f + p.size * 2f, center = Offset(x, y))
        } else {
            val y = ((p.y + t * (0.04f + p.speed * 0.06f)) % 1.08f - 0.04f) * h
            val x = ((p.x * w + t * 18f * p.drift + sin(t * 1.2f + p.phase) * 26f) % w + w) % w
            val a = (p.alpha * 0.50f * mult).coerceIn(0.05f, 0.65f)
            drawOval(
                color = Color(0xFFA8A29E).copy(alpha = a),
                topLeft = Offset(x, y),
                size = Size(3f + p.size * 4f, 2f + p.size * 2.5f),
            )
        }
    }
}

// ============================================================================
// 18 ADDITIONAL ATMOSPHERIC, COSMIC & NEON EFFECTS
// ============================================================================

private fun DrawScope.drawMeteorShower(seeds: List<ParticleSeed>, t: Float, mult: Float) {
    val w = size.width
    val h = size.height
    val count = (seeds.size * mult.coerceAtMost(1.25f)).toInt().coerceAtMost(seeds.size)
    for (i in 0 until count) {
        val p = seeds[i]
        if (i < 10) {
            val cycle = 1.6f + p.speed * 1.4f
            val prog = (t + p.phase) % cycle
            if (prog < 0.7f) {
                val f = prog / 0.7f
                val sx = p.x * w * 1.2f
                val sy = p.y * h * 0.45f
                val ex = sx - f * w * 0.55f
                val ey = sy + f * h * 0.55f
                val tailX = ex + 65f * p.size
                val tailY = ey - 65f * p.size
                val a = (sin(f * PI.toFloat()).coerceIn(0f, 1f) * 0.92f * mult).coerceIn(0f, 0.96f)
                drawLine(
                    brush = Brush.linearGradient(listOf(Color.White.copy(alpha = a), Color(0xFF38BDF8).copy(alpha = a * 0.5f), Color.Transparent), Offset(ex, ey), Offset(tailX, tailY)),
                    start = Offset(ex, ey),
                    end = Offset(tailX, tailY),
                    strokeWidth = 2.4f + p.size * 1.2f,
                    cap = StrokeCap.Round,
                )
            }
        } else {
            val twinkle = 0.25f + 0.75f * ((sin(t * (2.5f + p.speed) + p.phase) + 1f) * 0.5f)
            drawCircle(Color(0xFFE0F2FE).copy(alpha = (twinkle * 0.55f * mult).coerceIn(0f, 0.8f)), radius = 1.1f + p.size * 1.2f, center = Offset(p.x * w, p.y * h))
        }
    }
}

private fun DrawScope.drawSolarFlare(seeds: List<ParticleSeed>, t: Float, mult: Float) {
    val w = size.width
    val h = size.height
    val center = Offset(w * 0.5f, -h * 0.12f)
    val pulse = 0.85f + 0.15f * sin(t * 2.2f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFEF08A).copy(alpha = (0.24f * pulse * mult).coerceAtMost(0.36f)),
                Color(0xFFFB923C).copy(alpha = (0.14f * pulse * mult).coerceAtMost(0.24f)),
                Color.Transparent,
            ),
            center = center,
            radius = w * 0.95f,
        ),
        radius = w * 0.95f,
        center = center,
    )
    for (i in 0 until seeds.size) {
        val p = seeds[i]
        val prog = (p.y + t * (0.14f + p.speed * 0.18f)) % 1f
        val angle = 0.25f + p.x * (PI.toFloat() - 0.5f)
        val r = prog * h * 0.95f
        val x = w * 0.5f + cos(angle) * r
        val y = sin(angle) * r
        val a = (sin(prog * PI.toFloat()).coerceIn(0f, 1f) * 0.7f * mult).coerceIn(0f, 0.85f)
        drawCircle(Color(0xFFFDBA74).copy(alpha = a), radius = 1.8f + p.size * 2.2f, center = Offset(x, y))
    }
}

private fun DrawScope.drawPlasmaStorm(seeds: List<ParticleSeed>, t: Float, mult: Float) {
    val w = size.width
    val h = size.height
    val tick = (t * 8f).toInt()
    for (b in 0 until 4) {
        val rng = Random(tick * 71 + b * 193)
        val col = if (b % 2 == 0) Color(0xFFE879F9) else Color(0xFF22D3EE)
        var x = if (b % 2 == 0) 0f else w
        var y = h * (0.15f + rng.nextFloat() * 0.7f)
        val path = Path().apply { moveTo(x, y) }
        val targetX = if (b % 2 == 0) w else 0f
        for (s in 1..8) {
            val f = s / 8f
            x = if (b % 2 == 0) w * f else w * (1f - f)
            y += (rng.nextFloat() - 0.5f) * h * 0.12f
            path.lineTo(x, y)
        }
        val a = (0.35f + 0.35f * sin(t * 6f + b)) * mult.coerceAtMost(1.25f)
        drawPath(path, col.copy(alpha = (a * 0.35f).coerceIn(0f, 0.5f)), style = Stroke(8f, cap = StrokeCap.Round))
        drawPath(path, Color.White.copy(alpha = (a * 0.75f).coerceIn(0f, 0.85f)), style = Stroke(1.8f, cap = StrokeCap.Round))
    }
    for (i in 0 until seeds.size) {
        val p = seeds[i]
        val x = ((p.x * w + cos(t * 2f + p.phase) * 30f) % w + w) % w
        val y = ((p.y * h + sin(t * 2f + p.phase) * 30f) % h + h) % h
        val col = if (i % 2 == 0) Color(0xFFE879F9) else Color(0xFF22D3EE)
        drawCircle(col.copy(alpha = (p.alpha * 0.5f * mult).coerceAtMost(0.75f)), radius = 1.6f + p.size * 1.8f, center = Offset(x, y))
    }
}

private fun DrawScope.drawMatrixCode(seeds: List<ParticleSeed>, t: Float, mult: Float) {
    val w = size.width
    val h = size.height
    val count = (seeds.size * mult.coerceAtMost(1.3f)).toInt().coerceAtMost(seeds.size)
    for (i in 0 until count) {
        val p = seeds[i]
        val colX = ((p.x * 26f).toInt() + 0.5f) * (w / 26f)
        val headY = ((p.y + t * (0.28f + p.speed * 0.36f)) % 1.25f - 0.1f) * h
        val segs = 6
        for (s in 0 until segs) {
            val sy = headY - s * 14f
            val a = ((1f - s.toFloat() / segs) * 0.65f * p.alpha * mult).coerceIn(0f, 0.85f)
            val col = if (s == 0) Color(0xFFDCFCE7) else Color(0xFF22C55E)
            drawRoundRect(
                color = col.copy(alpha = a),
                topLeft = Offset(colX - 2f, sy),
                size = Size(4f, 9f),
                cornerRadius = CornerRadius(2f, 2f),
            )
        }
    }
}

private fun DrawScope.drawNeonPulse(t: Float, mult: Float) {
    val w = size.width
    val h = size.height
    val pulse = 0.5f + 0.5f * sin(t * 2.4f)
    drawRect(
        brush = Brush.verticalGradient(
            0f to Color(0xFF06B6D4).copy(alpha = (0.14f * pulse * mult).coerceAtMost(0.24f)),
            0.35f to Color.Transparent,
            0.65f to Color.Transparent,
            1f to Color(0xFFF43F5E).copy(alpha = (0.16f * (1f - pulse * 0.4f) * mult).coerceAtMost(0.26f)),
        ),
    )
    val scanY = ((t * 0.22f) % 1f) * h
    drawLine(
        brush = Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFF22D3EE).copy(alpha = (0.45f * mult).coerceAtMost(0.65f)), Color(0xFFF43F5E).copy(alpha = (0.45f * mult).coerceAtMost(0.65f)), Color.Transparent)),
        start = Offset(0f, scanY),
        end = Offset(w, scanY),
        strokeWidth = 3f,
    )
}

private fun DrawScope.drawAutumnLeaves(seeds: List<ParticleSeed>, t: Float, mult: Float) {
    val w = size.width
    val h = size.height
    val count = (seeds.size * mult.coerceAtMost(1.25f)).toInt().coerceAtMost(seeds.size)
    val palette = listOf(Color(0xFFEA580C), Color(0xFFD97706), Color(0xFFDC2626), Color(0xFFF59E0B))
    for (i in 0 until count) {
        val p = seeds[i]
        val y = ((p.y + t * (0.07f + p.speed * 0.09f)) % 1.08f - 0.04f) * h
        val x = ((p.x * w + sin(t * 1.4f + p.phase) * 42f + t * 16f) % w + w) % w
        val angle = (t * 45f * p.drift + p.phase * 57f) % 360f
        val col = palette[i % palette.size]
        val a = (p.alpha * 0.72f * mult).coerceIn(0.08f, 0.85f)
        rotate(degrees = angle, pivot = Offset(x, y)) {
            drawOval(color = col.copy(alpha = a), topLeft = Offset(x - 6f * p.size, y - 3.5f * p.size), size = Size(12f * p.size, 7f * p.size))
        }
    }
}

private fun DrawScope.drawDandelionSeeds(seeds: List<ParticleSeed>, t: Float, mult: Float) {
    val w = size.width
    val h = size.height
    val count = (seeds.size * mult.coerceAtMost(1.25f)).toInt().coerceAtMost(seeds.size)
    for (i in 0 until count) {
        val p = seeds[i]
        val x = ((p.x * w + t * (22f + p.speed * 18f)) % (w + 40f)) - 20f
        val y = ((p.y * h + sin(t * 1.1f + p.phase) * 34f - t * 8f) % h + h) % h
        val a = (p.alpha * 0.65f * mult).coerceIn(0.08f, 0.8f)
        drawLine(Color.White.copy(alpha = a * 0.8f), Offset(x, y), Offset(x, y + 9f * p.size), strokeWidth = 1.2f)
        drawCircle(Color.White.copy(alpha = a * 0.35f), radius = 5f * p.size, center = Offset(x, y))
        drawCircle(Color.White.copy(alpha = a), radius = 1.8f * p.size, center = Offset(x, y))
    }
}

private fun DrawScope.drawFallingFeathers(seeds: List<ParticleSeed>, t: Float, mult: Float) {
    val w = size.width
    val h = size.height
    val count = (seeds.size * mult.coerceAtMost(1.2f)).toInt().coerceAtMost(seeds.size)
    for (i in 0 until count) {
        val p = seeds[i]
        val y = ((p.y + t * (0.045f + p.speed * 0.055f)) % 1.1f - 0.05f) * h
        val sway = sin(t * 1.3f + p.phase) * 52f
        val x = ((p.x * w + sway) % w + w) % w
        val tilt = cos(t * 1.3f + p.phase) * 38f
        val a = (p.alpha * 0.65f * mult).coerceIn(0.08f, 0.82f)
        rotate(degrees = tilt, pivot = Offset(x, y)) {
            drawOval(color = Color(0xFFF8FAFC).copy(alpha = a), topLeft = Offset(x - 10f * p.size, y - 3f * p.size), size = Size(20f * p.size, 6f * p.size))
        }
    }
}

private fun DrawScope.drawLanternSky(seeds: List<ParticleSeed>, t: Float, mult: Float) {
    val w = size.width
    val h = size.height
    val count = (seeds.size * mult.coerceAtMost(1.2f)).toInt().coerceAtMost(seeds.size)
    for (i in 0 until count) {
        val p = seeds[i]
        val prog = (p.y + t * (0.04f + p.speed * 0.05f)) % 1f
        val y = h * (1.06f - prog * 1.12f)
        val x = ((p.x * w + sin(t * 0.8f + p.phase) * 22f) % w + w) % w
        val a = (sin(prog * PI.toFloat()).coerceIn(0f, 1f) * p.alpha * 0.82f * mult).coerceIn(0f, 0.9f)
        val lw = 7f + p.size * 5f
        val lh = lw * 1.35f
        drawCircle(Color(0xFFF59E0B).copy(alpha = a * 0.25f), radius = lw * 1.8f, center = Offset(x, y))
        drawRoundRect(
            color = Color(0xFFFBBF24).copy(alpha = a),
            topLeft = Offset(x - lw * 0.5f, y - lh * 0.5f),
            size = Size(lw, lh),
            cornerRadius = CornerRadius(4f, 4f),
        )
        drawCircle(Color(0xFFFFFBEB).copy(alpha = a), radius = lw * 0.22f, center = Offset(x, y + lh * 0.2f))
    }
}

private fun DrawScope.drawCandleFlicker(seeds: List<ParticleSeed>, t: Float, mult: Float) {
    val w = size.width
    val h = size.height
    val flick = 0.84f + 0.16f * sin(t * 8.2f) * sin(t * 3.1f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFF59E0B).copy(alpha = (0.20f * flick * mult).coerceAtMost(0.30f)),
                Color(0xFF92400E).copy(alpha = (0.08f * flick * mult).coerceAtMost(0.15f)),
                Color.Transparent,
            ),
            center = Offset(w * 0.5f, h * 0.92f),
            radius = w * 0.9f,
        ),
        radius = w * 0.9f,
        center = Offset(w * 0.5f, h * 0.92f),
    )
    for (i in 0 until seeds.size) {
        val p = seeds[i]
        val y = ((p.y - t * 0.03f * p.speed) % 1f + 1f) % 1f * h
        val x = ((p.x * w + sin(t * 0.9f + p.phase) * 18f) % w + w) % w
        val a = (0.14f + p.alpha * 0.28f) * flick * mult.coerceAtMost(1.25f)
        drawCircle(Color(0xFFFDE68A).copy(alpha = a.coerceAtMost(0.45f)), radius = 4f + p.size * 7f, center = Offset(x, y))
    }
}

private fun DrawScope.drawGalaxyNebula(seeds: List<ParticleSeed>, t: Float, mult: Float) {
    val w = size.width
    val h = size.height
    val cx1 = w * 0.3f + sin(t * 0.25f) * 40f
    val cy1 = h * 0.35f + cos(t * 0.2f) * 30f
    val cx2 = w * 0.72f + cos(t * 0.22f) * 40f
    val cy2 = h * 0.65f + sin(t * 0.18f) * 30f
    drawCircle(Brush.radialGradient(listOf(Color(0xFF7C3AED).copy(alpha = (0.16f * mult).coerceAtMost(0.24f)), Color.Transparent), Offset(cx1, cy1), w * 0.65f), w * 0.65f, Offset(cx1, cy1))
    drawCircle(Brush.radialGradient(listOf(Color(0xFFEC4899).copy(alpha = (0.12f * mult).coerceAtMost(0.20f)), Color.Transparent), Offset(cx2, cy2), w * 0.60f), w * 0.60f, Offset(cx2, cy2))
    for (i in 0 until seeds.size) {
        val p = seeds[i]
        val tw = 0.25f + 0.75f * ((sin(t * (2.2f + p.speed) + p.phase) + 1f) * 0.5f)
        drawCircle(Color(0xFFF5F3FF).copy(alpha = (tw * p.alpha * 0.75f * mult).coerceAtMost(0.9f)), radius = 1f + p.size * 1.4f, center = Offset(p.x * w, p.y * h))
    }
}

private fun DrawScope.drawBlackHole(seeds: List<ParticleSeed>, t: Float, mult: Float) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.46f
    val coreR = min(w, h) * 0.11f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF000000).copy(alpha = 0.45f), Color(0xFFFB923C).copy(alpha = (0.24f * mult).coerceAtMost(0.36f)), Color.Transparent),
            center = Offset(cx, cy),
            radius = coreR * 3.0f,
        ),
        radius = coreR * 3.0f,
        center = Offset(cx, cy),
    )
    for (i in 0 until seeds.size) {
        val p = seeds[i]
        val orbitR = coreR * 1.25f + p.y * min(w, h) * 0.36f
        val angle = p.phase + t * (1.4f - p.y * 0.9f)
        val x = cx + cos(angle) * orbitR
        val y = cy + sin(angle) * orbitR * 0.46f
        val col = if (i % 2 == 0) Color(0xFFFDBA74) else Color(0xFFFEF08A)
        drawCircle(col.copy(alpha = (p.alpha * 0.72f * mult).coerceAtMost(0.88f)), radius = 1.4f + p.size * 1.8f, center = Offset(x, y))
    }
}

private fun DrawScope.drawSupernova(seeds: List<ParticleSeed>, t: Float, mult: Float) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.45f
    val maxR = hypot(cx.toDouble(), cy.toDouble()).toFloat()
    val wave = (t * 0.45f) % 1f
    drawCircle(
        color = Color(0xFFFEF08A).copy(alpha = ((1f - wave) * 0.28f * mult).coerceAtMost(0.38f)),
        radius = wave * maxR * 0.85f,
        center = Offset(cx, cy),
        style = Stroke(width = 3.5f),
    )
    for (i in 0 until seeds.size) {
        val p = seeds[i]
        val prog = (p.y + t * (0.26f + p.speed * 0.25f)) % 1f
        val r = prog * maxR
        val x = cx + cos(p.phase) * r
        val y = cy + sin(p.phase) * r
        val a = (sin(prog * PI.toFloat()).coerceIn(0f, 1f) * 0.8f * mult).coerceAtMost(0.92f)
        val col = if (i % 2 == 0) Color(0xFFFEF08A) else Color(0xFF38BDF8)
        drawCircle(col.copy(alpha = a), radius = 1.5f + p.size * 2.1f, center = Offset(x, y))
    }
}

private fun DrawScope.drawElectricAura(t: Float, mult: Float) {
    val w = size.width
    val h = size.height
    val tick = (t * 9f).toInt()
    val a = (0.45f + 0.35f * sin(t * 7f)) * mult.coerceAtMost(1.25f)
    for (edge in 0 until 4) {
        val rng = Random(tick * 53 + edge * 101)
        val path = Path()
        val segs = 10
        for (s in 0..segs) {
            val f = s.toFloat() / segs
            val jitter = (rng.nextFloat() - 0.5f) * 26f
            val pt = when (edge) {
                0 -> Offset(w * f, 8f + jitter.coerceAtLeast(0f))
                1 -> Offset(w * f, h - 8f - jitter.coerceAtLeast(0f))
                2 -> Offset(8f + jitter.coerceAtLeast(0f), h * f)
                else -> Offset(w - 8f - jitter.coerceAtLeast(0f), h * f)
            }
            if (s == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
        }
        drawPath(path, Color(0xFF38BDF8).copy(alpha = (a * 0.45f).coerceAtMost(0.65f)), style = Stroke(6f, cap = StrokeCap.Round))
        drawPath(path, Color(0xFFE0F2FE).copy(alpha = a.coerceAtMost(0.9f)), style = Stroke(1.8f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawToxicSpores(seeds: List<ParticleSeed>, t: Float, mult: Float) {
    val w = size.width
    val h = size.height
    drawRect(
        brush = Brush.verticalGradient(
            0f to Color.Transparent,
            0.72f to Color.Transparent,
            1f to Color(0xFF15803D).copy(alpha = (0.16f * mult).coerceAtMost(0.25f)),
        ),
    )
    for (i in 0 until seeds.size) {
        val p = seeds[i]
        val prog = (p.y + t * (0.06f + p.speed * 0.08f)) % 1f
        val y = h * (1.04f - prog * 1.08f)
        val x = ((p.x * w + sin(t * 1.4f + p.phase) * 28f) % w + w) % w
        val a = (sin(prog * PI.toFloat()).coerceIn(0f, 1f) * p.alpha * 0.72f * mult).coerceAtMost(0.86f)
        drawCircle(Color(0xFF4ADE80).copy(alpha = a * 0.28f), radius = (2.5f + p.size * 3.5f) * 2.2f, center = Offset(x, y))
        drawCircle(Color(0xFFBBF7D0).copy(alpha = a), radius = 1.8f + p.size * 2.2f, center = Offset(x, y))
    }
}

private fun DrawScope.drawShadowSmoke(seeds: List<ParticleSeed>, t: Float, mult: Float) {
    val w = size.width
    val h = size.height
    for (i in 0 until seeds.size) {
        val p = seeds[i]
        val prog = (p.y + t * (0.05f + p.speed * 0.07f)) % 1f
        val y = h * (1.05f - prog * 1.1f)
        val x = ((p.x * w + sin(t * 1.2f + p.phase) * 38f) % w + w) % w
        val a = (sin(prog * PI.toFloat()).coerceIn(0f, 1f) * 0.22f * mult).coerceAtMost(0.32f)
        if (i % 3 == 0) {
            drawCircle(Color(0xFF94A3B8).copy(alpha = a * 1.4f), radius = 1.6f + p.size * 1.8f, center = Offset(x, y))
        } else {
            drawCircle(Color(0xFF0F172A).copy(alpha = a), radius = 14f + p.size * 22f, center = Offset(x, y))
        }
    }
}

private fun DrawScope.drawDiamondSparkle(seeds: List<ParticleSeed>, t: Float, mult: Float) {
    val w = size.width
    val h = size.height
    for (i in 0 until seeds.size) {
        val p = seeds[i]
        val pulse = ((sin(t * (2.8f + p.speed * 1.6f) + p.phase) + 1f) * 0.5f)
        if (pulse < 0.35f) continue
        val a = ((pulse - 0.35f) / 0.65f * p.alpha * 0.85f * mult).coerceIn(0f, 0.95f)
        val x = p.x * w
        val y = p.y * h
        val s = (4f + p.size * 6f) * pulse
        drawLine(Color.White.copy(alpha = a), Offset(x - s, y), Offset(x + s, y), strokeWidth = 1.6f, cap = StrokeCap.Round)
        drawLine(Color.White.copy(alpha = a), Offset(x, y - s), Offset(x, y + s), strokeWidth = 1.6f, cap = StrokeCap.Round)
        drawCircle(Color(0xFFE0F2FE).copy(alpha = a * 0.4f), radius = s * 0.45f, center = Offset(x, y))
    }
}

private fun DrawScope.drawWaterRipples(seeds: List<ParticleSeed>, t: Float, mult: Float) {
    val w = size.width
    val h = size.height
    for (i in 0 until seeds.size) {
        val p = seeds[i]
        val prog = (t * (0.35f + p.speed * 0.25f) + p.phase) % 1f
        val rad = 8f + prog * (48f + p.size * 44f)
        val a = ((1f - prog) * 0.45f * mult).coerceIn(0f, 0.62f)
        drawCircle(
            color = Color(0xFF38BDF8).copy(alpha = a),
            radius = rad,
            center = Offset(p.x * w, p.y * h),
            style = Stroke(width = 1.8f * (1f - prog * 0.5f)),
        )
    }
}


@Composable
fun AmbientEffectPickerDialog(
    title: String,
    subtitle: String? = null,
    selected: AmbientEffectType?,
    allowInherit: Boolean = false,
    inheritLabel: String = "Inherit from Library / Category",
    onSelect: (AmbientEffectType?) -> Unit,
    onDismiss: () -> Unit,
) {
    var activeCategory by remember { mutableStateOf(EffectCategory.ALL) }
    val filteredEffects = remember(activeCategory) {
        if (activeCategory == EffectCategory.ALL) {
            AmbientEffectType.entries
        } else {
            listOf(AmbientEffectType.NONE) + AmbientEffectType.entries.filter {
                it != AmbientEffectType.NONE && it.category == activeCategory
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(text = title, style = MaterialTheme.typography.titleLarge)
                val countText = "${AmbientEffectType.entries.size - 1} ambient effects available"
                Text(
                    text = if (!subtitle.isNullOrBlank()) "$subtitle • $countText" else countText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Category filter chips
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                ) {
                    items(EffectCategory.entries) { cat ->
                        val isCatSelected = activeCategory == cat
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (isCatSelected) Color(0xFF38BDF8).copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isCatSelected) Color(0xFF38BDF8) else Color.Transparent,
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { activeCategory = cat },
                        ) {
                            Text(
                                text = cat.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isCatSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isCatSelected) Color(0xFF38BDF8) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 390.dp)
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
                    filteredEffects.forEach { effect ->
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


// ============================================================================
// TOP BAR & COVER BORDER UI PREFERENCES STORE
// ============================================================================

enum class LibraryTopBarStyle(val label: String, val subtitle: String) {
    STANDARD("Standard Glass", "Full-width frosted Obsidian bar"),
    FLOATING("Floating Pill", "Floating rounded bar hovering below status bar"),
    FLOATING_CARD("Floating Card", "Elevated Obsidian glass card with accent border"),
    CORNER_RIGHT("Top-Right Corner (4 Icons)", "Compact 4-icon capsule in upper-right corner"),
    CORNER_LEFT("Top-Left Corner (4 Icons)", "Compact 4-icon capsule in upper-left corner"),
}

internal object LibraryUiExtrasStore {
    private const val PREFS_NAME = "tsundoku_ui_extras"
    private const val KEY_TOP_BAR_STYLE = "top_bar_style"
    private const val KEY_COVER_BORDER_EFFECTS = "cover_border_effects"

    @Volatile
    private var initialized = false

    val topBarStyle = MutableStateFlow(LibraryTopBarStyle.STANDARD)
    val coverBorderEffectsEnabled = MutableStateFlow(true)

    fun ensureLoaded(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val savedStyle = prefs.getString(KEY_TOP_BAR_STYLE, null)
                ?.let { name -> LibraryTopBarStyle.entries.firstOrNull { it.name == name } }
                ?: LibraryTopBarStyle.STANDARD
            topBarStyle.value = savedStyle
            coverBorderEffectsEnabled.value = prefs.getBoolean(KEY_COVER_BORDER_EFFECTS, true)
            initialized = true
        }
    }

    fun setTopBarStyle(context: Context, style: LibraryTopBarStyle) {
        ensureLoaded(context)
        topBarStyle.value = style
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TOP_BAR_STYLE, style.name)
            .apply()
    }

    fun setCoverBorderEffectsEnabled(context: Context, enabled: Boolean) {
        ensureLoaded(context)
        coverBorderEffectsEnabled.value = enabled
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_COVER_BORDER_EFFECTS, enabled)
            .apply()
    }
}

// ============================================================================
// PER-MANGA COVER BOUNDARY ANIMATED EFFECT BORDER
// ============================================================================

@Composable
fun MangaCoverEffectBorder(
    effect: AmbientEffectType,
    cornerRadius: Dp = 6.dp,
    modifier: Modifier = Modifier,
) {
    if (effect == AmbientEffectType.NONE) return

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

    val isElectric = effect in setOf(
        AmbientEffectType.THUNDER,
        AmbientEffectType.BLUE_THUNDER,
        AmbientEffectType.REALISTIC_THUNDER,
        AmbientEffectType.ELECTRIC_AURA,
        AmbientEffectType.PLASMA_STORM,
    )
    val isFire = effect in setOf(
        AmbientEffectType.FIRE,
        AmbientEffectType.REALISTIC_FIRE,
        AmbientEffectType.SOLAR_FLARE,
        AmbientEffectType.BLOOD_MOON,
        AmbientEffectType.REALISTIC_VOLCANIC_ASH,
        AmbientEffectType.CANDLE_FLICKER,
    )

    val primary = effect.accentColor
    val secondary = when {
        isElectric -> Color(0xFFE0F2FE)
        isFire -> Color(0xFFFEF08A)
        else -> Color.White.copy(alpha = 0.85f)
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 4f || h <= 4f) return@Canvas

        val cr = cornerRadius.toPx()
        val inset = 1.6.dp.toPx()
        val rectSize = Size(w - inset * 2f, h - inset * 2f)
        val topLeft = Offset(inset, inset)

        val pulse = 0.55f + 0.45f * sin(timeSec * (if (isElectric) 6.5f else if (isFire) 5.0f else 2.6f))

        // 1. Soft outer perimeter glow
        drawRoundRect(
            color = primary.copy(alpha = (0.30f + 0.25f * pulse).coerceIn(0f, 0.65f)),
            topLeft = topLeft,
            size = rectSize,
            cornerRadius = CornerRadius(cr, cr),
            style = Stroke(width = 3.2.dp.toPx()),
        )

        // 2. Animated sweeping gradient rim along the cover boundary
        val angle = (timeSec * (if (isElectric) 2.2f else 1.15f)) % (2f * PI.toFloat())
        val gx = w * 0.5f + cos(angle) * w * 0.65f
        val gy = h * 0.5f + sin(angle) * h * 0.65f
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    primary.copy(alpha = 0.30f),
                    secondary.copy(alpha = 0.92f),
                    primary.copy(alpha = 0.85f),
                    primary.copy(alpha = 0.25f),
                ),
                start = Offset(gx, gy),
                end = Offset(w - gx, h - gy),
            ),
            topLeft = topLeft,
            size = rectSize,
            cornerRadius = CornerRadius(cr, cr),
            style = Stroke(width = 1.6.dp.toPx()),
        )

        // 3. Signature micro-particles running along the cover edges
        if (isElectric) {
            val tick = (timeSec * 10f).toInt()
            val rng = Random(tick * 31 + effect.ordinal)
            for (s in 0 until 2) {
                val edge = (tick + s * 2) % 4
                val p0 = when (edge) {
                    0 -> Offset(w * (0.15f + rng.nextFloat() * 0.7f), inset)
                    1 -> Offset(w - inset, h * (0.15f + rng.nextFloat() * 0.7f))
                    2 -> Offset(w * (0.15f + rng.nextFloat() * 0.7f), h - inset)
                    else -> Offset(inset, h * (0.15f + rng.nextFloat() * 0.7f))
                }
                val p1 = Offset(
                    (p0.x + (rng.nextFloat() - 0.5f) * 20f).coerceIn(inset, w - inset),
                    (p0.y + (rng.nextFloat() - 0.5f) * 20f).coerceIn(inset, h - inset),
                )
                drawLine(secondary.copy(alpha = 0.9f), p0, p1, strokeWidth = 1.5f, cap = StrokeCap.Round)
            }
        } else if (isFire) {
            for (k in 0 until 4) {
                val prog = (timeSec * 0.55f + k * 0.25f) % 1f
                val ex = w * (0.15f + ((k * 0.27f + sin(timeSec + k) * 0.05f) % 0.75f).coerceIn(0f, 0.75f))
                val ey = h - inset - prog * (h * 0.22f)
                val ea = (1f - prog) * 0.85f
                drawCircle(secondary.copy(alpha = ea), radius = 2.0f, center = Offset(ex, ey))
            }
        } else {
            // Gliding highlight dot orbiting the border perimeter
            val perim = 2f * (w + h)
            val dist = ((timeSec * 0.22f) % 1f) * perim
            val pt = when {
                dist < w -> Offset(dist, inset)
                dist < w + h -> Offset(w - inset, dist - w)
                dist < 2f * w + h -> Offset(w - (dist - w - h), h - inset)
                else -> Offset(inset, h - (dist - 2f * w - h))
            }
            drawCircle(secondary.copy(alpha = 0.85f), radius = 2.2.dp.toPx(), center = pt)
        }
    }
}
