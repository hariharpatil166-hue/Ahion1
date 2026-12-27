package eu.kanade.tachiyomi.ui.theme

import android.content.Context
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.Locale

object GenreColorPalette {
    val ObsidianBackground = Color(0xFF0B0C10)
    val ObsidianSurface = Color(0xFF12141C)
    val ObsidianGlass = Color(0xD9141824)
    val ObsidianBorder = Color(0x33FFFFFF)

    private val genreRules: List<Pair<List<String>, Color>> = listOf(
        // Romance / Shoujo / Josei -> Rose Pink
        listOf("romance", "shoujo", "shojo", "josei", "love", "otome", "yuri", "yaoi", "bl", "gl") to Color(0xFFE91E63),
        // Thriller / Psychological / Horror -> Deep Crimson
        listOf("thriller", "psychological", "horror", "gore", "survival", "blood", "dark", "vampire", "zombie", "mature") to Color(0xFFC62828),
        // Adventure / Isekai -> Warm Amber Gold
        listOf("adventure", "isekai", "reincarnation", "transmigration", "journey", "exploration", "transported") to Color(0xFFF59E0B),
        // Fantasy / Magic / Supernatural / Xuanhuan -> Royal Violet
        listOf("fantasy", "magic", "supernatural", "xuanhuan", "xianxia", "demon", "mythology", "monsters", "spirits") to Color(0xFF7C3AED),
        // Action / Martial Arts / Cultivation -> Fiery Orange
        listOf("action", "martial", "cultivation", "wuxia", "shounen", "shonen", "fighting", "battle", "combat", "superhero") to Color(0xFFEA580C),
        // Sci-Fi / Cyberpunk / Mecha / LitRPG / System -> Electric Cyan
        listOf("sci-fi", "scifi", "science fiction", "cyberpunk", "mecha", "litrpg", "gamelit", "system", "virtual", "space", "futuristic", "video game") to Color(0xFF06B6D4),
        // Slice of Life / Comedy / School / Sports -> Soft Mint Teal
        listOf("slice of life", "comedy", "school", "sports", "cooking", "music", "healing", "iyashikei", "family") to Color(0xFF10B981),
        // Mystery / Detective / Seinen -> Indigo Slate
        listOf("mystery", "detective", "seinen", "crime", "police", "investigation", "conspiracy", "noir") to Color(0xFF4338CA),
        // Drama / Tragedy / Historical -> Muted Plum
        listOf("drama", "tragedy", "historical", "samurai", "kingdom", "politics", "royal") to Color(0xFF9333EA),
        // Military / War / Post-Apocalyptic -> Steel Blue
        listOf("military", "war", "apocalypse", "post-apocalyptic", "strategy", "tactical") to Color(0xFF3B82F6),
        // Ecchi / Harem -> Vivid Magenta
        listOf("ecchi", "harem", "smut", "adult") to Color(0xFFDB2777),
    )

    private val defaultAccents = listOf(
        Color(0xFF334155),
        Color(0xFF1E293B),
    )

    fun colorForTag(tag: String): Color? {
        val normalized = tag.trim().lowercase(Locale.ENGLISH)
        if (normalized.isEmpty()) return null
        for ((keywords, color) in genreRules) {
            if (keywords.any { keyword -> normalized.contains(keyword) }) {
                return color
            }
        }
        return null
    }

    fun resolveColors(genres: List<String>?, maxColors: Int = 3): List<Color> {
        if (genres.isNullOrEmpty()) return defaultAccents
        val matched = LinkedHashSet<Color>()
        for (tag in genres) {
            val mapped = colorForTag(tag)
            if (mapped != null) {
                matched.add(mapped)
                if (matched.size >= maxColors) break
            }
        }
        return when {
            matched.isEmpty() -> defaultAccents
            matched.size == 1 -> {
                val primary = matched.first()
                listOf(primary, primary.copy(alpha = 0.65f))
            }
            else -> matched.toList()
        }
    }

    fun primaryAccent(genres: List<String>?): Color {
        return resolveColors(genres, maxColors = 1).first()
    }

    fun composeBackdropBrush(
        genres: List<String>?,
        baseColor: Color = ObsidianBackground,
        blendAlpha: Float = 0.30f,
    ): Brush {
        val accents = resolveColors(genres, maxColors = 3)
        val baseArgb = baseColor.toArgb()
        val stops = accents.map { accent ->
            Color(ColorUtils.blendARGB(baseArgb, accent.toArgb(), blendAlpha.coerceIn(0.05f, 0.65f)))
        } + baseColor

        return Brush.linearGradient(
            colors = stops,
            start = Offset(0f, 0f),
            end = Offset(1000f, 1400f),
        )
    }

    fun createAndroidBackgroundDrawable(
        genres: List<String>?,
        baseColorArgb: Int,
        blendAlpha: Float = 0.22f,
    ): Drawable {
        val accents = resolveColors(genres, maxColors = 3)
        val safeAlpha = blendAlpha.coerceIn(0.06f, 0.55f)
        val blendedColors = if (accents.size >= 3) {
            intArrayOf(
                ColorUtils.blendARGB(baseColorArgb, accents[0].toArgb(), safeAlpha),
                ColorUtils.blendARGB(baseColorArgb, accents[1].toArgb(), safeAlpha * 0.85f),
                ColorUtils.blendARGB(baseColorArgb, accents[2].toArgb(), safeAlpha * 0.70f),
            )
        } else {
            val c1 = accents[0].toArgb()
            val c2 = accents.getOrElse(1) { accents[0] }.toArgb()
            intArrayOf(
                ColorUtils.blendARGB(baseColorArgb, c1, safeAlpha),
                ColorUtils.blendARGB(baseColorArgb, c2, safeAlpha * 0.65f),
                baseColorArgb,
            )
        }
        return GradientDrawable(GradientDrawable.Orientation.TL_BR, blendedColors)
    }
}

internal object CinematicUiStore {
    private const val PREFS_NAME = "tsundoku_cinematic_ui"
    private const val KEY_HUB_ENABLED = "cinematic_hub_enabled"
    private const val KEY_GENRE_BLEND_ENABLED = "genre_blend_enabled"

    @Volatile
    private var initialized = false

    val cinematicHubEnabled = MutableStateFlow(true)
    val genreBlendEnabled = MutableStateFlow(true)

    fun ensureLoaded(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            cinematicHubEnabled.value = prefs.getBoolean(KEY_HUB_ENABLED, true)
            genreBlendEnabled.value = prefs.getBoolean(KEY_GENRE_BLEND_ENABLED, true)
            initialized = true
        }
    }

    fun setCinematicHubEnabled(context: Context, enabled: Boolean) {
        cinematicHubEnabled.value = enabled
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_HUB_ENABLED, enabled)
            .apply()
    }

    fun setGenreBlendEnabled(context: Context, enabled: Boolean) {
        genreBlendEnabled.value = enabled
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_GENRE_BLEND_ENABLED, enabled)
            .apply()
    }
}
