package com.example.tvoslauncher

import android.content.Context
import android.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

enum class IconShape(val label: String) {
    SYSTEM("System Default"),
    SQUARE("Square"),
    ROUNDED_SQUARE("Rounded Square"),
    SQUIRCLE("Squircle"),
    CIRCLE("Circle"),
    HEXAGON("Hexagon"),
    PENTAGON("Pentagon");

    companion object {
        fun fromName(name: String?): IconShape =
            entries.firstOrNull { it.name == name } ?: ROUNDED_SQUARE
    }
}

enum class IconFinish(val label: String) {
    MATTE("Matte"),
    GLOSSY("Glossy");

    companion object {
        fun fromName(name: String?): IconFinish =
            entries.firstOrNull { it.name == name } ?: MATTE
    }
}

enum class CornerModule(val key: String, val label: String) {
    NONE("none", "None"),
    WEATHER("weather", "Live Weather"),
    CALC("calc", "Calculator"),
    NOTE("note", "Quick Note"),
    PINNED("pinned", "Pinned App"),
    WIDGET("widget", "System Widget");

    companion object {
        fun fromKey(key: String?): CornerModule =
            entries.firstOrNull { it.key == key } ?: WEATHER
    }
}

enum class GlassTheme(
    val key: String,
    val label: String,
    val rgb: Int,
    val strokeRgb: Int,
    val glossy: Boolean = false
) {
    FROSTED_WHITE("frosted_white", "Frosted White Glass", Color.rgb(255, 255, 255), Color.rgb(255, 255, 255), false),
    TITANIUM_SILVER("titanium_silver", "Titanium Silver Glass", Color.rgb(215, 222, 232), Color.rgb(245, 248, 255), false),
    DESERT_GOLD("desert_gold", "Desert Titanium Gold", Color.rgb(235, 214, 185), Color.rgb(255, 240, 215), false),
    DARK_OBSIDIAN("dark_obsidian", "Dark Obsidian Glass", Color.rgb(18, 24, 38), Color.rgb(255, 255, 255), false),
    MIDNIGHT_BLUE("midnight_blue", "Midnight Blue Glass", Color.rgb(20, 42, 78), Color.rgb(160, 210, 255), false),

    GLOSSY_WHITE("glossy_white", "Glossy White", Color.rgb(252, 253, 255), Color.rgb(255, 255, 255), true),
    MATTE_WHITE("matte_white", "Matte White", Color.rgb(238, 241, 245), Color.rgb(210, 216, 224), false),

    GLOSSY_BLACK("glossy_black", "Glossy Black", Color.rgb(12, 15, 22), Color.rgb(220, 232, 255), true),
    MATTE_BLACK("matte_black", "Matte Black", Color.rgb(24, 27, 34), Color.rgb(90, 96, 110), false),

    GLOSSY_NIGHT_BLUE("glossy_night_blue", "Glossy Night Blue", Color.rgb(15, 36, 78), Color.rgb(147, 197, 253), true),
    MATTE_NIGHT_BLUE("matte_night_blue", "Matte Night Blue", Color.rgb(22, 40, 72), Color.rgb(100, 130, 175), false),

    GLOSSY_GOLD("glossy_gold", "Glossy Gold", Color.rgb(245, 196, 81), Color.rgb(255, 243, 196), true),
    MATTE_GOLD("matte_gold", "Matte Gold", Color.rgb(198, 162, 92), Color.rgb(168, 140, 82), false),

    GLOSSY_SILVER("glossy_silver", "Glossy Silver", Color.rgb(212, 220, 232), Color.rgb(255, 255, 255), true),
    MATTE_SILVER("matte_silver", "Matte Silver", Color.rgb(168, 176, 188), Color.rgb(142, 150, 162), false),

    GLOSSY_ROSE_GOLD("glossy_rose_gold", "Glossy Rose Gold", Color.rgb(236, 156, 148), Color.rgb(255, 224, 220), true),
    MATTE_ROSE_GOLD("matte_rose_gold", "Matte Rose Gold", Color.rgb(196, 136, 132), Color.rgb(165, 118, 115), false),

    GLOSSY_CHAMPAGNE("glossy_champagne", "Glossy Champagne Pearl", Color.rgb(246, 229, 198), Color.rgb(255, 248, 232), true),
    MATTE_GRAPHITE("matte_graphite", "Matte Graphite Slate", Color.rgb(54, 60, 72), Color.rgb(110, 118, 132), false),
    GLOSSY_EMERALD("glossy_emerald", "Glossy Emerald Glass", Color.rgb(16, 110, 88), Color.rgb(110, 231, 183), true),
    MATTE_FOREST("matte_forest", "Matte Sage Velvet", Color.rgb(58, 86, 74), Color.rgb(112, 142, 128), false),
    GLOSSY_ROYAL_INDIGO("glossy_royal_indigo", "Glossy Royal Indigo", Color.rgb(49, 46, 129), Color.rgb(165, 180, 252), true),
    MATTE_CRIMSON("matte_crimson", "Matte Wine Velvet", Color.rgb(112, 38, 52), Color.rgb(168, 84, 98), false),
    GLOSSY_COPPER_BRONZE("glossy_copper_bronze", "Glossy Copper Bronze", Color.rgb(194, 102, 58), Color.rgb(253, 186, 116), true),
    MATTE_SANDSTONE("matte_sandstone", "Matte Sandstone", Color.rgb(186, 168, 142), Color.rgb(154, 138, 116), false);

    companion object {
        fun fromKey(key: String?): GlassTheme =
            entries.firstOrNull { it.key == key } ?: GLOSSY_WHITE
    }
}

enum class ProWorkspacePreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val theme: GlassTheme,
    val shape: IconShape,
    val finish: IconFinish,
    val cornerPct: Int,
    val topAlpha: Int,
    val islandAlpha: Int,
    val trayAlpha: Int,
    val dimPct: Int,
    val drawerMode: Boolean
) {
    TVOS_SPATIAL(
        "tvos_spatial",
        "tvOS Spatial Stage",
        "Glossy glass plates, rounded stage dock, spatial focus",
        GlassTheme.GLOSSY_NIGHT_BLUE,
        IconShape.SQUIRCLE,
        IconFinish.GLOSSY,
        28,
        28,
        24,
        34,
        14,
        true
    ),
    AMOLED_STEALTH(
        "amoled_stealth",
        "AMOLED Stealth Deck",
        "Deep obsidian surfaces, matte precision, crisp contrast",
        GlassTheme.DARK_OBSIDIAN,
        IconShape.HEXAGON,
        IconFinish.MATTE,
        20,
        18,
        16,
        22,
        25,
        true
    ),
    TITANIUM_STUDIO(
        "titanium_studio",
        "Titanium Studio",
        "Brushed titanium glass, balanced grid, clean labels",
        GlassTheme.TITANIUM_SILVER,
        IconShape.ROUNDED_SQUARE,
        IconFinish.GLOSSY,
        24,
        26,
        24,
        30,
        12,
        false
    ),
    EMERALD_COMMAND(
        "emerald_command",
        "Emerald Command",
        "Rich emerald sheen with high-clarity dock & widgets",
        GlassTheme.GLOSSY_EMERALD,
        IconShape.PENTAGON,
        IconFinish.GLOSSY,
        26,
        30,
        26,
        36,
        16,
        true
    );

    companion object {
        fun fromId(id: String?): ProWorkspacePreset =
            entries.firstOrNull { it.id == id } ?: TVOS_SPATIAL
    }
}

data class PlacedHomeApp(
    val packageName: String,
    val normX: Float,
    val normY: Float,
    val screenIndex: Int = 0,
    val dockedRow: Boolean = false
)

data class ExtraTrayScreen(
    val name: String,
    val dockApps: List<String> = emptyList()
)

class LauncherPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("tvos_launcher_prefs", Context.MODE_PRIVATE)

    var activeProPreset: ProWorkspacePreset
        get() = ProWorkspacePreset.fromId(prefs.getString("active_pro_preset", ProWorkspacePreset.TVOS_SPATIAL.id))
        set(value) = prefs.edit().putString("active_pro_preset", value.id).apply()

    var proHudTelemetry: Boolean
        get() = prefs.getBoolean("pro_hud_telemetry", true)
        set(value) = prefs.edit().putBoolean("pro_hud_telemetry", value).apply()

    var proSpatialDepth: Boolean
        get() = prefs.getBoolean("pro_spatial_depth", true)
        set(value) = prefs.edit().putBoolean("pro_spatial_depth", value).apply()

    var proGlassSheenBoost: Int
        get() = prefs.getInt("pro_glass_sheen_boost", 22).coerceIn(0, 50)
        set(value) = prefs.edit().putInt("pro_glass_sheen_boost", value.coerceIn(0, 50)).apply()

    var lastSettingsTab: Int
        get() = prefs.getInt("last_settings_tab", 0).coerceIn(0, 4)
        set(value) = prefs.edit().putInt("last_settings_tab", value.coerceIn(0, 4)).apply()

    var glassTheme: GlassTheme
        get() = GlassTheme.fromKey(prefs.getString("glass_theme", GlassTheme.GLOSSY_WHITE.key))
        set(value) = prefs.edit().putString("glass_theme", value.key).apply()

    var showDigitalClock: Boolean
        get() = prefs.getBoolean("show_digital_clock", true)
        set(value) = prefs.edit().putBoolean("show_digital_clock", value).apply()

    var clockTransparent: Boolean
        get() = prefs.getBoolean("clock_transparent", false)
        set(value) = prefs.edit().putBoolean("clock_transparent", value).apply()

    var clockSizeSp: Int
        get() = prefs.getInt("clock_size_sp", 34).coerceIn(22, 56)
        set(value) = prefs.edit().putInt("clock_size_sp", value.coerceIn(22, 56)).apply()

    var clockRadiusDp: Int
        get() = prefs.getInt("clock_radius_dp", 16).coerceIn(0, 36)
        set(value) = prefs.edit().putInt("clock_radius_dp", value.coerceIn(0, 36)).apply()

    var clockHeightDp: Int
        get() = prefs.getInt("clock_height_dp", 0).coerceIn(0, 180)
        set(value) = prefs.edit().putInt("clock_height_dp", value.coerceIn(0, 180)).apply()

    var clockAlphaPercent: Int
        get() = prefs.getInt("clock_alpha_pct", 24).coerceIn(0, 90)
        set(value) = prefs.edit().putInt("clock_alpha_pct", value.coerceIn(0, 90)).apply()

    var clockWidthDp: Int
        get() = prefs.getInt("clock_width_dp", 0).coerceIn(0, 260)
        set(value) = prefs.edit().putInt("clock_width_dp", value.coerceIn(0, 260)).apply()

    var clockAlignPercent: Int
        get() = prefs.getInt("clock_align_pct", 50).coerceIn(0, 100)
        set(value) = prefs.edit().putInt("clock_align_pct", value.coerceIn(0, 100)).apply()

    var clockVerticalAlignPercent: Int
        get() = prefs.getInt("clock_valign_pct", 50).coerceIn(0, 100)
        set(value) = prefs.edit().putInt("clock_valign_pct", value.coerceIn(0, 100)).apply()

    var customWidgetTransparent: Boolean
        get() = prefs.getBoolean("custom_widget_transparent", false)
        set(value) = prefs.edit().putBoolean("custom_widget_transparent", value).apply()

    var customWidgetAlignPercent: Int
        get() = prefs.getInt("custom_widget_align_pct", 50).coerceIn(0, 100)
        set(value) = prefs.edit().putInt("custom_widget_align_pct", value.coerceIn(0, 100)).apply()

    var customWidgetVerticalAlignPercent: Int
        get() = prefs.getInt("custom_widget_valign_pct", 50).coerceIn(0, 100)
        set(value) = prefs.edit().putInt("custom_widget_valign_pct", value.coerceIn(0, 100)).apply()

    var systemWidgetTransparent: Boolean
        get() = prefs.getBoolean("system_widget_transparent", false)
        set(value) = prefs.edit().putBoolean("system_widget_transparent", value).apply()

    var systemWidgetAlignPercent: Int
        get() = prefs.getInt("system_widget_align_pct", 50).coerceIn(0, 100)
        set(value) = prefs.edit().putInt("system_widget_align_pct", value.coerceIn(0, 100)).apply()

    var systemWidgetVerticalAlignPercent: Int
        get() = prefs.getInt("system_widget_valign_pct", 50).coerceIn(0, 100)
        set(value) = prefs.edit().putInt("system_widget_valign_pct", value.coerceIn(0, 100)).apply()

    var dynamicWeatherPill: Boolean
        get() = prefs.getBoolean("dynamic_weather_pill", true)
        set(value) = prefs.edit().putBoolean("dynamic_weather_pill", value).apply()

    var homeWidgetModule: CornerModule
        get() = CornerModule.fromKey(prefs.getString("home_widget_module", CornerModule.WEATHER.key))
        set(value) = prefs.edit().putString("home_widget_module", value.key).apply()

    var widgetFontScalePercent: Int
        get() = prefs.getInt("widget_font_scale", 100).coerceIn(75, 140)
        set(value) = prefs.edit().putInt("widget_font_scale", value.coerceIn(75, 140)).apply()

    var customWidgetRadiusDp: Int
        get() = prefs.getInt("custom_widget_radius_dp", 20).coerceIn(0, 40)
        set(value) = prefs.edit().putInt("custom_widget_radius_dp", value.coerceIn(0, 40)).apply()

    var customWidgetHeightDp: Int
        get() = prefs.getInt("custom_widget_height_dp", 0).coerceIn(0, 200)
        set(value) = prefs.edit().putInt("custom_widget_height_dp", value.coerceIn(0, 200)).apply()

    var customWidgetAlphaPercent: Int
        get() = prefs.getInt("custom_widget_alpha_pct", 28).coerceIn(0, 90)
        set(value) = prefs.edit().putInt("custom_widget_alpha_pct", value.coerceIn(0, 90)).apply()

    var customWidgetWidthDp: Int
        get() = prefs.getInt("custom_widget_width_dp", 0).coerceIn(0, 280)
        set(value) = prefs.edit().putInt("custom_widget_width_dp", value.coerceIn(0, 280)).apply()

    var topPlateauTransparent: Boolean
        get() = prefs.getBoolean("top_plateau_transparent", false)
        set(value) = prefs.edit().putBoolean("top_plateau_transparent", value).apply()

    var topPlateauHeightDp: Int
        get() = prefs.getInt("top_plateau_height_dp", 180).coerceIn(120, 340)
        set(value) = prefs.edit().putInt("top_plateau_height_dp", value.coerceIn(120, 340)).apply()

    var topPlateauInsetDp: Int
        get() = prefs.getInt("top_plateau_inset_dp", 12).coerceIn(0, 36)
        set(value) = prefs.edit().putInt("top_plateau_inset_dp", value.coerceIn(0, 36)).apply()

    var topPlateauRadiusDp: Int
        get() = prefs.getInt("top_plateau_radius_dp", 28).coerceIn(0, 48)
        set(value) = prefs.edit().putInt("top_plateau_radius_dp", value.coerceIn(0, 48)).apply()

    var topPlateauAlphaPercent: Int
        get() = prefs.getInt("top_plateau_alpha_pct", 28).coerceIn(0, 90)
        set(value) = prefs.edit().putInt("top_plateau_alpha_pct", value.coerceIn(0, 90)).apply()

    var appIslandTransparent: Boolean
        get() = prefs.getBoolean("app_island_transparent", false)
        set(value) = prefs.edit().putBoolean("app_island_transparent", value).apply()

    var drawerOverlayTransparent: Boolean
        get() = prefs.getBoolean("drawer_overlay_transparent", false)
        set(value) = prefs.edit().putBoolean("drawer_overlay_transparent", value).apply()

    var appIslandHeightDp: Int
        get() = prefs.getInt("app_island_height_dp", 0).coerceIn(0, 480)
        set(value) = prefs.edit().putInt("app_island_height_dp", value.coerceIn(0, 480)).apply()

    var appIslandInsetDp: Int
        get() = prefs.getInt("app_island_inset_dp", 12).coerceIn(0, 36)
        set(value) = prefs.edit().putInt("app_island_inset_dp", value.coerceIn(0, 36)).apply()

    var drawerCornerRadiusDp: Int
        get() = prefs.getInt("drawer_corner_radius_dp", 24).coerceIn(0, 48)
        set(value) = prefs.edit().putInt("drawer_corner_radius_dp", value.coerceIn(0, 48)).apply()

    var appIslandRadiusDp: Int
        get() = prefs.getInt("app_island_radius_dp", 28).coerceIn(0, 48)
        set(value) = prefs.edit().putInt("app_island_radius_dp", value.coerceIn(0, 48)).apply()

    var appIslandAlphaPercent: Int
        get() = prefs.getInt("app_island_alpha_pct", 26).coerceIn(0, 90)
        set(value) = prefs.edit().putInt("app_island_alpha_pct", value.coerceIn(0, 90)).apply()

    var showBottomTray: Boolean
        get() = prefs.getBoolean("show_bottom_tray", true)
        set(value) = prefs.edit().putBoolean("show_bottom_tray", value).apply()

    var bottomTrayTransparent: Boolean
        get() = prefs.getBoolean("bottom_tray_transparent", false)
        set(value) = prefs.edit().putBoolean("bottom_tray_transparent", value).apply()

    var bottomTrayHeightDp: Int
        get() = prefs.getInt("bottom_tray_height_dp", 0).coerceIn(0, 120)
        set(value) = prefs.edit().putInt("bottom_tray_height_dp", value.coerceIn(0, 120)).apply()

    var bottomTrayInsetDp: Int
        get() = prefs.getInt("bottom_tray_inset_dp", 8).coerceIn(0, 40)
        set(value) = prefs.edit().putInt("bottom_tray_inset_dp", value.coerceIn(0, 40)).apply()

    var bottomTrayWidthPercent: Int
        get() = prefs.getInt("bottom_tray_width_pct", 100).coerceIn(70, 100)
        set(value) = prefs.edit().putInt("bottom_tray_width_pct", value.coerceIn(70, 100)).apply()

    var bottomTrayRadiusDp: Int
        get() = prefs.getInt("bottom_tray_radius_dp", 24).coerceIn(0, 48)
        set(value) = prefs.edit().putInt("bottom_tray_radius_dp", value.coerceIn(0, 48)).apply()

    var bottomTrayAlphaPercent: Int
        get() = prefs.getInt("bottom_tray_alpha_pct", 32).coerceIn(0, 90)
        set(value) = prefs.edit().putInt("bottom_tray_alpha_pct", value.coerceIn(0, 90)).apply()

    var hostedAppWidgetId: Int
        get() = prefs.getInt("hosted_app_widget_id", -1)
        set(value) = prefs.edit().putInt("hosted_app_widget_id", value).apply()

    var systemWidgetHeightDp: Int
        get() = prefs.getInt("system_widget_height_dp", 56).coerceIn(40, 180)
        set(value) = prefs.edit().putInt("system_widget_height_dp", value.coerceIn(40, 180)).apply()

    var systemWidgetAlphaPercent: Int
        get() = prefs.getInt("system_widget_alpha_pct", 26).coerceIn(0, 90)
        set(value) = prefs.edit().putInt("system_widget_alpha_pct", value.coerceIn(0, 90)).apply()

    var systemWidgetWidthDp: Int
        get() = prefs.getInt("system_widget_width_dp", 0).coerceIn(0, 360)
        set(value) = prefs.edit().putInt("system_widget_width_dp", value.coerceIn(0, 360)).apply()

    var systemWidgetRadiusDp: Int
        get() = prefs.getInt("system_widget_radius_dp", 20).coerceIn(0, 40)
        set(value) = prefs.edit().putInt("system_widget_radius_dp", value.coerceIn(0, 40)).apply()

    var pinnedPackage: String
        get() = prefs.getString("pinned_package", "") ?: ""
        set(value) = prefs.edit().putString("pinned_package", value).apply()

    var quickNoteText: String
        get() = prefs.getString("quick_note_text", "Tap to add a quick note...") ?: "Tap to add a quick note..."
        set(value) = prefs.edit().putString("quick_note_text", value).apply()

    var gridRows: Int
        get() = prefs.getInt("grid_rows", 4).coerceIn(3, 5)
        set(value) = prefs.edit().putInt("grid_rows", value.coerceIn(3, 5)).apply()

    var gridColumns: Int
        get() = prefs.getInt("grid_columns", 4).coerceIn(1, 8)
        set(value) = prefs.edit().putInt("grid_columns", value.coerceIn(1, 8)).apply()

    var iconSizeDp: Int
        get() = prefs.getInt("icon_size_dp", 56).coerceIn(42, 76)
        set(value) = prefs.edit().putInt("icon_size_dp", value.coerceIn(42, 76)).apply()

    var iconShape: IconShape
        get() = IconShape.fromName(prefs.getString("icon_shape", IconShape.ROUNDED_SQUARE.name))
        set(value) = prefs.edit().putString("icon_shape", value.name).apply()

    var iconCornerRadiusPercent: Int
        get() = prefs.getInt("icon_corner_radius_pct", 24).coerceIn(0, 50)
        set(value) = prefs.edit().putInt("icon_corner_radius_pct", value.coerceIn(0, 50)).apply()

    var iconFinish: IconFinish
        get() = IconFinish.fromName(prefs.getString("icon_finish", IconFinish.MATTE.name))
        set(value) = prefs.edit().putString("icon_finish", value.name).apply()

    var showAppLabels: Boolean
        get() = prefs.getBoolean("show_app_labels", true)
        set(value) = prefs.edit().putBoolean("show_app_labels", value).apply()

    var doubleTapToSleep: Boolean
        get() = prefs.getBoolean("double_tap_to_sleep", true)
        set(value) = prefs.edit().putBoolean("double_tap_to_sleep", value).apply()

    var useDrawerMode: Boolean
        get() = prefs.getBoolean("use_drawer_mode", false)
        set(value) = prefs.edit().putBoolean("use_drawer_mode", value).apply()

    var wallpaperDimPercent: Int
        get() = prefs.getInt("wallpaper_dim_pct", 10).coerceIn(0, 85)
        set(value) = prefs.edit().putInt("wallpaper_dim_pct", value.coerceIn(0, 85)).apply()

    var cachedWeatherTemp: String
        get() = prefs.getString("cached_weather_temp", "32\u00B0C") ?: "32\u00B0C"
        set(value) = prefs.edit().putString("cached_weather_temp", value).apply()

    var cachedWeatherMeta: String
        get() = prefs.getString("cached_weather_meta", "Thane \u2022 Day \u2022 8 km/h") ?: "Thane \u2022 Day \u2022 8 km/h"
        set(value) = prefs.edit().putString("cached_weather_meta", value).apply()

    var cachedWeatherCode: Int
        get() = prefs.getInt("cached_weather_code", 0)
        set(value) = prefs.edit().putInt("cached_weather_code", value).apply()

    var cachedWeatherIsDay: Boolean
        get() = prefs.getBoolean("cached_weather_is_day", true)
        set(value) = prefs.edit().putBoolean("cached_weather_is_day", value).apply()

    var lastWeatherFetchMs: Long
        get() = prefs.getLong("last_weather_fetch_ms", 0L)
        set(value) = prefs.edit().putLong("last_weather_fetch_ms", value).apply()

    fun applyProPreset(preset: ProWorkspacePreset) {
        activeProPreset = preset
        glassTheme = preset.theme
        iconShape = preset.shape
        iconFinish = preset.finish
        iconCornerRadiusPercent = preset.cornerPct
        topPlateauAlphaPercent = preset.topAlpha
        appIslandAlphaPercent = preset.islandAlpha
        bottomTrayAlphaPercent = preset.trayAlpha
        wallpaperDimPercent = preset.dimPct
        useDrawerMode = preset.drawerMode
    }

    fun getDockPackages(): List<String> {
        val raw = prefs.getString("dock_packages", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.isNotBlank() } }
        }.getOrElse { emptyList() }
    }

    fun setDockPackages(packages: List<String>) {
        val arr = JSONArray()
        packages.distinct().take(gridColumns.coerceIn(1, 8)).forEach { arr.put(it) }
        prefs.edit().putString("dock_packages", arr.toString()).apply()
    }

    fun getHiddenPackages(): Set<String> {
        val raw = prefs.getString("hidden_packages", null) ?: return emptySet()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNullTo(linkedSetOf()) { i -> arr.optString(i).takeIf { it.isNotBlank() } }
        }.getOrElse { emptySet() }
    }

    fun setHiddenPackages(packages: Set<String>) {
        val arr = JSONArray()
        packages.forEach { arr.put(it) }
        prefs.edit().putString("hidden_packages", arr.toString()).apply()
    }

    fun getPlacedHomeApps(): List<PlacedHomeApp> {
        val raw = prefs.getString("placed_home_apps", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val pkg = obj.optString("pkg").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val x = obj.optDouble("x", 0.5).toFloat().coerceIn(0.08f, 0.92f)
                val y = obj.optDouble("y", 0.5).toFloat().coerceIn(0.08f, 0.90f)
                val screen = obj.optInt("screen", 0).coerceAtLeast(0)
                val docked = obj.optBoolean("docked", false)
                PlacedHomeApp(pkg, x, y, screen, docked)
            }
        }.getOrElse { emptyList() }
    }

    fun setPlacedHomeApps(items: List<PlacedHomeApp>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(JSONObject().apply {
                put("pkg", item.packageName)
                put("x", item.normX.toDouble())
                put("y", item.normY.toDouble())
                put("screen", item.screenIndex)
                put("docked", item.dockedRow)
            })
        }
        prefs.edit().putString("placed_home_apps", arr.toString()).apply()
    }

    fun getExtraTrayScreens(): List<ExtraTrayScreen> {
        val raw = prefs.getString("extra_tray_screens", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val name = obj.optString("name").ifBlank { "Screen ${i + 2}" }
                val appsArr = obj.optJSONArray("dock_apps") ?: JSONArray()
                val dockApps = (0 until appsArr.length()).mapNotNull { j -> appsArr.optString(j).takeIf { it.isNotBlank() } }
                ExtraTrayScreen(name, dockApps)
            }
        }.getOrElse { emptyList() }
    }

    fun setExtraTrayScreens(screens: List<ExtraTrayScreen>) {
        val arr = JSONArray()
        screens.forEach { s ->
            arr.put(JSONObject().apply {
                put("name", s.name)
                put("dock_apps", JSONArray().apply { s.dockApps.forEach { put(it) } })
            })
        }
        prefs.edit().putString("extra_tray_screens", arr.toString()).apply()
    }
}
