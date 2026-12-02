package com.example.tvoslauncher

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import kotlin.math.roundToInt

class SettingsActivity : AppCompatActivity() {

    private val isProEdition: Boolean by lazy {
        runCatching { BuildConfig.IS_PRO }.getOrDefault(false)
    }

    private lateinit var launcherPrefs: LauncherPrefs
    private lateinit var tabContainer: LinearLayout
    private lateinit var detailContainer: LinearLayout

    private val sectionTitles: List<String> by lazy {
        if (isProEdition) {
            listOf("Theme & Boxes", "Clock & Widgets", "Icons & Tray", "Quick Actions", "Pro Studio")
        } else {
            listOf("Theme & Boxes", "Clock & Widgets", "Icons & Tray", "Quick Actions")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        launcherPrefs = LauncherPrefs(this)

        val theme = launcherPrefs.glassTheme
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#070B14"))
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = tvGlassGroupBg(theme, radiusDp = 20, alphaPct = 24)
            setPadding(dp(16), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val tvTitle = TextView(this).apply {
            text = if (isProEdition) "Zenith Pro Studio" else "Zenith Settings"
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
        }

        val tvSubtitle = TextView(this).apply {
            text = if (isProEdition) {
                "Spatial Glass • Presets • HUD & Hidden Apps"
            } else {
                "tvOS Glass Controls"
            }
            setTextColor(Color.parseColor(if (isProEdition) "#38BDF8" else "#A5B4FC"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
        }

        titleCol.addView(tvTitle)
        titleCol.addView(tvSubtitle)

        val btnDone = Button(this).apply {
            text = "Done"
            isAllCaps = false
            setTextColor(Color.parseColor("#070B14"))
            setTypeface(null, Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            background = pillBg("#38BDF8", 14)
            setPadding(dp(16), dp(4), dp(16), dp(4))
            setOnClickListener { finish() }
        }

        header.addView(titleCol)
        header.addView(btnDone)
        root.addView(header)

        tabContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = tvGlassGroupBg(theme, radiusDp = 16, alphaPct = 18)
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        root.addView(tabContainer)

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        detailContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        scroll.addView(detailContainer)
        root.addView(scroll)
        setContentView(root)

        renderSection(launcherPrefs.lastSettingsTab)
    }

    private fun renderSection(index: Int) {
        val safeIdx = index.coerceIn(0, sectionTitles.lastIndex)
        launcherPrefs.lastSettingsTab = safeIdx
        val theme = launcherPrefs.glassTheme

        tabContainer.removeAllViews()
        sectionTitles.forEachIndexed { idx, title ->
            val selected = idx == safeIdx
            val btn = Button(this).apply {
                text = title
                isAllCaps = false
                setTextSize(TypedValue.COMPLEX_UNIT_SP, if (sectionTitles.size > 4) 9.8f else 11f)
                setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(if (selected) Color.parseColor("#070B14") else Color.parseColor("#E2E8F0"))
                background = if (selected) pillBg("#38BDF8", 12) else GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(12).toFloat()
                    setColor(Color.TRANSPARENT)
                }
                layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply {
                    if (idx < sectionTitles.lastIndex) marginEnd = dp(2)
                }
                setOnClickListener { renderSection(idx) }
            }
            tabContainer.addView(btn)
        }

        detailContainer.removeAllViews()
        when (safeIdx) {
            0 -> buildThemeAndBoxesSection(theme)
            1 -> buildClockAndWidgetsSection(theme)
            2 -> buildIconsAndTraySection(theme)
            3 -> buildQuickActionsSection(theme)
            4 -> if (isProEdition) buildProStudioSection(theme) else buildQuickActionsSection(theme)
        }
    }

    private fun buildProStudioSection(theme: GlassTheme) {
        addSectionHeader("Spatial Workspace Presets (One-Tap)")
        val presetCard = createGlassCard(theme)
        ProWorkspacePreset.entries.forEachIndexed { idx, preset ->
            val active = launcherPrefs.activeProPreset == preset
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(11), dp(14), dp(11))
                background = if (active) pillBg("#2638BDF8", 12) else GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    setColor(Color.TRANSPARENT)
                }
                setOnClickListener {
                    launcherPrefs.applyProPreset(preset)
                    Toast.makeText(this@SettingsActivity, "Applied ${preset.title}", Toast.LENGTH_SHORT).show()
                    renderSection(launcherPrefs.lastSettingsTab)
                }
            }

            val textCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(8)
                }
            }
            textCol.addView(TextView(this).apply {
                text = preset.title
                setTextColor(if (active) Color.parseColor("#7DD3FC") else Color.WHITE)
                setTypeface(null, if (active) Typeface.BOLD else Typeface.NORMAL)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            })
            textCol.addView(TextView(this).apply {
                text = preset.subtitle
                setTextColor(Color.parseColor("#94A3B8"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            })

            val status = TextView(this).apply {
                text = if (active) "Active" else "Apply"
                setTextColor(if (active) Color.parseColor("#34D399") else Color.parseColor("#38BDF8"))
                setTypeface(null, Typeface.BOLD)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            }

            row.addView(textCol)
            row.addView(status)
            presetCard.addView(row)
            if (idx < ProWorkspacePreset.entries.lastIndex) presetCard.addView(createDivider())
        }
        detailContainer.addView(presetCard)

        addSectionHeader("Pro Spatial Engine & HUD")
        val engineCard = createGlassCard(theme)
        addSwitchToCard(engineCard, "Spatial Depth Parallax & Stage Motion", launcherPrefs.proSpatialDepth) { checked ->
            launcherPrefs.proSpatialDepth = checked
        }
        engineCard.addView(createDivider())
        addSwitchToCard(engineCard, "Live Workspace Telemetry Strip", launcherPrefs.proHudTelemetry) { checked ->
            launcherPrefs.proHudTelemetry = checked
        }
        engineCard.addView(createDivider())
        addSliderToCard(engineCard, "Specular Glass Sheen Boost", 0, 50, launcherPrefs.proGlassSheenBoost, "%") { sheen ->
            launcherPrefs.proGlassSheenBoost = sheen
        }
        detailContainer.addView(engineCard)

        addSectionHeader("Hidden Apps Manager")
        val hiddenCard = createGlassCard(theme)
        val pm = packageManager
        val launchIntent = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
        val installed = runCatching {
            pm.queryIntentActivities(launchIntent, 0)
                .mapNotNull { ri ->
                    val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
                    if (pkg == packageName) return@mapNotNull null
                    val label = ri.loadLabel(pm)?.toString()?.trim().takeUnless { it.isNullOrEmpty() } ?: pkg
                    pkg to label
                }
                .distinctBy { it.first }
                .sortedBy { it.second.lowercase() }
        }.getOrElse { emptyList() }

        val hiddenSet = launcherPrefs.getHiddenPackages().toMutableSet()
        if (hiddenSet.isNotEmpty()) {
            val clearRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(11), dp(14), dp(11))
                setOnClickListener {
                    launcherPrefs.setHiddenPackages(emptySet())
                    Toast.makeText(this@SettingsActivity, "Unhid all apps", Toast.LENGTH_SHORT).show()
                    renderSection(launcherPrefs.lastSettingsTab)
                }
            }
            clearRow.addView(TextView(this).apply {
                text = "Unhide All (${hiddenSet.size} hidden)"
                setTextColor(Color.parseColor("#38BDF8"))
                setTypeface(null, Typeface.BOLD)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            })
            hiddenCard.addView(clearRow)
            hiddenCard.addView(createDivider())
        }

        installed.take(40).forEachIndexed { idx, (pkg, appLabel) ->
            val isHidden = pkg in hiddenSet
            addSwitchToCard(hiddenCard, "$appLabel (Hide)", isHidden) { hideChecked ->
                val updated = launcherPrefs.getHiddenPackages().toMutableSet()
                if (hideChecked) updated.add(pkg) else updated.remove(pkg)
                launcherPrefs.setHiddenPackages(updated)
            }
            if (idx < installed.take(40).lastIndex) hiddenCard.addView(createDivider())
        }
        detailContainer.addView(hiddenCard)
    }

    private fun buildThemeAndBoxesSection(theme: GlassTheme) {
        addSectionHeader("Glossy & Matte Themes")
        val themeCard = createGlassCard(theme)
        GlassTheme.entries.forEachIndexed { idx, item ->
            val active = launcherPrefs.glassTheme == item
            val finishTag = if (item.glossy) "Glossy" else "Matte"
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(11), dp(14), dp(11))
                background = if (active) pillBg("#2638BDF8", 12) else GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    setColor(Color.TRANSPARENT)
                }
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                setOnClickListener {
                    launcherPrefs.glassTheme = item
                    renderSection(launcherPrefs.lastSettingsTab)
                }
            }
            val dot = View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(item.rgb)
                    setStroke(dp(1), Color.argb(180, 255, 255, 255))
                }
                layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(12) }
            }
            val label = TextView(this).apply {
                text = "${item.label} • $finishTag"
                setTextColor(if (active) Color.parseColor("#7DD3FC") else Color.WHITE)
                setTypeface(null, if (active) Typeface.BOLD else Typeface.NORMAL)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val badge = TextView(this).apply {
                text = if (active) "Active" else ""
                setTextColor(Color.parseColor("#38BDF8"))
                setTypeface(null, Typeface.BOLD)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            }
            row.addView(dot)
            row.addView(label)
            row.addView(badge)
            themeCard.addView(row)
            if (idx < GlassTheme.entries.lastIndex) themeCard.addView(createDivider())
        }
        detailContainer.addView(themeCard)

        addSectionHeader("Wallpaper & Top Box")
        val topCard = createGlassCard(theme)
        addSliderToCard(topCard, "Wallpaper Dim", 0, 85, launcherPrefs.wallpaperDimPercent, "%") { newDim ->
            launcherPrefs.wallpaperDimPercent = newDim
        }
        topCard.addView(createDivider())
        addSwitchToCard(topCard, "Transparent Top Box", launcherPrefs.topPlateauTransparent) { checked ->
            launcherPrefs.topPlateauTransparent = checked
        }
        topCard.addView(createDivider())
        addSliderToCard(topCard, "Top Box Height", 120, 280, launcherPrefs.topPlateauHeightDp, "dp") { newHeight ->
            launcherPrefs.topPlateauHeightDp = newHeight
        }
        topCard.addView(createDivider())
        addSliderToCard(topCard, "Top Box Width Inset", 12, 40, launcherPrefs.topPlateauInsetDp.coerceAtLeast(12), "dp") { newInset ->
            launcherPrefs.topPlateauInsetDp = newInset
        }
        topCard.addView(createDivider())
        addSliderToCard(topCard, "Top Box Corner Curve", 0, 40, launcherPrefs.topPlateauRadiusDp, "dp") { newRadius ->
            launcherPrefs.topPlateauRadiusDp = newRadius
        }
        topCard.addView(createDivider())
        addSliderToCard(topCard, "Top Box Transparency", 0, 90, launcherPrefs.topPlateauAlphaPercent, "%") { newAlpha ->
            launcherPrefs.topPlateauAlphaPercent = newAlpha
        }
        detailContainer.addView(topCard)

        addSectionHeader("Bottom Box (TV Style)")
        val bottomCard = createGlassCard(theme)
        addSwitchToCard(bottomCard, "Transparent Bottom Box", launcherPrefs.appIslandTransparent) { checked ->
            launcherPrefs.appIslandTransparent = checked
        }
        bottomCard.addView(createDivider())
        addSliderToCard(bottomCard, "Bottom Box Height (0=Auto)", 0, 480, launcherPrefs.appIslandHeightDp, "dp") { newHeight ->
            launcherPrefs.appIslandHeightDp = newHeight
        }
        bottomCard.addView(createDivider())
        addSliderToCard(bottomCard, "Bottom Box Width Inset", 12, 40, launcherPrefs.appIslandInsetDp.coerceAtLeast(12), "dp") { newInset ->
            launcherPrefs.appIslandInsetDp = newInset
        }
        bottomCard.addView(createDivider())
        addSliderToCard(bottomCard, "Bottom Box Corner Curve", 0, 40, launcherPrefs.appIslandRadiusDp, "dp") { newRadius ->
            launcherPrefs.appIslandRadiusDp = newRadius
        }
        bottomCard.addView(createDivider())
        addSliderToCard(bottomCard, "Bottom Box Transparency", 0, 90, launcherPrefs.appIslandAlphaPercent, "%") { newAlpha ->
            launcherPrefs.appIslandAlphaPercent = newAlpha
        }
        detailContainer.addView(bottomCard)
    }

    private fun buildClockAndWidgetsSection(theme: GlassTheme) {
        addSectionHeader("Clock & Alignment")
        val clockCard = createGlassCard(theme)
        addSwitchToCard(clockCard, "Show Digital Clock", launcherPrefs.showDigitalClock) { checked ->
            launcherPrefs.showDigitalClock = checked
        }
        clockCard.addView(createDivider())
        addSwitchToCard(clockCard, "Transparent Clock Box", launcherPrefs.clockTransparent) { checked ->
            launcherPrefs.clockTransparent = checked
        }
        clockCard.addView(createDivider())
        addSliderToCard(clockCard, "Clock Transparency", 0, 90, launcherPrefs.clockAlphaPercent, "%") { newAlpha ->
            launcherPrefs.clockAlphaPercent = newAlpha
        }
        clockCard.addView(createDivider())
        addSliderToCard(clockCard, "Clock Text Size", 22, 56, launcherPrefs.clockSizeSp.coerceAtMost(56), "sp") { newSize ->
            launcherPrefs.clockSizeSp = newSize
        }
        clockCard.addView(createDivider())
        addSliderToCard(clockCard, "Clock Corner Curve", 0, 36, launcherPrefs.clockRadiusDp, "dp") { newRadius ->
            launcherPrefs.clockRadiusDp = newRadius
        }
        clockCard.addView(createDivider())
        addSliderToCard(clockCard, "Clock Height (0=Auto)", 0, 180, launcherPrefs.clockHeightDp, "dp") { newHeight ->
            launcherPrefs.clockHeightDp = newHeight
        }
        clockCard.addView(createDivider())
        addSliderToCard(clockCard, "Clock Width (0=Auto)", 0, 240, launcherPrefs.clockWidthDp, "dp") { newWidth ->
            launcherPrefs.clockWidthDp = newWidth
        }
        clockCard.addView(createDivider())
        addAlignmentSliderToCard(clockCard, "Clock Horizontal Alignment", launcherPrefs.clockAlignPercent) { newAlign ->
            launcherPrefs.clockAlignPercent = newAlign
        }
        clockCard.addView(createDivider())
        addVerticalAlignmentSliderToCard(clockCard, "Clock Vertical Alignment", launcherPrefs.clockVerticalAlignPercent) { newAlign ->
            launcherPrefs.clockVerticalAlignPercent = newAlign
        }
        detailContainer.addView(clockCard)

        addSectionHeader("Custom Widget Card & Weather Pill")
        val customCard = createGlassCard(theme)
        addSwitchToCard(customCard, "Transparent Custom Widget", launcherPrefs.customWidgetTransparent) { checked ->
            launcherPrefs.customWidgetTransparent = checked
        }
        customCard.addView(createDivider())
        addSwitchToCard(customCard, "Dynamic Weather & Time Pill", launcherPrefs.dynamicWeatherPill) { checked ->
            launcherPrefs.dynamicWeatherPill = checked
        }
        customCard.addView(createDivider())
        addSliderToCard(customCard, "Custom Widget Transparency", 0, 90, launcherPrefs.customWidgetAlphaPercent, "%") { newAlpha ->
            launcherPrefs.customWidgetAlphaPercent = newAlpha
        }
        customCard.addView(createDivider())
        addSliderToCard(customCard, "Widget Corner Curve", 0, 40, launcherPrefs.customWidgetRadiusDp, "dp") { newRadius ->
            launcherPrefs.customWidgetRadiusDp = newRadius
        }
        customCard.addView(createDivider())
        addSliderToCard(customCard, "Widget Height (0=Auto)", 0, 200, launcherPrefs.customWidgetHeightDp, "dp") { newHeight ->
            launcherPrefs.customWidgetHeightDp = newHeight
        }
        customCard.addView(createDivider())
        addSliderToCard(customCard, "Widget Width (0=Auto)", 0, 260, launcherPrefs.customWidgetWidthDp, "dp") { newWidth ->
            launcherPrefs.customWidgetWidthDp = newWidth
        }
        customCard.addView(createDivider())
        addSliderToCard(customCard, "Widget Text Scale", 75, 140, launcherPrefs.widgetFontScalePercent, "%") { newScale ->
            launcherPrefs.widgetFontScalePercent = newScale
        }
        customCard.addView(createDivider())
        addAlignmentSliderToCard(customCard, "Custom Widget Horizontal Alignment", launcherPrefs.customWidgetAlignPercent) { newAlign ->
            launcherPrefs.customWidgetAlignPercent = newAlign
        }
        customCard.addView(createDivider())
        addVerticalAlignmentSliderToCard(customCard, "Custom Widget Vertical Alignment", launcherPrefs.customWidgetVerticalAlignPercent) { newAlign ->
            launcherPrefs.customWidgetVerticalAlignPercent = newAlign
        }
        detailContainer.addView(customCard)

        addSectionHeader("System Widget")
        val sysCard = createGlassCard(theme)
        addSwitchToCard(sysCard, "Transparent System Widget", launcherPrefs.systemWidgetTransparent) { checked ->
            launcherPrefs.systemWidgetTransparent = checked
        }
        sysCard.addView(createDivider())
        addSliderToCard(sysCard, "System Widget Transparency", 0, 90, launcherPrefs.systemWidgetAlphaPercent, "%") { newAlpha ->
            launcherPrefs.systemWidgetAlphaPercent = newAlpha
        }
        sysCard.addView(createDivider())
        addSliderToCard(sysCard, "System Corner Curve", 0, 40, launcherPrefs.systemWidgetRadiusDp, "dp") { newRadius ->
            launcherPrefs.systemWidgetRadiusDp = newRadius
        }
        sysCard.addView(createDivider())
        addSliderToCard(sysCard, "System Height", 40, 180, launcherPrefs.systemWidgetHeightDp, "dp") { newHeight ->
            launcherPrefs.systemWidgetHeightDp = newHeight
        }
        sysCard.addView(createDivider())
        addSliderToCard(sysCard, "System Width (0=Full)", 0, 340, launcherPrefs.systemWidgetWidthDp, "dp") { newWidth ->
            launcherPrefs.systemWidgetWidthDp = newWidth
        }
        sysCard.addView(createDivider())
        addAlignmentSliderToCard(sysCard, "System Widget Horizontal Alignment", launcherPrefs.systemWidgetAlignPercent) { newAlign ->
            launcherPrefs.systemWidgetAlignPercent = newAlign
        }
        sysCard.addView(createDivider())
        addVerticalAlignmentSliderToCard(sysCard, "System Widget Vertical Alignment", launcherPrefs.systemWidgetVerticalAlignPercent) { newAlign ->
            launcherPrefs.systemWidgetVerticalAlignPercent = newAlign
        }
        detailContainer.addView(sysCard)
    }

    private fun buildIconsAndTraySection(theme: GlassTheme) {
        addSectionHeader("Borderless App Icon Shape & Finish")
        val shapeCard = createGlassCard(theme)
        IconShape.entries.forEachIndexed { idx, chosenShape ->
            val active = launcherPrefs.iconShape == chosenShape
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(11), dp(14), dp(11))
                background = if (active) pillBg("#2638BDF8", 12) else GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    setColor(Color.TRANSPARENT)
                }
                setOnClickListener {
                    launcherPrefs.iconShape = chosenShape
                    renderSection(launcherPrefs.lastSettingsTab)
                }
            }
            val label = TextView(this).apply {
                text = chosenShape.label
                setTextColor(if (active) Color.parseColor("#7DD3FC") else Color.WHITE)
                setTypeface(null, if (active) Typeface.BOLD else Typeface.NORMAL)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val state = TextView(this).apply {
                text = if (active) "Selected" else ""
                setTextColor(Color.parseColor("#38BDF8"))
                setTypeface(null, Typeface.BOLD)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            }
            row.addView(label)
            row.addView(state)
            shapeCard.addView(row)
            if (idx < IconShape.entries.lastIndex) shapeCard.addView(createDivider())
        }

        shapeCard.addView(createDivider())
        addSliderToCard(shapeCard, "Corner Roundness", 0, 50, launcherPrefs.iconCornerRadiusPercent, "%") { newCornerPct ->
            launcherPrefs.iconCornerRadiusPercent = newCornerPct
        }

        shapeCard.addView(createDivider())
        val finishRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(12))
        }
        IconFinish.entries.forEachIndexed { idx, chosenFinish ->
            val active = launcherPrefs.iconFinish == chosenFinish
            val btn = Button(this).apply {
                text = chosenFinish.label
                isAllCaps = false
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                setTypeface(null, if (active) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(if (active) Color.parseColor("#070B14") else Color.WHITE)
                background = pillBg(if (active) "#38BDF8" else "#1E293B", 12)
                layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply {
                    if (idx == 0) marginEnd = dp(6)
                }
                setOnClickListener {
                    launcherPrefs.iconFinish = chosenFinish
                    renderSection(launcherPrefs.lastSettingsTab)
                }
            }
            finishRow.addView(btn)
        }
        shapeCard.addView(finishRow)
        detailContainer.addView(shapeCard)

        addSectionHeader("Grid Size & App Labels")
        val gridCard = createGlassCard(theme)
        addOptionTabsToCard(gridCard, "Apps per Row (Columns)", listOf(3, 4, 5, 6), launcherPrefs.gridColumns, "cols") { newCols ->
            launcherPrefs.gridColumns = newCols
        }
        gridCard.addView(createDivider())
        addOptionTabsToCard(gridCard, "Apps per Column (Rows)", listOf(3, 4, 5), launcherPrefs.gridRows, "rows") { newRows ->
            launcherPrefs.gridRows = newRows
        }
        gridCard.addView(createDivider())
        addSliderToCard(gridCard, "App Icon Size", 42, 76, launcherPrefs.iconSizeDp, "dp") { newIconSize ->
            launcherPrefs.iconSizeDp = newIconSize
        }
        gridCard.addView(createDivider())
        addSwitchToCard(gridCard, "Show App Names", launcherPrefs.showAppLabels) { checked ->
            launcherPrefs.showAppLabels = checked
        }
        detailContainer.addView(gridCard)

        addSectionHeader("App Tray & Main Dock")
        val trayCard = createGlassCard(theme)
        addSwitchToCard(trayCard, "App Tray Mode (Top Box + Bottom Dock + Swipe Drawer)", launcherPrefs.useDrawerMode) { checked ->
            launcherPrefs.useDrawerMode = checked
        }
        trayCard.addView(createDivider())
        addSwitchToCard(trayCard, "Transparent App Tray Overlay", launcherPrefs.drawerOverlayTransparent) { checked ->
            launcherPrefs.drawerOverlayTransparent = checked
        }
        trayCard.addView(createDivider())
        addSwitchToCard(trayCard, "Enable Main App Tray", launcherPrefs.showBottomTray) { checked ->
            launcherPrefs.showBottomTray = checked
        }
        trayCard.addView(createDivider())
        addSwitchToCard(trayCard, "Transparent Main App Tray", launcherPrefs.bottomTrayTransparent) { checked ->
            launcherPrefs.bottomTrayTransparent = checked
        }
        trayCard.addView(createDivider())
        addSliderToCard(trayCard, "Main Tray Width (Stretch)", 70, 100, launcherPrefs.bottomTrayWidthPercent, "%") { newWidthPct ->
            launcherPrefs.bottomTrayWidthPercent = newWidthPct
        }
        trayCard.addView(createDivider())
        addSliderToCard(trayCard, "App Drawer Corner Curve", 0, 48, launcherPrefs.drawerCornerRadiusDp, "dp") { newRadius ->
            launcherPrefs.drawerCornerRadiusDp = newRadius
        }
        trayCard.addView(createDivider())
        addSliderToCard(trayCard, "Main Dock Height (0=Auto)", 0, 120, launcherPrefs.bottomTrayHeightDp, "dp") { newHeight ->
            launcherPrefs.bottomTrayHeightDp = newHeight
        }
        trayCard.addView(createDivider())
        addSliderToCard(trayCard, "Main Dock Side Gap", 12, 40, launcherPrefs.bottomTrayInsetDp.coerceAtLeast(12), "dp") { newInset ->
            launcherPrefs.bottomTrayInsetDp = newInset
        }
        trayCard.addView(createDivider())
        addSliderToCard(trayCard, "Main Dock Corner Curve", 0, 48, launcherPrefs.bottomTrayRadiusDp, "dp") { newRadius ->
            launcherPrefs.bottomTrayRadiusDp = newRadius
        }
        trayCard.addView(createDivider())
        addSliderToCard(trayCard, "Main Dock Transparency", 0, 90, launcherPrefs.bottomTrayAlphaPercent, "%") { newAlpha ->
            launcherPrefs.bottomTrayAlphaPercent = newAlpha
        }
        detailContainer.addView(trayCard)
    }

    private fun buildQuickActionsSection(theme: GlassTheme) {
        addSectionHeader("Gestures & Double Tap to Sleep")
        val gestureCard = createGlassCard(theme)
        addSwitchToCard(gestureCard, "Double Tap Empty Home Area to Sleep", launcherPrefs.doubleTapToSleep) { checked ->
            launcherPrefs.doubleTapToSleep = checked
        }
        gestureCard.addView(createDivider())
        val serviceOn = LauncherLockService.isEnabled(this)
        val svcRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }
        val svcLabel = TextView(this).apply {
            text = "System Lock Service (Accessibility)"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val svcStatus = TextView(this).apply {
            text = if (serviceOn) "Enabled" else "Configure"
            setTextColor(if (serviceOn) Color.parseColor("#34D399") else Color.parseColor("#38BDF8"))
            setTypeface(null, Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
        }
        svcRow.addView(svcLabel)
        svcRow.addView(svcStatus)
        gestureCard.addView(svcRow)
        detailContainer.addView(gestureCard)

        addSectionHeader("Custom Widget Module")
        val modCard = createGlassCard(theme)
        CornerModule.entries.forEachIndexed { idx, mod ->
            val active = launcherPrefs.homeWidgetModule == mod
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(11), dp(14), dp(11))
                background = if (active) pillBg("#2638BDF8", 12) else GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    setColor(Color.TRANSPARENT)
                }
                setOnClickListener {
                    launcherPrefs.homeWidgetModule = mod
                    renderSection(launcherPrefs.lastSettingsTab)
                }
            }
            val label = TextView(this).apply {
                text = mod.label
                setTextColor(if (active) Color.parseColor("#7DD3FC") else Color.WHITE)
                setTypeface(null, if (active) Typeface.BOLD else Typeface.NORMAL)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val status = TextView(this).apply {
                text = if (active) "Selected" else ""
                setTextColor(Color.parseColor("#38BDF8"))
                setTypeface(null, Typeface.BOLD)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            }
            row.addView(label)
            row.addView(status)
            modCard.addView(row)
            if (idx < CornerModule.entries.lastIndex) modCard.addView(createDivider())
        }
        detailContainer.addView(modCard)
    }

    private fun createGlassCard(theme: GlassTheme): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = tvGlassGroupBg(theme, radiusDp = 18, alphaPct = 20)
        setPadding(dp(2), dp(4), dp(2), dp(4))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(10) }
    }

    private fun createDivider(): View = View(this).apply {
        setBackgroundColor(Color.parseColor("#1AFFFFFF"))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            dp(1)
        ).apply {
            marginStart = dp(14)
            marginEnd = dp(14)
        }
    }

    private fun addSectionHeader(title: String) {
        detailContainer.addView(TextView(this).apply {
            text = title
            setTextColor(Color.parseColor("#94A3B8"))
            setTypeface(null, Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(dp(4), dp(6), dp(4), dp(6))
        })
    }

    private fun addSwitchToCard(parent: LinearLayout, label: String, initial: Boolean, onChange: (Boolean) -> Unit) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(10), dp(12), dp(10))
        }
        val tv = TextView(this).apply {
            text = label
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(10)
            }
        }
        val sw = SwitchCompat(this).apply {
            isChecked = initial
            setOnCheckedChangeListener { _, checked -> onChange(checked) }
        }
        row.setOnClickListener { sw.toggle() }
        row.addView(tv)
        row.addView(sw)
        parent.addView(row)
    }

    private fun addVerticalAlignmentSliderToCard(
        parent: LinearLayout,
        label: String,
        initial: Int,
        onValue: (Int) -> Unit
    ) {
        fun formatVert(v: Int): String = when {
            v <= 15 -> "Top ($v%)"
            v in 42..58 -> "Center ($v%)"
            v >= 85 -> "Bottom ($v%)"
            v < 42 -> "Upper ($v%)"
            else -> "Lower ($v%)"
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(10))
        }
        val tv = TextView(this).apply {
            text = "$label: ${formatVert(initial)}"
            setTextColor(Color.parseColor("#F1F5F9"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        }
        val sb = SeekBar(this).apply {
            max = 100
            progress = initial.coerceIn(0, 100)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4) }
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, rawProgress: Int, fromUser: Boolean) {
                    val snapped = if (rawProgress in 47..53) 50 else rawProgress
                    tv.text = "$label: ${formatVert(snapped)}"
                    onValue(snapped)
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }
        box.addView(tv)
        box.addView(sb)
        parent.addView(box)
    }

    private fun addAlignmentSliderToCard(
        parent: LinearLayout,
        label: String,
        initial: Int,
        onValue: (Int) -> Unit
    ) {
        fun formatAlign(v: Int): String = when {
            v <= 15 -> "Left ($v%)"
            v in 42..58 -> "Center ($v%)"
            v >= 85 -> "Right ($v%)"
            v < 42 -> "Left-Center ($v%)"
            else -> "Right-Center ($v%)"
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(10))
        }
        val tv = TextView(this).apply {
            text = "$label: ${formatAlign(initial)}"
            setTextColor(Color.parseColor("#F1F5F9"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        }
        val sb = SeekBar(this).apply {
            max = 100
            progress = initial.coerceIn(0, 100)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4) }
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, rawProgress: Int, fromUser: Boolean) {
                    val snapped = if (rawProgress in 47..53) 50 else rawProgress
                    tv.text = "$label: ${formatAlign(snapped)}"
                    onValue(snapped)
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }
        box.addView(tv)
        box.addView(sb)
        parent.addView(box)
    }

    private fun addSliderToCard(
        parent: LinearLayout,
        label: String,
        min: Int,
        max: Int,
        initial: Int,
        suffix: String,
        onValue: (Int) -> Unit
    ) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(10))
        }
        val tv = TextView(this).apply {
            text = "$label: $initial$suffix"
            setTextColor(Color.parseColor("#F1F5F9"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        }
        val sb = SeekBar(this).apply {
            this.max = max - min
            progress = (initial - min).coerceIn(0, max - min)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4) }
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, rawProgress: Int, fromUser: Boolean) {
                    val sliderVal: Int = min + rawProgress
                    tv.text = "$label: $sliderVal$suffix"
                    onValue(sliderVal)
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }
        box.addView(tv)
        box.addView(sb)
        parent.addView(box)
    }

    private fun addOptionTabsToCard(
        parent: LinearLayout,
        title: String,
        options: List<Int>,
        currentValue: Int,
        unitLabel: String,
        onSelect: (Int) -> Unit
    ) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(12))
        }
        box.addView(TextView(this).apply {
            text = "$title: $currentValue $unitLabel"
            setTextColor(Color.parseColor("#F1F5F9"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        })

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }

        options.forEachIndexed { idx, opt ->
            val active = opt == currentValue
            val btn = Button(this).apply {
                text = "$opt"
                isAllCaps = false
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setTypeface(null, if (active) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(if (active) Color.parseColor("#070B14") else Color.WHITE)
                background = pillBg(if (active) "#38BDF8" else "#1E293B", 12)
                layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply {
                    if (idx < options.lastIndex) marginEnd = dp(6)
                }
                setOnClickListener {
                    onSelect(opt)
                    renderSection(launcherPrefs.lastSettingsTab)
                }
            }
            row.addView(btn)
        }
        box.addView(row)
        parent.addView(box)
    }

    private fun tvGlassGroupBg(theme: GlassTheme, radiusDp: Int, alphaPct: Int): GradientDrawable {
        val r = Color.red(theme.rgb)
        val g = Color.green(theme.rgb)
        val b = Color.blue(theme.rgb)
        val sr = Color.red(theme.strokeRgb)
        val sg = Color.green(theme.strokeRgb)
        val sb = Color.blue(theme.strokeRgb)
        val sheenBoost = if (isProEdition) launcherPrefs.proGlassSheenBoost else 0
        val topAlpha = (((alphaPct + 16 + sheenBoost / 2).coerceAtMost(90)) / 100f * 255).roundToInt().coerceIn(30, 225)
        val botAlpha = ((alphaPct / 100f) * 255).roundToInt().coerceIn(20, 190)

        return GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.argb(topAlpha, (r + 36).coerceAtMost(255), (g + 36).coerceAtMost(255), (b + 36).coerceAtMost(255)),
                Color.argb(botAlpha, r, g, b)
            )
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setStroke(dp(1), Color.argb(if (isProEdition) 96 else 72, sr, sg, sb))
        }
    }

    private fun pillBg(hex: String, radiusDp: Int): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(radiusDp).toFloat()
        setColor(Color.parseColor(hex))
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).roundToInt()
}
