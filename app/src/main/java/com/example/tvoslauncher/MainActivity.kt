package com.example.tvoslauncher

import android.app.Activity
import android.app.AlertDialog
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.tvoslauncher.databinding.ActivityMainBinding
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

data class AppEntry(
    val label: String,
    val packageName: String,
    val componentName: ComponentName,
    val icon: Drawable
)

object ZenithIconRenderer {

    private fun buildPolygonPath(width: Int, height: Int, sides: Int, startAngleDeg: Double): Path {
        val path = Path()
        if (width <= 0 || height <= 0 || sides < 3) return path
        val cx = width / 2f
        val cy = height / 2f
        val radius = minOf(cx, cy)
        for (i in 0 until sides) {
            val angle = Math.toRadians(startAngleDeg + i * (360.0 / sides))
            val x = cx + (radius * cos(angle)).toFloat()
            val y = cy + (radius * sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return path
    }

    fun resolveCornerRadiusPx(
        sizePx: Int,
        shape: IconShape,
        cornerRadiusPercent: Int
    ): Float {
        if (sizePx <= 0) return 0f
        return when (shape) {
            IconShape.SYSTEM, IconShape.SQUARE, IconShape.HEXAGON, IconShape.PENTAGON -> 0f
            IconShape.CIRCLE -> sizePx * 0.5f
            IconShape.ROUNDED_SQUARE -> {
                val pct = cornerRadiusPercent.coerceIn(0, 50) / 100f
                sizePx * pct
            }
            IconShape.SQUIRCLE -> {
                val pct = cornerRadiusPercent.coerceIn(15, 42).coerceAtLeast(24) / 100f
                sizePx * pct
            }
        }
    }

    fun applyBorderlessStyle(
        view: ImageView,
        sizePx: Int,
        shape: IconShape,
        cornerRadiusPercent: Int,
        finish: IconFinish
    ) {
        view.setPadding(0, 0, 0, 0)
        view.background = null
        view.scaleType = ImageView.ScaleType.CENTER_CROP

        when (finish) {
            IconFinish.GLOSSY -> {
                view.alpha = 1f
                view.colorFilter = null
            }
            IconFinish.MATTE -> {
                view.alpha = 0.96f
                view.colorFilter = null
            }
        }

        val radiusPx = resolveCornerRadiusPx(sizePx, shape, cornerRadiusPercent)
        when (shape) {
            IconShape.HEXAGON -> {
                view.clipToOutline = true
                view.outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(v: View, outline: Outline) {
                        val path = buildPolygonPath(v.width, v.height, 6, -90.0)
                        if (!path.isEmpty) {
                            outline.setPath(path)
                        } else {
                            outline.setRect(0, 0, v.width, v.height)
                        }
                    }
                }
            }
            IconShape.PENTAGON -> {
                view.clipToOutline = true
                view.outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(v: View, outline: Outline) {
                        val path = buildPolygonPath(v.width, v.height, 5, -90.0)
                        if (!path.isEmpty) {
                            outline.setPath(path)
                        } else {
                            outline.setRect(0, 0, v.width, v.height)
                        }
                    }
                }
            }
            IconShape.CIRCLE -> {
                view.clipToOutline = true
                view.outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(v: View, outline: Outline) {
                        outline.setOval(0, 0, v.width, v.height)
                    }
                }
            }
            IconShape.ROUNDED_SQUARE, IconShape.SQUIRCLE -> {
                view.clipToOutline = radiusPx > 0f
                view.outlineProvider = if (radiusPx > 0f) {
                    object : ViewOutlineProvider() {
                        override fun getOutline(v: View, outline: Outline) {
                            outline.setRoundRect(0, 0, v.width, v.height, radiusPx)
                        }
                    }
                } else {
                    ViewOutlineProvider.BACKGROUND
                }
            }
            IconShape.SQUARE -> {
                view.clipToOutline = true
                view.outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(v: View, outline: Outline) {
                        outline.setRect(0, 0, v.width, v.height)
                    }
                }
            }
            IconShape.SYSTEM -> {
                view.clipToOutline = false
                view.outlineProvider = ViewOutlineProvider.BACKGROUND
            }
        }
        view.invalidateOutline()
    }
}

class MainActivity : AppCompatActivity() {

    private val isProEdition: Boolean by lazy {
        runCatching { BuildConfig.IS_PRO }.getOrDefault(false)
    }

    private lateinit var binding: ActivityMainBinding
    private lateinit var launcherPrefs: LauncherPrefs
    private lateinit var directAdapter: AppGridAdapter
    private lateinit var drawerAdapter: AppGridAdapter

    private lateinit var appWidgetManager: AppWidgetManager
    private lateinit var appWidgetHost: AppWidgetHost

    private var proHudStrip: TextView? = null

    private val mainHandler = Handler(Looper.getMainLooper())
    private val bgExecutor = Executors.newSingleThreadExecutor()

    private var allInstalledApps: List<AppEntry> = emptyList()
    private var visibleApps: List<AppEntry> = emptyList()
    private var directQuery: String = ""
    private var drawerQuery: String = ""
    private var activeHomeScreenIndex: Int = 0
    private var pendingWidgetId: Int = -1
    private var mountedWidgetId: Int = -1
    private var isLoadingApps: Boolean = false
    private var isScrubbingEdge: Boolean = false
    private var isAnimatingDrawer: Boolean = false
    private var draggedAppEntry: AppEntry? = null
    private var draggedHomeItem: PlacedHomeApp? = null
    private var draggedFromDock: Boolean = false
    private var pushedRightForNewScreen: Boolean = false

    private val hideBubbleRunnable = Runnable {
        if (!isFinishing && !isDestroyed && !isScrubbingEdge) {
            binding.alphaJumpBubble.visibility = View.GONE
        }
    }

    private val pickWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val widgetId = result.data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingWidgetId)
            ?: pendingWidgetId
        if (result.resultCode == Activity.RESULT_OK && widgetId != -1) {
            val info = appWidgetManager.getAppWidgetInfo(widgetId)
            if (info?.configure != null) {
                pendingWidgetId = widgetId
                val cfgIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                    component = info.configure
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                }
                runCatching { configureWidgetLauncher.launch(cfgIntent) }
                    .onFailure { commitSystemWidget(widgetId) }
            } else {
                commitSystemWidget(widgetId)
            }
        } else if (widgetId != -1) {
            runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
            pendingWidgetId = -1
        }
    }

    private val configureWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val widgetId = result.data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingWidgetId)
            ?: pendingWidgetId
        if (result.resultCode == Activity.RESULT_OK && widgetId != -1) {
            commitSystemWidget(widgetId)
        } else if (widgetId != -1) {
            runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
        }
        pendingWidgetId = -1
    }

    private val refreshAppsRunnable = Runnable {
        if (!isFinishing && !isDestroyed) {
            loadInstalledApps()
        }
    }

    private val packageChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_PACKAGE_ADDED,
                Intent.ACTION_PACKAGE_REMOVED,
                Intent.ACTION_PACKAGE_REPLACED,
                Intent.ACTION_PACKAGE_CHANGED -> {
                    mainHandler.removeCallbacks(refreshAppsRunnable)
                    mainHandler.postDelayed(refreshAppsRunnable, 250L)
                }
            }
        }
    }

    private val screenUnlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_USER_PRESENT,
                Intent.ACTION_SCREEN_ON -> resetSearchAndScrollToStart()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        launcherPrefs = LauncherPrefs(this)
        appWidgetManager = AppWidgetManager.getInstance(this)
        appWidgetHost = AppWidgetHost(this, 1024)

        if (isProEdition) {
            setupProHudStrip()
        }

        sanitizeCachedWeather()
        pruneEmptyTrailingScreens()
        setupRecyclerViews()
        setupSearchBars()
        setupScrollController(
            trackView = binding.edgeScrollTrack,
            thumbView = binding.vEdgeScrollThumb,
            targetRv = binding.rvDirectApps,
            adapter = directAdapter,
            showBubbleOnScroll = isProEdition
        )
        setupScrollController(
            trackView = binding.drawerScrollTrack,
            thumbView = binding.vDrawerScrollThumb,
            targetRv = binding.rvDrawerApps,
            adapter = drawerAdapter,
            showBubbleOnScroll = isProEdition
        )
        setupClockInteractions()
        setupDrawerInteractions()
        setupBackNavigation()

        binding.btnRailSettings.setOnClickListener { openSettingsScreen() }

        applyAllVisualSettings()
        loadInstalledApps()
        renderHomeWidget()
        mountSavedSystemWidget(force = true)
        fetchWeatherIfNeeded(forceRefresh = false)
        registerScreenUnlockReceiver()
    }

    private fun setupProHudStrip() {
        val hud = TextView(this).apply {
            setTextColor(Color.parseColor("#7DD3FC"))
            setTypeface(null, Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(2), dp(8), dp(2))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(4)
            }
            setOnClickListener { openSettingsScreen() }
        }
        proHudStrip = hud
        val sysIdx = binding.topPlateauIsland.indexOfChild(binding.systemWidgetSlot)
        if (sysIdx >= 0) {
            binding.topPlateauIsland.addView(hud, sysIdx)
        } else {
            binding.topPlateauIsland.addView(hud)
        }
    }

    private fun updateProHudStrip() {
        val hud = proHudStrip ?: return
        if (!isProEdition || !launcherPrefs.proHudTelemetry) {
            hud.visibility = View.GONE
            return
        }
        val presetName = launcherPrefs.activeProPreset.title
        val screenLabel = "S${activeHomeScreenIndex + 1}"
        val modeLabel = if (launcherPrefs.useDrawerMode) "Tray" else "Grid"
        hud.text = "PRO • $presetName • $screenLabel ($modeLabel) • ${visibleApps.size} apps"
        hud.visibility = View.VISIBLE
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (binding.appDrawerOverlay.visibility == View.VISIBLE) {
            closeAppDrawer(animate = false)
        }
        pruneEmptyTrailingScreens()
        activeHomeScreenIndex = 0
        resetSearchAndScrollToStart()
        applyAllVisualSettings()
        renderBottomDock()
        renderPlacedHomeApps()
    }

    override fun onStart() {
        super.onStart()
        runCatching { appWidgetHost.startListening() }
        registerPackageChangeReceiver()
    }

    override fun onResume() {
        super.onResume()
        sanitizeCachedWeather()
        pruneEmptyTrailingScreens()
        resetSearchAndScrollToStart()
        applyAllVisualSettings()
        renderHomeWidget()
        mountSavedSystemWidget(force = false)
        renderBottomDock()
        renderPlacedHomeApps()
        if (allInstalledApps.isEmpty()) {
            loadInstalledApps()
        }
    }

    override fun onStop() {
        unregisterPackageChangeReceiver()
        runCatching { appWidgetHost.stopListening() }
        super.onStop()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(hideBubbleRunnable)
        unregisterScreenUnlockReceiver()
        bgExecutor.shutdownNow()
        super.onDestroy()
    }

    private fun pruneEmptyTrailingScreens() {
        val placed = launcherPrefs.getPlacedHomeApps().filter { !it.dockedRow }
        val maxUsedScreen = placed.maxOfOrNull { it.screenIndex } ?: 0
        val extras = launcherPrefs.getExtraTrayScreens()
        val desiredExtrasCount = maxUsedScreen.coerceAtLeast(0)
        if (extras.size != desiredExtrasCount) {
            val nextExtras = (0 until desiredExtrasCount).map { idx ->
                extras.getOrNull(idx) ?: ExtraTrayScreen(name = "Screen ${idx + 2}", dockApps = emptyList())
            }
            launcherPrefs.setExtraTrayScreens(nextExtras)
        }
        if (activeHomeScreenIndex > desiredExtrasCount) {
            activeHomeScreenIndex = desiredExtrasCount
        }
    }

    private fun screenHasApps(screenIdx: Int): Boolean {
        return launcherPrefs.getPlacedHomeApps().any { !it.dockedRow && it.screenIndex == screenIdx }
    }

    private fun resetSearchAndScrollToStart() {
        directQuery = ""
        drawerQuery = ""
        if (binding.etDirectSearch.text.isNotEmpty()) {
            binding.etDirectSearch.setText("")
        }
        if (binding.etDrawerSearch.text.isNotEmpty()) {
            binding.etDrawerSearch.setText("")
        }
        binding.directSearchBar.visibility = View.GONE
        binding.drawerSearchBar.visibility = View.GONE
        applyAppFilters(scrollToStart = true)
    }

    private fun sanitizeCachedWeather() {
        val temp = launcherPrefs.cachedWeatherTemp
        val meta = launcherPrefs.cachedWeatherMeta
        if (temp.contains("\u00C3") || temp.contains("\u00C2") || meta.contains("\u00C3") || meta.contains("\u00E2\u20AC")) {
            launcherPrefs.cachedWeatherTemp = "32\u00B0C"
            launcherPrefs.cachedWeatherMeta = "Thane \u2022 Day \u2022 8 km/h"
            launcherPrefs.lastWeatherFetchMs = 0L
        }
    }

    private fun registerPackageChangeReceiver() {
        runCatching {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addAction(Intent.ACTION_PACKAGE_REPLACED)
                addAction(Intent.ACTION_PACKAGE_CHANGED)
                addDataScheme("package")
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(packageChangeReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(packageChangeReceiver, filter)
            }
        }
    }

    private fun unregisterPackageChangeReceiver() {
        runCatching {
            mainHandler.removeCallbacks(refreshAppsRunnable)
            unregisterReceiver(packageChangeReceiver)
        }
    }

    private fun registerScreenUnlockReceiver() {
        runCatching {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_USER_PRESENT)
                addAction(Intent.ACTION_SCREEN_ON)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(screenUnlockReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(screenUnlockReceiver, filter)
            }
        }
    }

    private fun unregisterScreenUnlockReceiver() {
        runCatching { unregisterReceiver(screenUnlockReceiver) }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    binding.appDrawerOverlay.visibility == View.VISIBLE -> closeAppDrawer(animate = isProEdition)
                    binding.directSearchBar.visibility == View.VISIBLE -> toggleDirectSearch(false)
                    activeHomeScreenIndex > 0 -> {
                        transitionToHomeScreen(activeHomeScreenIndex - 1, slideFromRight = false)
                    }
                }
            }
        })
    }

    private fun computeSharedIconSizePx(): Int {
        val px = dp(launcherPrefs.iconSizeDp)
        val minPx = dp(34)
        val maxPx = dp(76)
        val rowScale = (4f / launcherPrefs.gridRows.coerceIn(3, 5)).coerceIn(0.82f, 1.18f)
        return (px * rowScale).roundToInt().coerceIn(minPx, maxPx)
    }

    private fun setupRecyclerViews() {
        val cols = launcherPrefs.gridColumns.coerceIn(1, 8)
        directAdapter = AppGridAdapter(
            iconSizeDp = launcherPrefs.iconSizeDp,
            showLabels = launcherPrefs.showAppLabels,
            targetRows = launcherPrefs.gridRows,
            iconShape = launcherPrefs.iconShape,
            iconCornerRadiusPercent = launcherPrefs.iconCornerRadiusPercent,
            iconFinish = launcherPrefs.iconFinish,
            onAppClick = { launchApp(it) },
            onAppLongClick = { showAppContextMenu(it) },
            onAppDragStart = { entry, rawX, rawY -> beginDragAppFromTray(entry, rawX, rawY) }
        )
        binding.rvDirectApps.layoutManager = GridLayoutManager(this, cols)
        binding.rvDirectApps.adapter = directAdapter
        binding.rvDirectApps.itemAnimator = null

        drawerAdapter = AppGridAdapter(
            iconSizeDp = launcherPrefs.iconSizeDp,
            showLabels = launcherPrefs.showAppLabels,
            targetRows = launcherPrefs.gridRows,
            iconShape = launcherPrefs.iconShape,
            iconCornerRadiusPercent = launcherPrefs.iconCornerRadiusPercent,
            iconFinish = launcherPrefs.iconFinish,
            onAppClick = { entry ->
                closeAppDrawer(animate = false)
                launchApp(entry)
            },
            onAppLongClick = { showAppContextMenu(it) },
            onAppDragStart = { entry, rawX, rawY -> beginDragAppFromTray(entry, rawX, rawY) }
        )
        binding.rvDrawerApps.layoutManager = GridLayoutManager(this, cols)
        binding.rvDrawerApps.adapter = drawerAdapter
        binding.rvDrawerApps.itemAnimator = null

        binding.bottomAppIsland.setOnLongClickListener {
            showHomeLongPressMenu()
            true
        }
        binding.topPlateauIsland.setOnLongClickListener {
            showHomeLongPressMenu()
            true
        }
        binding.drawerSwipeZone.setOnLongClickListener {
            showHomeLongPressMenu()
            true
        }
        binding.trayModeDockContainer.setOnLongClickListener {
            showHomeLongPressMenu()
            true
        }
    }

    private fun showRemoveDropZone() {
        binding.removeDropZone.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(22).toFloat()
            setColor(Color.argb(220, 220, 38, 38))
            setStroke(dp(2), Color.WHITE)
        }
        binding.removeDropZone.visibility = View.VISIBLE
        binding.removeDropZone.bringToFront()
        if (isProEdition) {
            binding.removeDropZone.alpha = 0f
            binding.removeDropZone.translationY = -dp(16).toFloat()
            binding.removeDropZone.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(140L)
                .start()
        } else {
            binding.removeDropZone.alpha = 1f
            binding.removeDropZone.translationY = 0f
        }
    }

    private fun hideRemoveDropZone() {
        binding.removeDropZone.animate().cancel()
        binding.removeDropZone.visibility = View.GONE
        binding.removeDropZone.alpha = 0f
        binding.removeDropZone.scaleX = 1f
        binding.removeDropZone.scaleY = 1f
    }

    private fun isOverRemoveDropZone(rawX: Float, rawY: Float): Boolean {
        if (binding.removeDropZone.visibility != View.VISIBLE) return false
        val loc = IntArray(2)
        binding.removeDropZone.getLocationOnScreen(loc)
        val pad = dp(24)
        val left = loc[0] - pad
        val right = loc[0] + binding.removeDropZone.width + pad
        val top = loc[1] - pad
        val bottom = loc[1] + binding.removeDropZone.height + pad
        return rawX in left.toFloat()..right.toFloat() && rawY in top.toFloat()..bottom.toFloat()
    }

    private fun beginDragAppFromTray(entry: AppEntry, rawX: Float, rawY: Float) {
        draggedAppEntry = entry
        draggedFromDock = false
        pushedRightForNewScreen = false
        binding.drawerSearchBar.visibility = View.GONE
        binding.alphaJumpBubble.visibility = View.GONE

        binding.mainVerticalShell.visibility = View.VISIBLE
        binding.drawerSurfaceCard.alpha = 0.22f
        binding.drawerScrollTrack.alpha = 0.22f
        showRemoveDropZone()

        val iconPx = computeSharedIconSizePx()
        binding.ivFloatingDragIcon.layoutParams = FrameLayout.LayoutParams(iconPx, iconPx).apply {
            leftMargin = (rawX - iconPx / 2f).roundToInt()
            topMargin = (rawY - iconPx / 2f).roundToInt()
        }
        binding.ivFloatingDragIcon.setImageDrawable(entry.icon)
        ZenithIconRenderer.applyBorderlessStyle(
            binding.ivFloatingDragIcon,
            iconPx,
            launcherPrefs.iconShape,
            launcherPrefs.iconCornerRadiusPercent,
            launcherPrefs.iconFinish
        )
        binding.ivFloatingDragIcon.scaleX = 1.12f
        binding.ivFloatingDragIcon.scaleY = 1.12f
        binding.ivFloatingDragIcon.visibility = View.VISIBLE
        binding.ivFloatingDragIcon.bringToFront()
    }

    private fun beginDragPlacedHomeApp(item: PlacedHomeApp, app: AppEntry, rawX: Float, rawY: Float) {
        draggedHomeItem = item
        draggedAppEntry = app
        draggedFromDock = false
        pushedRightForNewScreen = false
        showRemoveDropZone()

        val iconPx = computeSharedIconSizePx()
        binding.ivFloatingDragIcon.layoutParams = FrameLayout.LayoutParams(iconPx, iconPx).apply {
            leftMargin = (rawX - iconPx / 2f).roundToInt()
            topMargin = (rawY - iconPx / 2f).roundToInt()
        }
        binding.ivFloatingDragIcon.setImageDrawable(app.icon)
        ZenithIconRenderer.applyBorderlessStyle(
            binding.ivFloatingDragIcon,
            iconPx,
            launcherPrefs.iconShape,
            launcherPrefs.iconCornerRadiusPercent,
            launcherPrefs.iconFinish
        )
        binding.ivFloatingDragIcon.scaleX = 1.12f
        binding.ivFloatingDragIcon.scaleY = 1.12f
        binding.ivFloatingDragIcon.visibility = View.VISIBLE
        binding.ivFloatingDragIcon.bringToFront()
    }

    private fun beginDragDockAppToHome(entry: AppEntry, rawX: Float, rawY: Float) {
        draggedFromDock = true
        draggedHomeItem = null
        draggedAppEntry = entry
        pushedRightForNewScreen = false
        showRemoveDropZone()

        val iconPx = computeSharedIconSizePx()
        binding.ivFloatingDragIcon.layoutParams = FrameLayout.LayoutParams(iconPx, iconPx).apply {
            leftMargin = (rawX - iconPx / 2f).roundToInt()
            topMargin = (rawY - iconPx / 2f).roundToInt()
        }
        binding.ivFloatingDragIcon.setImageDrawable(entry.icon)
        ZenithIconRenderer.applyBorderlessStyle(
            binding.ivFloatingDragIcon,
            iconPx,
            launcherPrefs.iconShape,
            launcherPrefs.iconCornerRadiusPercent,
            launcherPrefs.iconFinish
        )
        binding.ivFloatingDragIcon.scaleX = 1.12f
        binding.ivFloatingDragIcon.scaleY = 1.12f
        binding.ivFloatingDragIcon.visibility = View.VISIBLE
        binding.ivFloatingDragIcon.bringToFront()
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        val activeDrag = draggedAppEntry
        if (activeDrag != null) {
            val iconPx = computeSharedIconSizePx()
            val screenW = resources.displayMetrics.widthPixels.coerceAtLeast(1)
            when (ev.actionMasked) {
                MotionEvent.ACTION_MOVE -> {
                    val lp = binding.ivFloatingDragIcon.layoutParams as FrameLayout.LayoutParams
                    lp.leftMargin = (ev.rawX - iconPx / 2f).roundToInt()
                    lp.topMargin = (ev.rawY - iconPx / 2f).roundToInt()
                    binding.ivFloatingDragIcon.layoutParams = lp

                    val overRemove = isOverRemoveDropZone(ev.rawX, ev.rawY)
                    binding.removeDropZone.scaleX = if (overRemove) 1.12f else 1f
                    binding.removeDropZone.scaleY = if (overRemove) 1.12f else 1f

                    if (launcherPrefs.useDrawerMode && !overRemove && !pushedRightForNewScreen && ev.rawX >= screenW * 0.88f && screenHasApps(activeHomeScreenIndex)) {
                        pushedRightForNewScreen = true
                        createAndTransitionToNextHomeScreen(announce = true)
                    }
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val overRemove = ev.actionMasked == MotionEvent.ACTION_UP && isOverRemoveDropZone(ev.rawX, ev.rawY)
                    val movingHomeItem = draggedHomeItem
                    val fromDock = draggedFromDock

                    draggedAppEntry = null
                    draggedHomeItem = null
                    draggedFromDock = false
                    pushedRightForNewScreen = false

                    binding.ivFloatingDragIcon.visibility = View.GONE
                    binding.ivFloatingDragIcon.scaleX = 1f
                    binding.ivFloatingDragIcon.scaleY = 1f
                    binding.drawerSurfaceCard.alpha = 1f
                    binding.drawerScrollTrack.alpha = 1f
                    hideRemoveDropZone()

                    if (overRemove) {
                        if (fromDock) {
                            val updatedDock = launcherPrefs.getDockPackages().filterNot { it == activeDrag.packageName }
                            launcherPrefs.setDockPackages(updatedDock)
                            renderBottomDock()
                            Toast.makeText(this, "Removed ${activeDrag.label} from Main Tray", Toast.LENGTH_SHORT).show()
                        } else if (movingHomeItem != null) {
                            val updated = launcherPrefs.getPlacedHomeApps().filterNot {
                                it.packageName == movingHomeItem.packageName &&
                                    it.screenIndex == movingHomeItem.screenIndex &&
                                    abs(it.normX - movingHomeItem.normX) < 0.001f &&
                                    abs(it.normY - movingHomeItem.normY) < 0.001f
                            }
                            launcherPrefs.setPlacedHomeApps(updated)
                            pruneEmptyTrailingScreens()
                            applyAllVisualSettings()
                            renderPlacedHomeApps()
                            Toast.makeText(this, "Removed ${activeDrag.label}", Toast.LENGTH_SHORT).show()
                        } else {
                            if (binding.appDrawerOverlay.visibility == View.VISIBLE) {
                                closeAppDrawer(animate = false)
                            }
                            Toast.makeText(this, "Cancelled", Toast.LENGTH_SHORT).show()
                        }
                        return true
                    }

                    if (ev.actionMasked == MotionEvent.ACTION_UP) {
                        if (fromDock) {
                            val activeDock = if (launcherPrefs.useDrawerMode) binding.trayModeDockContainer else binding.tvDockContainer
                            val dockLoc = IntArray(2)
                            activeDock.getLocationOnScreen(dockLoc)
                            if (ev.rawY < dockLoc[1] - dp(18)) {
                                val updatedDock = launcherPrefs.getDockPackages().filterNot { it == activeDrag.packageName }
                                launcherPrefs.setDockPackages(updatedDock)
                                renderBottomDock()
                            }
                        }
                        placeDraggedAppOnHomeGrid(activeDrag, movingHomeItem, ev.rawX, ev.rawY)
                    } else {
                        closeAppDrawer(animate = false)
                    }
                    return true
                }
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun createAndTransitionToNextHomeScreen(announce: Boolean = true): Int {
        if (!screenHasApps(activeHomeScreenIndex)) {
            return activeHomeScreenIndex
        }
        pruneEmptyTrailingScreens()
        val extras = launcherPrefs.getExtraTrayScreens().toMutableList()
        val nextIndex = extras.size + 1
        extras.add(ExtraTrayScreen(name = "Screen ${nextIndex + 1}", dockApps = emptyList()))
        launcherPrefs.setExtraTrayScreens(extras)
        if (!launcherPrefs.useDrawerMode) {
            launcherPrefs.useDrawerMode = true
        }
        transitionToHomeScreen(nextIndex, slideFromRight = true)
        if (announce) {
            Toast.makeText(this, "Screen ${nextIndex + 1}", Toast.LENGTH_SHORT).show()
        }
        return nextIndex
    }

    private fun transitionToHomeScreen(targetIndex: Int, slideFromRight: Boolean) {
        pruneEmptyTrailingScreens()
        val totalScreens = 1 + launcherPrefs.getExtraTrayScreens().size
        activeHomeScreenIndex = targetIndex.coerceIn(0, (totalScreens - 1).coerceAtLeast(0))
        applyAllVisualSettings()
        renderBottomDock()
        renderPlacedHomeApps()

        if (isProEdition && launcherPrefs.proSpatialDepth) {
            val startOffset = dp(if (slideFromRight) 52 else -52).toFloat()
            binding.drawerSwipeZone.translationX = startOffset
            binding.drawerSwipeZone.alpha = 0.25f
            binding.drawerSwipeZone.animate()
                .translationX(0f)
                .alpha(1f)
                .setDuration(200L)
                .setInterpolator(DecelerateInterpolator(1.7f))
                .start()
        } else {
            binding.drawerSwipeZone.translationX = 0f
            binding.drawerSwipeZone.alpha = 1f
        }
    }

    private fun addOrReplaceInMainTray(entry: AppEntry, rawX: Float, dockContainer: View) {
        val maxSlots = launcherPrefs.gridColumns.coerceIn(1, 8)
        val dockList = launcherPrefs.getDockPackages()
            .filter { allInstalledApps.any { app -> app.packageName == it } }
            .distinct()
            .toMutableList()

        val loc = IntArray(2)
        dockContainer.getLocationOnScreen(loc)
        val containerWidth = dockContainer.width.coerceAtLeast(1)
        val clampedSlot = (((rawX - loc[0]) / containerWidth.toFloat()) * maxSlots)
            .toInt()
            .coerceIn(0, maxSlots - 1)

        val existingIdx = dockList.indexOf(entry.packageName)
        if (existingIdx != -1) {
            dockList.removeAt(existingIdx)
            val insertIdx = clampedSlot.coerceIn(0, dockList.size)
            dockList.add(insertIdx, entry.packageName)
        } else {
            if (dockList.size >= maxSlots && dockList.isNotEmpty()) {
                val removeIdx = clampedSlot.coerceIn(0, dockList.lastIndex)
                dockList.removeAt(removeIdx)
            }
            val insertIdx = clampedSlot.coerceIn(0, dockList.size)
            dockList.add(insertIdx, entry.packageName)
        }

        launcherPrefs.setDockPackages(dockList.take(maxSlots))
        renderBottomDock()
    }

    private fun placeDraggedAppOnHomeGrid(
        entry: AppEntry,
        movingExisting: PlacedHomeApp?,
        rawX: Float,
        rawY: Float
    ) {
        val wasDrawerOpen = binding.appDrawerOverlay.visibility == View.VISIBLE
        if (wasDrawerOpen) {
            closeAppDrawer(animate = false)
        }

        val isDrawerMode = launcherPrefs.useDrawerMode
        val activeDock = if (isDrawerMode) binding.trayModeDockContainer else binding.tvDockContainer
        val dockLoc = IntArray(2)
        activeDock.getLocationOnScreen(dockLoc)
        val dockTop = dockLoc[1] - dp(18)

        if (launcherPrefs.showBottomTray && activeDock.visibility == View.VISIBLE && rawY >= dockTop) {
            addOrReplaceInMainTray(entry, rawX, activeDock)
            if (movingExisting != null) {
                val updated = launcherPrefs.getPlacedHomeApps().filterNot {
                    it.packageName == movingExisting.packageName &&
                        it.screenIndex == movingExisting.screenIndex &&
                        abs(it.normX - movingExisting.normX) < 0.001f &&
                        abs(it.normY - movingExisting.normY) < 0.001f
                }
                launcherPrefs.setPlacedHomeApps(updated)
                pruneEmptyTrailingScreens()
                renderPlacedHomeApps()
            }
            return
        }

        if (!isDrawerMode) {
            Toast.makeText(this, "Drop onto the bottom Main App Tray", Toast.LENGTH_SHORT).show()
            return
        }

        val zone = binding.drawerSwipeZone
        val loc = IntArray(2)
        zone.getLocationOnScreen(loc)
        val topBoxBottom = loc[1]
        val zoneHeight = zone.height.coerceAtLeast(1)
        val zoneWidth = zone.width.coerceAtLeast(1)

        val cols = launcherPrefs.gridColumns.coerceIn(1, 8)
        val rows = launcherPrefs.gridRows.coerceIn(3, 5)
        val targetCol = (((rawX - loc[0]) / zoneWidth.toFloat()) * cols).toInt().coerceIn(0, cols - 1)
        val targetRow = (((rawY - topBoxBottom) / zoneHeight.toFloat()) * rows).toInt().coerceIn(0, rows - 1)

        val snappedNormX = ((targetCol + 0.5f) / cols.toFloat()).coerceIn(0.08f, 0.92f)
        val snappedNormY = ((targetRow + 0.5f) / rows.toFloat()).coerceIn(0.10f, 0.88f)

        val placed = launcherPrefs.getPlacedHomeApps().toMutableList()

        val occupantIdx = placed.indexOfFirst {
            it.screenIndex == activeHomeScreenIndex &&
                it.packageName != entry.packageName &&
                ((it.normX * cols).toInt().coerceIn(0, cols - 1) == targetCol) &&
                ((it.normY * rows).toInt().coerceIn(0, rows - 1) == targetRow)
        }
        if (occupantIdx != -1 && movingExisting != null) {
            val occ = placed[occupantIdx]
            placed[occupantIdx] = occ.copy(
                normX = movingExisting.normX,
                normY = movingExisting.normY
            )
        }

        placed.removeAll { it.screenIndex == activeHomeScreenIndex && it.packageName == entry.packageName }
        placed.add(
            PlacedHomeApp(
                packageName = entry.packageName,
                normX = snappedNormX,
                normY = snappedNormY,
                screenIndex = activeHomeScreenIndex,
                dockedRow = false
            )
        )
        launcherPrefs.setPlacedHomeApps(placed)
        pruneEmptyTrailingScreens()
        applyAllVisualSettings()
        renderPlacedHomeApps()
    }

    private fun renderPlacedHomeApps() {
        val canvas = binding.placedAppsCanvas
        canvas.removeAllViews()
        if (!launcherPrefs.useDrawerMode) return

        val placed = launcherPrefs.getPlacedHomeApps()
            .filter { !it.dockedRow && it.screenIndex == activeHomeScreenIndex }
        if (placed.isEmpty()) return

        canvas.post {
            val w = canvas.width.coerceAtLeast(1)
            val h = canvas.height.coerceAtLeast(1)
            val cols = launcherPrefs.gridColumns.coerceIn(1, 8)
            val rows = launcherPrefs.gridRows.coerceIn(3, 5)
            val iconPx = computeSharedIconSizePx()
            val colWidth = w / cols
            val rowHeight = (h - dp(24)).coerceAtLeast(dp(120)) / rows
            val slotW = colWidth
            val slotH = (iconPx + dp(24)).coerceAtMost(rowHeight.coerceAtLeast(iconPx + dp(12)))

            placed.forEach { item ->
                val app = allInstalledApps.firstOrNull { it.packageName == item.packageName } ?: return@forEach
                val colIdx = ((item.normX * cols).toInt()).coerceIn(0, cols - 1)
                val rowIdx = ((item.normY * rows).toInt()).coerceIn(0, rows - 1)
                val leftPx = (colIdx * colWidth + ((colWidth - slotW) / 2f)).roundToInt().coerceIn(0, (w - slotW).coerceAtLeast(0))
                val topPx = (rowIdx * rowHeight + ((rowHeight - slotH) / 2f)).roundToInt().coerceIn(0, (h - slotH).coerceAtLeast(0))

                val itemView = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    layoutParams = FrameLayout.LayoutParams(slotW, slotH).apply {
                        leftMargin = leftPx
                        topMargin = topPx
                    }
                }
                val iv = ImageView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(iconPx, iconPx)
                    setImageDrawable(app.icon)
                }
                ZenithIconRenderer.applyBorderlessStyle(
                    iv,
                    iconPx,
                    launcherPrefs.iconShape,
                    launcherPrefs.iconCornerRadiusPercent,
                    launcherPrefs.iconFinish
                )
                val tv = TextView(this).apply {
                    text = app.label
                    setTextColor(Color.WHITE)
                    textSize = 11.5f
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    gravity = Gravity.CENTER
                    setPadding(dp(2), dp(4), dp(2), 0)
                    visibility = if (launcherPrefs.showAppLabels) View.VISIBLE else View.GONE
                }
                itemView.addView(iv)
                itemView.addView(tv)

                var lastTouchX = (leftPx + slotW / 2f)
                var lastTouchY = (topPx + slotH / 2f)
                val dragStartRunnable = Runnable {
                    if (draggedAppEntry == null) {
                        beginDragPlacedHomeApp(item, app, lastTouchX, lastTouchY)
                    }
                }
                var downX = 0f
                var downY = 0f
                val holdSlop = ViewConfiguration.get(this).scaledTouchSlop.toFloat()

                itemView.setOnTouchListener { _, event ->
                    lastTouchX = event.rawX
                    lastTouchY = event.rawY
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            downX = event.rawX
                            downY = event.rawY
                            mainHandler.removeCallbacks(dragStartRunnable)
                            mainHandler.postDelayed(dragStartRunnable, 230L)
                        }
                        MotionEvent.ACTION_MOVE -> {
                            if (draggedAppEntry == null &&
                                (abs(event.rawX - downX) > holdSlop || abs(event.rawY - downY) > holdSlop)
                            ) {
                                mainHandler.removeCallbacks(dragStartRunnable)
                            }
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            mainHandler.removeCallbacks(dragStartRunnable)
                        }
                    }
                    false
                }
                itemView.setOnClickListener {
                    mainHandler.removeCallbacks(dragStartRunnable)
                    if (draggedAppEntry == null) launchApp(app)
                }
                itemView.setOnLongClickListener {
                    mainHandler.removeCallbacks(dragStartRunnable)
                    beginDragPlacedHomeApp(item, app, lastTouchX, lastTouchY)
                    true
                }

                canvas.addView(itemView)
            }
        }
    }

    private fun setupScrollController(
        trackView: View,
        thumbView: View,
        targetRv: RecyclerView,
        adapter: AppGridAdapter,
        showBubbleOnScroll: Boolean
    ) {
        targetRv.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (!isScrubbingEdge) {
                    syncThumbToRecyclerView(recyclerView, trackView, thumbView)
                }
                if (showBubbleOnScroll && abs(dy) > 0) {
                    showCircularLetterForFirstVisible(recyclerView, adapter)
                }
            }
        })

        trackView.setOnTouchListener { v, event ->
            val trackHeight = v.height.coerceAtLeast(1)
            val thumbHeight = thumbView.height.coerceAtLeast(1)
            val maxThumbY = (trackHeight - thumbHeight).coerceAtLeast(1)

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                    isScrubbingEdge = true
                    mainHandler.removeCallbacks(hideBubbleRunnable)
                    val clampedY = (event.y - thumbHeight / 2f).coerceIn(0f, maxThumbY.toFloat())
                    thumbView.translationY = clampedY
                    val ratio = clampedY / maxThumbY.toFloat()
                    val count = adapter.itemCount
                    if (count > 0) {
                        val targetPos = (ratio * (count - 1)).roundToInt().coerceIn(0, count - 1)
                        (targetRv.layoutManager as? GridLayoutManager)
                            ?.scrollToPositionWithOffset(targetPos, 0)
                        if (isProEdition) {
                            showCircularLetterForIndex(targetPos, adapter)
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    isScrubbingEdge = false
                    syncThumbToRecyclerView(targetRv, trackView, thumbView)
                    mainHandler.postDelayed(hideBubbleRunnable, 350L)
                    true
                }
                else -> false
            }
        }
    }

    private fun syncThumbToRecyclerView(rv: RecyclerView, track: View, thumb: View) {
        val range = rv.computeVerticalScrollRange()
        val extent = rv.computeVerticalScrollExtent()
        val offset = rv.computeVerticalScrollOffset()
        val trackHeight = track.height
        val thumbHeight = thumb.height
        if (trackHeight <= thumbHeight || range <= extent) {
            thumb.translationY = 0f
            return
        }
        val ratio = offset.toFloat() / (range - extent).coerceAtLeast(1).toFloat()
        val maxY = (trackHeight - thumbHeight).coerceAtLeast(0)
        thumb.translationY = (ratio * maxY).coerceIn(0f, maxY.toFloat())
    }

    private fun showCircularLetterForFirstVisible(rv: RecyclerView, adapter: AppGridAdapter) {
        val firstPos = (rv.layoutManager as? GridLayoutManager)?.findFirstVisibleItemPosition()
            ?: RecyclerView.NO_POSITION
        if (firstPos != RecyclerView.NO_POSITION) {
            showCircularLetterForIndex(firstPos, adapter)
            mainHandler.removeCallbacks(hideBubbleRunnable)
            mainHandler.postDelayed(hideBubbleRunnable, 450L)
        }
    }

    private fun showCircularLetterForIndex(index: Int, adapter: AppGridAdapter) {
        val list = adapter.currentList
        if (list.isEmpty()) return
        val safeIdx = index.coerceIn(0, list.lastIndex)
        val firstChar = list[safeIdx].label.trim().firstOrNull()
        val badgeText = if (firstChar != null && firstChar.isLetter()) {
            firstChar.uppercaseChar().toString()
        } else {
            "#"
        }
        binding.tvAlphaBubbleLetter.text = badgeText
        binding.alphaJumpBubble.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.argb(225, 15, 23, 42))
            setStroke(dp(2), Color.parseColor("#38BDF8"))
        }
        binding.alphaJumpBubble.visibility = View.VISIBLE
        binding.alphaJumpBubble.bringToFront()
    }

    private fun applyAllVisualSettings() {
        pruneEmptyTrailingScreens()
        updateProHudStrip()
        val dimAlpha = ((launcherPrefs.wallpaperDimPercent / 100f) * 255).roundToInt().coerceIn(0, 220)
        binding.vWallpaperTint.setBackgroundColor(Color.argb(dimAlpha, 0, 0, 0))

        val isDrawerOpen = binding.appDrawerOverlay.visibility == View.VISIBLE
        val isDrawerMode = launcherPrefs.useDrawerMode
        val totalHomeScreens = 1 + launcherPrefs.getExtraTrayScreens().size
        activeHomeScreenIndex = activeHomeScreenIndex.coerceIn(0, (totalHomeScreens - 1).coerceAtLeast(0))
        val isExtraHomeScreen = isDrawerMode && activeHomeScreenIndex > 0

        binding.mainVerticalShell.visibility = if (isDrawerOpen) View.GONE else View.VISIBLE
        binding.rightEdgeColumn.visibility = if (!isDrawerOpen && !isDrawerMode) View.VISIBLE else View.GONE

        binding.topPlateauIsland.visibility = if (isExtraHomeScreen) View.GONE else View.VISIBLE

        fun resolveVerticalGravity(pct: Int): Int = when {
            pct < 35 -> Gravity.TOP
            pct > 65 -> Gravity.BOTTOM
            else -> Gravity.CENTER_VERTICAL
        }

        fun resolveHorizontalGravity(pct: Int): Int = when {
            pct < 35 -> Gravity.START
            pct > 65 -> Gravity.END
            else -> Gravity.CENTER_HORIZONTAL
        }

        binding.topPlateauIsland.gravity = Gravity.CENTER
        val topRowLp = binding.topRowContainer.layoutParams as LinearLayout.LayoutParams
        topRowLp.gravity = Gravity.CENTER
        binding.topRowContainer.gravity = Gravity.CENTER
        binding.topRowContainer.layoutParams = topRowLp

        val clockAlign = launcherPrefs.clockAlignPercent
        val clockHoriz = resolveHorizontalGravity(clockAlign)
        val clockVert = resolveVerticalGravity(launcherPrefs.clockVerticalAlignPercent)
        binding.clockBlock.visibility = if (launcherPrefs.showDigitalClock) View.VISIBLE else View.GONE
        binding.tvClock.textSize = launcherPrefs.clockSizeSp.toFloat()
        binding.clockBlock.gravity = Gravity.CENTER_VERTICAL or clockHoriz
        binding.tvClock.gravity = clockHoriz
        binding.tvDate.gravity = clockHoriz
        binding.clockBlock.background = buildGlassCardDrawable(
            alphaPercent = launcherPrefs.clockAlphaPercent,
            radiusDp = launcherPrefs.clockRadiusDp,
            transparent = launcherPrefs.clockTransparent
        )
        val clockLp = binding.clockBlock.layoutParams as LinearLayout.LayoutParams
        if (launcherPrefs.clockWidthDp > 0) {
            clockLp.weight = 0f
            clockLp.width = dp(launcherPrefs.clockWidthDp)
        } else {
            clockLp.weight = 1.15f
            clockLp.width = 0
        }
        clockLp.gravity = clockVert or clockHoriz
        clockLp.height = if (launcherPrefs.clockHeightDp > 0) dp(launcherPrefs.clockHeightDp) else ViewGroup.LayoutParams.WRAP_CONTENT
        binding.clockBlock.layoutParams = clockLp

        val customAlign = launcherPrefs.customWidgetAlignPercent
        val customHoriz = resolveHorizontalGravity(customAlign)
        val customVert = resolveVerticalGravity(launcherPrefs.customWidgetVerticalAlignPercent)
        val homeWidgetLp = binding.homeWidgetSlot.layoutParams as LinearLayout.LayoutParams
        if (launcherPrefs.customWidgetWidthDp > 0) {
            homeWidgetLp.weight = 0f
            homeWidgetLp.width = dp(launcherPrefs.customWidgetWidthDp)
        } else {
            homeWidgetLp.weight = 1f
            homeWidgetLp.width = 0
        }
        homeWidgetLp.gravity = customVert or customHoriz
        homeWidgetLp.height = if (launcherPrefs.customWidgetHeightDp > 0) dp(launcherPrefs.customWidgetHeightDp) else ViewGroup.LayoutParams.WRAP_CONTENT
        binding.homeWidgetSlot.layoutParams = homeWidgetLp

        val plateauLp = binding.topPlateauIsland.layoutParams as LinearLayout.LayoutParams
        val sysWidgetActive = launcherPrefs.hostedAppWidgetId != -1
        val hudExtra = if (isProEdition && launcherPrefs.proHudTelemetry) 22 else 0
        val baseHeight = maxOf(
            launcherPrefs.topPlateauHeightDp,
            maxOf(launcherPrefs.clockHeightDp, launcherPrefs.customWidgetHeightDp) + 24
        ) + hudExtra
        plateauLp.height = dp(if (sysWidgetActive) maxOf(baseHeight, 130 + launcherPrefs.systemWidgetHeightDp) else baseHeight)
        val topInsetPx = dp(launcherPrefs.topPlateauInsetDp).coerceAtLeast(dp(12))
        plateauLp.marginStart = topInsetPx
        plateauLp.marginEnd = topInsetPx
        binding.topPlateauIsland.layoutParams = plateauLp
        binding.topPlateauIsland.background = buildGlassCardDrawable(
            alphaPercent = launcherPrefs.topPlateauAlphaPercent,
            radiusDp = launcherPrefs.topPlateauRadiusDp,
            transparent = launcherPrefs.topPlateauTransparent
        )

        val sysAlign = launcherPrefs.systemWidgetAlignPercent
        val sysHoriz = resolveHorizontalGravity(sysAlign)
        val sysVert = resolveVerticalGravity(launcherPrefs.systemWidgetVerticalAlignPercent)
        val sysLp = binding.systemWidgetSlot.layoutParams as LinearLayout.LayoutParams
        sysLp.height = dp(launcherPrefs.systemWidgetHeightDp)
        sysLp.width = if (launcherPrefs.systemWidgetWidthDp > 0) dp(launcherPrefs.systemWidgetWidthDp) else ViewGroup.LayoutParams.MATCH_PARENT
        sysLp.gravity = sysVert or sysHoriz
        binding.systemWidgetSlot.layoutParams = sysLp
        binding.systemWidgetSlot.background = buildGlassCardDrawable(
            alphaPercent = launcherPrefs.systemWidgetAlphaPercent,
            radiusDp = launcherPrefs.systemWidgetRadiusDp,
            transparent = launcherPrefs.systemWidgetTransparent
        )
        applyRoundedClip(binding.systemWidgetSlot, launcherPrefs.systemWidgetRadiusDp)

        val theme = launcherPrefs.glassTheme
        val sheenBoost = if (isProEdition) launcherPrefs.proGlassSheenBoost else 0
        val drawerFillAlpha = if (launcherPrefs.drawerOverlayTransparent) 0 else {
            val basePct = if (theme.glossy) maxOf(76, launcherPrefs.appIslandAlphaPercent + 10) else maxOf(72, launcherPrefs.appIslandAlphaPercent)
            ((basePct / 100f) * 255).roundToInt().coerceIn(165, 245)
        }
        val themeRgb = theme.rgb
        val strokeRgb = theme.strokeRgb
        binding.appDrawerOverlay.setBackgroundColor(if (launcherPrefs.drawerOverlayTransparent) Color.TRANSPARENT else Color.argb(115, 0, 0, 0))
        val cardLp = binding.drawerSurfaceCard.layoutParams as FrameLayout.LayoutParams
        cardLp.marginStart = dp(12)
        cardLp.marginEnd = dp(14)
        cardLp.topMargin = dp(12)
        cardLp.bottomMargin = dp(12)
        binding.drawerSurfaceCard.layoutParams = cardLp
        binding.drawerSurfaceCard.background = if (launcherPrefs.drawerOverlayTransparent) {
            GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(launcherPrefs.drawerCornerRadiusDp).toFloat()
                setColor(Color.TRANSPARENT)
                setStroke(0, Color.TRANSPARENT)
            }
        } else if (theme.glossy) {
            GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    Color.argb(((drawerFillAlpha + 30 + sheenBoost / 2).coerceAtMost(255)), (Color.red(themeRgb) + 52).coerceAtMost(255), (Color.green(themeRgb) + 52).coerceAtMost(255), (Color.blue(themeRgb) + 52).coerceAtMost(255)),
                    Color.argb(drawerFillAlpha, Color.red(themeRgb), Color.green(themeRgb), Color.blue(themeRgb))
                )
            ).apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(launcherPrefs.drawerCornerRadiusDp).toFloat()
                setStroke(dp(1), Color.argb(200, Color.red(strokeRgb), Color.green(strokeRgb), Color.blue(strokeRgb)))
            }
        } else {
            GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(launcherPrefs.drawerCornerRadiusDp).toFloat()
                setColor(Color.argb(drawerFillAlpha, Color.red(themeRgb), Color.green(themeRgb), Color.blue(themeRgb)))
                setStroke(dp(1), Color.argb(145, Color.red(strokeRgb), Color.green(strokeRgb), Color.blue(strokeRgb)))
            }
        }
        applyRoundedClip(binding.drawerSurfaceCard, launcherPrefs.drawerCornerRadiusDp)

        val appIslandLp = binding.bottomAppIsland.layoutParams as LinearLayout.LayoutParams
        val appInsetPx = dp(launcherPrefs.appIslandInsetDp).coerceAtLeast(dp(12))
        appIslandLp.marginStart = appInsetPx
        appIslandLp.marginEnd = appInsetPx

        val swipeZoneLp = binding.drawerSwipeZone.layoutParams as LinearLayout.LayoutParams
        swipeZoneLp.marginStart = appInsetPx
        swipeZoneLp.marginEnd = appInsetPx
        binding.drawerSwipeZone.layoutParams = swipeZoneLp

        if (isDrawerMode) {
            binding.bottomAppIsland.visibility = View.GONE
            appIslandLp.weight = 0f
            appIslandLp.height = 0
            binding.bottomAppIsland.layoutParams = appIslandLp

            binding.drawerSwipeZone.visibility = View.VISIBLE
            binding.tvSwipeUpDrawerHint.text = if (isExtraHomeScreen) {
                "Screen ${activeHomeScreenIndex + 1} • Swipe left/right or up for Tray"
            } else {
                "Swipe up for Tray • Hold app & drag to place"
            }
            binding.tvSwipeUpDrawerHint.visibility = View.VISIBLE
            binding.tvDockContainer.visibility = View.GONE
            binding.trayModeDockContainer.visibility = if (launcherPrefs.showBottomTray) View.VISIBLE else View.GONE
        } else {
            binding.drawerSwipeZone.visibility = View.GONE
            binding.tvSwipeUpDrawerHint.visibility = View.GONE
            binding.trayModeDockContainer.visibility = View.GONE
            binding.tvDockContainer.visibility = if (launcherPrefs.showBottomTray) View.VISIBLE else View.GONE

            binding.bottomAppIsland.visibility = View.VISIBLE
            if (launcherPrefs.appIslandHeightDp > 0) {
                appIslandLp.weight = 0f
                appIslandLp.height = dp(launcherPrefs.appIslandHeightDp)
            } else {
                appIslandLp.weight = 1f
                appIslandLp.height = 0
            }
            binding.bottomAppIsland.layoutParams = appIslandLp
            binding.bottomAppIsland.background = buildGlassCardDrawable(
                alphaPercent = launcherPrefs.appIslandAlphaPercent,
                radiusDp = launcherPrefs.appIslandRadiusDp,
                transparent = launcherPrefs.appIslandTransparent
            )
        }

        val cols = launcherPrefs.gridColumns.coerceIn(1, 8)
        (binding.rvDirectApps.layoutManager as? GridLayoutManager)?.spanCount = cols
        (binding.rvDrawerApps.layoutManager as? GridLayoutManager)?.spanCount = cols
        directAdapter.updateAppearance(
            launcherPrefs.iconSizeDp,
            launcherPrefs.showAppLabels,
            launcherPrefs.gridRows,
            launcherPrefs.iconShape,
            launcherPrefs.iconCornerRadiusPercent,
            launcherPrefs.iconFinish
        )
        drawerAdapter.updateAppearance(
            launcherPrefs.iconSizeDp,
            launcherPrefs.showAppLabels,
            launcherPrefs.gridRows,
            launcherPrefs.iconShape,
            launcherPrefs.iconCornerRadiusPercent,
            launcherPrefs.iconFinish
        )
        renderPlacedHomeApps()
    }

    private fun buildGlassCardDrawable(
        alphaPercent: Int,
        radiusDp: Int,
        transparent: Boolean = false
    ): GradientDrawable {
        val theme = launcherPrefs.glassTheme
        if (transparent) {
            return GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(radiusDp).toFloat()
                setColor(Color.TRANSPARENT)
                setStroke(0, Color.TRANSPARENT)
            }
        }
        val r = Color.red(theme.rgb)
        val g = Color.green(theme.rgb)
        val b = Color.blue(theme.rgb)
        val sr = Color.red(theme.strokeRgb)
        val sg = Color.green(theme.strokeRgb)
        val sb = Color.blue(theme.strokeRgb)
        val sheenBoost = if (isProEdition) launcherPrefs.proGlassSheenBoost else 0

        return if (theme.glossy) {
            val sheenAlpha = (((alphaPercent + 32 + sheenBoost / 2).coerceAtMost(99)) / 100f * 255).roundToInt().coerceIn(55, 252)
            val midAlpha = (((alphaPercent + 12 + sheenBoost / 4).coerceAtMost(94)) / 100f * 255).roundToInt().coerceIn(25, 240)
            val botAlpha = ((alphaPercent / 100f) * 255).roundToInt().coerceIn(0, 225)
            val strokeAlpha = if (alphaPercent == 0) 0 else (((alphaPercent + 28).coerceAtMost(100)) / 100f * 235).roundToInt().coerceIn(0, 245)
            GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    Color.argb(sheenAlpha, (r + 56).coerceAtMost(255), (g + 56).coerceAtMost(255), (b + 56).coerceAtMost(255)),
                    Color.argb(midAlpha, (r + 14).coerceAtMost(255), (g + 14).coerceAtMost(255), (b + 14).coerceAtMost(255)),
                    Color.argb(botAlpha, (r - 12).coerceAtLeast(0), (g - 12).coerceAtLeast(0), (b - 12).coerceAtLeast(0))
                )
            ).apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(radiusDp).toFloat()
                setStroke(dp(1), Color.argb(strokeAlpha, (sr + 20).coerceAtMost(255), (sg + 20).coerceAtMost(255), (sb + 20).coerceAtMost(255)))
            }
        } else {
            val matteAlpha = (((alphaPercent * 0.9f).roundToInt()) / 100f * 255).roundToInt().coerceIn(0, 225)
            val strokeAlpha = if (alphaPercent == 0) 0 else ((alphaPercent / 100f) * 110 + 25).roundToInt().coerceIn(0, 150)
            GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(radiusDp).toFloat()
                setColor(Color.argb(matteAlpha, r, g, b))
                setStroke(dp(1), Color.argb(strokeAlpha, sr, sg, sb))
            }
        }
    }

    private fun buildDynamicWeatherDrawable(radiusDp: Int, alphaPercent: Int): GradientDrawable {
        val code = launcherPrefs.cachedWeatherCode
        val isDay = launcherPrefs.cachedWeatherIsDay
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val fillAlpha = ((alphaPercent.coerceAtLeast(35) / 100f) * 255).roundToInt().coerceIn(95, 240)

        val (startHex, endHex, strokeHex) = when {
            code in 95..99 -> Triple("#1E293B", "#0F172A", "#93C5FD")
            code in 51..67 || code in 80..82 -> Triple("#334155", "#1E3A8A", "#7DD3FC")
            code in 71..77 || code in 85..86 -> Triple("#CBD5E1", "#64748B", "#F8FAFC")
            code in 45..48 -> Triple("#64748B", "#475569", "#E2E8F0")
            code == 3 -> Triple("#475569", "#334155", "#CBD5E1")
            !isDay || hour >= 20 || hour < 5 -> Triple("#0F172A", "#1E1B4B", "#818CF8")
            hour in 5..7 -> Triple("#FB923C", "#38BDF8", "#FDE68A")
            hour in 17..19 -> Triple("#F97316", "#6366F1", "#FED7AA")
            code in 1..2 -> Triple("#0284C7", "#64748B", "#E0F2FE")
            else -> Triple("#0EA5E9", "#38BDF8", "#BAE6FD")
        }

        val c1 = Color.parseColor(startHex)
        val c2 = Color.parseColor(endHex)
        val st = Color.parseColor(strokeHex)

        return GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(
                Color.argb(fillAlpha, Color.red(c1), Color.green(c1), Color.blue(c1)),
                Color.argb(fillAlpha, Color.red(c2), Color.green(c2), Color.blue(c2))
            )
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setStroke(dp(1), Color.argb(180, Color.red(st), Color.green(st), Color.blue(st)))
        }
    }

    private fun applyRoundedClip(view: View, radiusDp: Int) {
        val rPx = dp(radiusDp).toFloat()
        view.clipToOutline = rPx > 0f
        view.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, outline: Outline) {
                outline.setRoundRect(0, 0, v.width, v.height, rPx)
            }
        }
    }

    private fun loadInstalledApps() {
        if (isLoadingApps) return
        isLoadingApps = true
        val pm = packageManager
        val ownPkg = packageName
        bgExecutor.execute {
            val entries = runCatching {
                val intent = Intent(Intent.ACTION_MAIN, null).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                }
                val resolved = pm.queryIntentActivities(intent, 0)
                resolved.mapNotNull { ri ->
                    val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
                    if (pkg == ownPkg) return@mapNotNull null
                    val cls = ri.activityInfo.name ?: return@mapNotNull null
                    val label = ri.loadLabel(pm)?.toString()?.trim().takeUnless { it.isNullOrEmpty() } ?: pkg
                    val icon = runCatching { ri.loadIcon(pm) }.getOrNull() ?: return@mapNotNull null
                    AppEntry(label, pkg, ComponentName(pkg, cls), icon)
                }.distinctBy { it.componentName }
                    .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
            }.getOrElse { emptyList() }

            mainHandler.post {
                isLoadingApps = false
                if (isFinishing || isDestroyed) return@post
                allInstalledApps = entries
                applyAppFilters(scrollToStart = true)
                renderBottomDock()
                renderPlacedHomeApps()
                updateProHudStrip()
            }
        }
    }

    private fun applyAppFilters(scrollToStart: Boolean = true) {
        val hidden = launcherPrefs.getHiddenPackages()
        visibleApps = allInstalledApps.filter { it.packageName !in hidden }

        val filteredDirect = if (directQuery.isBlank()) {
            visibleApps
        } else {
            visibleApps.filter { it.label.contains(directQuery, ignoreCase = true) }
        }
        directAdapter.submitList(filteredDirect)
        if (scrollToStart) {
            (binding.rvDirectApps.layoutManager as? GridLayoutManager)?.scrollToPositionWithOffset(0, 0)
            syncThumbToRecyclerView(binding.rvDirectApps, binding.edgeScrollTrack, binding.vEdgeScrollThumb)
        }

        val filteredDrawer = if (drawerQuery.isBlank()) {
            visibleApps
        } else {
            visibleApps.filter { it.label.contains(drawerQuery, ignoreCase = true) }
        }
        drawerAdapter.submitList(filteredDrawer)
        if (scrollToStart) {
            (binding.rvDrawerApps.layoutManager as? GridLayoutManager)?.scrollToPositionWithOffset(0, 0)
            syncThumbToRecyclerView(binding.rvDrawerApps, binding.drawerScrollTrack, binding.vDrawerScrollThumb)
        }
        updateProHudStrip()
    }

    private fun renderBottomDock() {
        binding.tvDockContainer.removeAllViews()
        binding.trayModeDockContainer.removeAllViews()
        if (!launcherPrefs.showBottomTray) return

        val maxSlots = launcherPrefs.gridColumns.coerceIn(1, 8)
        var dockPkgs = launcherPrefs.getDockPackages().filter { pkg ->
            allInstalledApps.any { it.packageName == pkg }
        }
        if (dockPkgs.isEmpty()) {
            val defaults = listOf(
                "com.google.android.dialer",
                "com.android.dialer",
                "com.google.android.apps.messaging",
                "com.android.mms",
                "com.android.chrome",
                "com.android.camera",
                "com.android.camera2"
            )
            dockPkgs = defaults.filter { def -> allInstalledApps.any { it.packageName == def } }.take(maxSlots)
            if (dockPkgs.isEmpty()) {
                dockPkgs = visibleApps.take(maxSlots).map { it.packageName }
            }
            if (dockPkgs.isNotEmpty()) {
                launcherPrefs.setDockPackages(dockPkgs)
            }
        }

        val dockEntries = dockPkgs.take(maxSlots).mapNotNull { pkg ->
            allInstalledApps.firstOrNull { it.packageName == pkg }
        }
        val iconPx = computeSharedIconSizePx()

        val themeRgb = launcherPrefs.glassTheme.rgb
        val strokeRgb = launcherPrefs.glassTheme.strokeRgb
        val sheenBoost = if (isProEdition) launcherPrefs.proGlassSheenBoost else 0
        val trayFillAlpha = ((launcherPrefs.bottomTrayAlphaPercent / 100f) * 255).roundToInt().coerceIn(0, 235)
        val widthFactor = (launcherPrefs.bottomTrayWidthPercent / 100f).coerceIn(0.7f, 1.0f)
        val sidePadPx = (((1f - widthFactor) * 0.5f) * resources.displayMetrics.widthPixels).roundToInt().coerceAtLeast(0)

        fun buildDockBar(): LinearLayout {
            val bar = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(4), dp(8), dp(4), dp(8))
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    if (launcherPrefs.bottomTrayHeightDp > 0) dp(launcherPrefs.bottomTrayHeightDp) else ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.CENTER_HORIZONTAL
                ).apply {
                    leftMargin = sidePadPx
                    rightMargin = sidePadPx
                }
                background = if (launcherPrefs.bottomTrayTransparent) {
                    GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dp(launcherPrefs.bottomTrayRadiusDp).toFloat()
                        setColor(Color.TRANSPARENT)
                        setStroke(0, Color.TRANSPARENT)
                    }
                } else if (launcherPrefs.glassTheme.glossy) {
                    GradientDrawable(
                        GradientDrawable.Orientation.TOP_BOTTOM,
                        intArrayOf(
                            Color.argb(((trayFillAlpha + 34 + sheenBoost / 2).coerceAtMost(254)), (Color.red(themeRgb) + 54).coerceAtMost(255), (Color.green(themeRgb) + 54).coerceAtMost(255), (Color.blue(themeRgb) + 54).coerceAtMost(255)),
                            Color.argb(trayFillAlpha, Color.red(themeRgb), Color.green(themeRgb), Color.blue(themeRgb))
                        )
                    ).apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dp(launcherPrefs.bottomTrayRadiusDp).toFloat()
                        setStroke(dp(1), Color.argb(195, Color.red(strokeRgb), Color.green(strokeRgb), Color.blue(strokeRgb)))
                    }
                } else {
                    GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dp(launcherPrefs.bottomTrayRadiusDp).toFloat()
                        setColor(Color.argb(((trayFillAlpha * 0.88f).roundToInt()).coerceIn(0, 225), Color.red(themeRgb), Color.green(themeRgb), Color.blue(themeRgb)))
                        setStroke(dp(1), Color.argb(120, Color.red(strokeRgb), Color.green(strokeRgb), Color.blue(strokeRgb)))
                    }
                }
            }

            for (slotIdx in 0 until maxSlots) {
                val entry = dockEntries.getOrNull(slotIdx)
                val slot = FrameLayout(this).apply {
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        gravity = Gravity.CENTER
                    }
                    setPadding(dp(2), dp(2), dp(2), dp(2))
                }
                if (entry != null) {
                    val iv = ImageView(this).apply {
                        layoutParams = FrameLayout.LayoutParams(iconPx, iconPx, Gravity.CENTER)
                        setImageDrawable(entry.icon)
                    }
                    ZenithIconRenderer.applyBorderlessStyle(
                        iv,
                        iconPx,
                        launcherPrefs.iconShape,
                        launcherPrefs.iconCornerRadiusPercent,
                        launcherPrefs.iconFinish
                    )
                    slot.addView(iv)

                    var dockTouchX = 0f
                    var dockTouchY = 0f
                    var dockDownX = 0f
                    var dockDownY = 0f
                    val dockSlop = ViewConfiguration.get(this@MainActivity).scaledTouchSlop.toFloat()
                    val dockDragRunnable = Runnable {
                        if (draggedAppEntry == null) {
                            beginDragDockAppToHome(entry, dockTouchX, dockTouchY)
                        }
                    }
                    slot.setOnTouchListener { _, event ->
                        dockTouchX = event.rawX
                        dockTouchY = event.rawY
                        when (event.actionMasked) {
                            MotionEvent.ACTION_DOWN -> {
                                dockDownX = event.rawX
                                dockDownY = event.rawY
                                mainHandler.removeCallbacks(dockDragRunnable)
                                mainHandler.postDelayed(dockDragRunnable, 230L)
                            }
                            MotionEvent.ACTION_MOVE -> {
                                if (draggedAppEntry == null &&
                                    (abs(event.rawX - dockDownX) > dockSlop || abs(event.rawY - dockDownY) > dockSlop)
                                ) {
                                    mainHandler.removeCallbacks(dockDragRunnable)
                                }
                            }
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                mainHandler.removeCallbacks(dockDragRunnable)
                            }
                        }
                        false
                    }
                    slot.setOnClickListener {
                        mainHandler.removeCallbacks(dockDragRunnable)
                        if (draggedAppEntry == null) launchApp(entry)
                    }
                    slot.setOnLongClickListener {
                        mainHandler.removeCallbacks(dockDragRunnable)
                        beginDragDockAppToHome(entry, dockTouchX, dockTouchY)
                        true
                    }
                } else {
                    val placeholder = View(this).apply {
                        layoutParams = FrameLayout.LayoutParams(iconPx, iconPx, Gravity.CENTER)
                    }
                    slot.addView(placeholder)
                }
                bar.addView(slot)
            }
            return bar
        }

        binding.tvDockContainer.addView(buildDockBar())
        binding.trayModeDockContainer.addView(buildDockBar())
    }

    private fun renderHomeWidget() {
        binding.homeWidgetSlot.removeAllViews()
        val module = launcherPrefs.homeWidgetModule
        if (module == CornerModule.NONE) {
            binding.homeWidgetSlot.visibility = View.GONE
            return
        }
        binding.homeWidgetSlot.visibility = View.VISIBLE

        val scale = launcherPrefs.widgetFontScalePercent / 100f
        val isDynamicWeather = (module == CornerModule.WEATHER && launcherPrefs.dynamicWeatherPill)
        val cardBg = if (isDynamicWeather) {
            buildDynamicWeatherDrawable(launcherPrefs.customWidgetRadiusDp, launcherPrefs.customWidgetAlphaPercent)
        } else {
            buildGlassCardDrawable(launcherPrefs.customWidgetAlphaPercent, launcherPrefs.customWidgetRadiusDp, launcherPrefs.customWidgetTransparent)
        }

        val cardWrapper = FrameLayout(this).apply {
            background = cardBg
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                if (launcherPrefs.customWidgetHeightDp > 0) ViewGroup.LayoutParams.MATCH_PARENT else ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        applyRoundedClip(cardWrapper, launcherPrefs.customWidgetRadiusDp)

        if (isDynamicWeather) {
            val code = launcherPrefs.cachedWeatherCode
            val isRaining = code in 51..67 || code in 80..82 || code in 95..99
            val isCloudy = code in 1..3 || code in 45..48
            if (isRaining || isCloudy) {
                cardWrapper.addView(
                    WeatherAtmosphereView(
                        this,
                        isRaining = isRaining,
                        isCloudy = isCloudy,
                        animateRain = isProEdition && launcherPrefs.proSpatialDepth
                    )
                )
            }
        }

        val widgetHoriz = when {
            launcherPrefs.customWidgetAlignPercent < 35 -> Gravity.START
            launcherPrefs.customWidgetAlignPercent > 65 -> Gravity.END
            else -> Gravity.CENTER_HORIZONTAL
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL or widgetHoriz
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
                Gravity.CENTER or widgetHoriz
            )
        }

        when (module) {
            CornerModule.WEATHER -> {
                val topRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL or widgetHoriz
                }
                val tvEmoji = TextView(this).apply {
                    text = resolveWeatherEmoji(launcherPrefs.cachedWeatherCode, launcherPrefs.cachedWeatherIsDay)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f * scale)
                    setPadding(0, 0, dp(6), 0)
                }
                val tvTemp = TextView(this).apply {
                    text = launcherPrefs.cachedWeatherTemp
                    setTextColor(Color.WHITE)
                    setTypeface(null, Typeface.BOLD)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f * scale)
                    maxLines = 1
                }
                topRow.addView(tvEmoji)
                topRow.addView(tvTemp)

                val tvMeta = TextView(this).apply {
                    text = launcherPrefs.cachedWeatherMeta
                    setTextColor(Color.parseColor("#F1F5F9"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f * scale)
                    gravity = widgetHoriz
                    maxLines = 2
                }
                card.addView(topRow)
                card.addView(tvMeta)
            }
            CornerModule.CALC -> {
                val tvTitle = TextView(this).apply {
                    text = "Calculator"
                    setTextColor(Color.WHITE)
                    setTypeface(null, Typeface.BOLD)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f * scale)
                }
                val tvSub = TextView(this).apply {
                    text = "Tap to open quick math"
                    setTextColor(Color.parseColor("#D9FFFFFF"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f * scale)
                }
                card.addView(tvTitle)
                card.addView(tvSub)
            }
            CornerModule.NOTE -> {
                val tvTitle = TextView(this).apply {
                    text = "Quick Note"
                    setTextColor(Color.parseColor("#38BDF8"))
                    setTypeface(null, Typeface.BOLD)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f * scale)
                }
                val tvBody = TextView(this).apply {
                    text = launcherPrefs.quickNoteText
                    setTextColor(Color.WHITE)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f * scale)
                    maxLines = 3
                }
                card.addView(tvTitle)
                card.addView(tvBody)
            }
            CornerModule.PINNED -> {
                val pinned = allInstalledApps.firstOrNull { it.packageName == launcherPrefs.pinnedPackage }
                val tvTitle = TextView(this).apply {
                    text = pinned?.label ?: "Pin an App"
                    setTextColor(Color.WHITE)
                    setTypeface(null, Typeface.BOLD)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f * scale)
                }
                val tvSub = TextView(this).apply {
                    text = if (pinned != null) "Tap to launch" else "Tap to choose app"
                    setTextColor(Color.parseColor("#D9FFFFFF"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f * scale)
                }
                card.addView(tvTitle)
                card.addView(tvSub)
            }
            CornerModule.WIDGET -> {
                val tvTitle = TextView(this).apply {
                    text = if (launcherPrefs.hostedAppWidgetId != -1) "System Widget Active" else "Add System Widget"
                    setTextColor(Color.WHITE)
                    setTypeface(null, Typeface.BOLD)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f * scale)
                }
                val tvSub = TextView(this).apply {
                    text = "Tap to pick Google Search or any widget"
                    setTextColor(Color.parseColor("#D9FFFFFF"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f * scale)
                }
                card.addView(tvTitle)
                card.addView(tvSub)
            }
            CornerModule.NONE -> Unit
        }

        cardWrapper.addView(card)
        binding.homeWidgetSlot.addView(cardWrapper)

        attachVerticalResize(
            target = binding.homeWidgetSlot,
            getCurrentValue = { launcherPrefs.widgetFontScalePercent },
            setNextValue = { launcherPrefs.widgetFontScalePercent = it.coerceIn(75, 140) },
            onResized = { _ -> renderHomeWidget() },
            onTap = {
                when (module) {
                    CornerModule.WEATHER -> fetchWeatherIfNeeded(forceRefresh = true)
                    CornerModule.CALC -> showCalculatorPopup()
                    CornerModule.NOTE -> showEditNoteDialog()
                    CornerModule.PINNED -> {
                        val entry = allInstalledApps.firstOrNull { it.packageName == launcherPrefs.pinnedPackage }
                        if (entry != null) launchApp(entry) else showPinAppDialog()
                    }
                    CornerModule.WIDGET -> startSystemWidgetPicker()
                    CornerModule.NONE -> Unit
                }
            },
            onLongPress = { showHomeLongPressMenu() }
        )
    }

    private fun startSystemWidgetPicker() {
        val newId = appWidgetHost.allocateAppWidgetId()
        pendingWidgetId = newId
        val pickIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_PICK).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, newId)
        }
        runCatching { pickWidgetLauncher.launch(pickIntent) }
            .onFailure {
                runCatching { appWidgetHost.deleteAppWidgetId(newId) }
                pendingWidgetId = -1
                Toast.makeText(this, "Widget picker unavailable on this ROM", Toast.LENGTH_SHORT).show()
            }
    }

    private fun commitSystemWidget(newWidgetId: Int) {
        val oldId = launcherPrefs.hostedAppWidgetId
        if (oldId != -1 && oldId != newWidgetId) {
            runCatching { appWidgetHost.deleteAppWidgetId(oldId) }
        }
        launcherPrefs.hostedAppWidgetId = newWidgetId
        mountedWidgetId = -1
        applyAllVisualSettings()
        mountSavedSystemWidget(force = true)
    }

    private fun removeSystemWidget() {
        val oldId = launcherPrefs.hostedAppWidgetId
        if (oldId != -1) {
            runCatching { appWidgetHost.deleteAppWidgetId(oldId) }
        }
        launcherPrefs.hostedAppWidgetId = -1
        mountedWidgetId = -1
        binding.systemWidgetSlot.removeAllViews()
        binding.systemWidgetSlot.visibility = View.GONE
        applyAllVisualSettings()
    }

    private fun mountSavedSystemWidget(force: Boolean = false) {
        val widgetId = launcherPrefs.hostedAppWidgetId
        if (widgetId == -1) {
            mountedWidgetId = -1
            binding.systemWidgetSlot.removeAllViews()
            binding.systemWidgetSlot.visibility = View.GONE
            return
        }
        if (!force && mountedWidgetId == widgetId && binding.systemWidgetSlot.childCount > 0) {
            binding.systemWidgetSlot.visibility = View.VISIBLE
            return
        }
        binding.systemWidgetSlot.removeAllViews()
        val info: AppWidgetProviderInfo? = appWidgetManager.getAppWidgetInfo(widgetId)
        if (info == null) {
            launcherPrefs.hostedAppWidgetId = -1
            mountedWidgetId = -1
            binding.systemWidgetSlot.visibility = View.GONE
            return
        }
        val hostView = appWidgetHost.createView(applicationContext, widgetId, info)
        hostView.setAppWidget(widgetId, info)
        hostView.layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        applyRoundedClip(hostView, launcherPrefs.systemWidgetRadiusDp)
        binding.systemWidgetSlot.visibility = View.VISIBLE
        binding.systemWidgetSlot.addView(hostView)
        applyRoundedClip(binding.systemWidgetSlot, launcherPrefs.systemWidgetRadiusDp)
        mountedWidgetId = widgetId
    }

    private fun attachVerticalResize(
        target: View,
        getCurrentValue: () -> Int,
        setNextValue: (Int) -> Unit,
        onResized: (Int) -> Unit,
        onTap: () -> Unit,
        onLongPress: (() -> Unit)? = null
    ) {
        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop.toFloat()
        var downRawY = 0f
        var startVal = 0
        var resized = false
        var longTriggered = false

        val longRunnable = Runnable {
            if (!resized) {
                longTriggered = true
                onLongPress?.invoke()
            }
        }

        val listener = View.OnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawY = event.rawY
                    startVal = getCurrentValue()
                    resized = false
                    longTriggered = false
                    mainHandler.removeCallbacks(longRunnable)
                    mainHandler.postDelayed(longRunnable, 240L)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = downRawY - event.rawY
                    if (!resized && abs(dy) > touchSlop) {
                        resized = true
                        mainHandler.removeCallbacks(longRunnable)
                    }
                    if (resized) {
                        val delta = (dy / dp(6)).roundToInt()
                        setNextValue(startVal + delta)
                        onResized(getCurrentValue())
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(longRunnable)
                    if (resized) {
                        resized = false
                    } else if (!longTriggered && event.actionMasked == MotionEvent.ACTION_UP) {
                        onTap()
                    }
                    true
                }
                else -> false
            }
        }

        fun bindAll(v: View) {
            v.isClickable = true
            v.setOnTouchListener(listener)
            if (v is ViewGroup) {
                for (i in 0 until v.childCount) {
                    bindAll(v.getChildAt(i))
                }
            }
        }

        bindAll(target)
    }

    private fun setupClockInteractions() {
        val showClockMenu: () -> Unit = {
            AlertDialog.Builder(this)
                .setTitle("Clock & Top Section (${launcherPrefs.clockSizeSp}sp)")
                .setItems(
                    arrayOf(
                        if (launcherPrefs.showDigitalClock) "Hide System Clock" else "Show System Clock",
                        "Add / Change System Widget (Google Search, etc.)",
                        if (launcherPrefs.hostedAppWidgetId != -1) "Remove System Widget" else "Change Custom Widget Card",
                        "Launcher Settings (Theme, Size, Corners & Glass)"
                    )
                ) { _, which ->
                    when (which) {
                        0 -> {
                            launcherPrefs.showDigitalClock = !launcherPrefs.showDigitalClock
                            applyAllVisualSettings()
                        }
                        1 -> startSystemWidgetPicker()
                        2 -> {
                            if (launcherPrefs.hostedAppWidgetId != -1) {
                                removeSystemWidget()
                            } else {
                                showWidgetModuleSelector()
                            }
                        }
                        3 -> openSettingsScreen()
                    }
                }
                .show()
        }

        attachVerticalResize(
            target = binding.clockBlock,
            getCurrentValue = { launcherPrefs.clockSizeSp },
            setNextValue = { launcherPrefs.clockSizeSp = it.coerceIn(22, 56) },
            onResized = { sp -> binding.tvClock.textSize = sp.toFloat() },
            onTap = showClockMenu,
            onLongPress = showClockMenu
        )
    }

    private fun showHomeLongPressMenu() {
        pruneEmptyTrailingScreens()
        val extras = launcherPrefs.getExtraTrayScreens()
        val items = mutableListOf<String>()
        if (screenHasApps(activeHomeScreenIndex)) {
            items.add("+ Screen (Next Home Screen)")
        }
        if (extras.isNotEmpty()) {
            val screenLabels = listOf("Screen 1") + extras.indices.map { "Screen ${it + 2}" }
            items.add("Switch Screen (${screenLabels.getOrElse(activeHomeScreenIndex) { "Screen 1" }})")
        }
        items.add("Launcher Settings (Theme, Top/Bottom Size, Corners & Glass)")
        items.add("Choose Custom Widget Card (${launcherPrefs.homeWidgetModule.label})")
        items.add("Add / Change System Widget (Google Search, etc.)")
        if (launcherPrefs.hostedAppWidgetId != -1) {
            items.add("Remove System Widget")
        }
        items.add(if (launcherPrefs.showBottomTray) "Disable Main App Tray" else "Enable Main App Tray")
        items.add("System Wallpaper")

        AlertDialog.Builder(this)
            .setTitle("Customize Home Screen")
            .setItems(items.toTypedArray()) { _, which ->
                val chosen = items[which]
                when {
                    chosen.startsWith("+ Screen") -> {
                        createAndTransitionToNextHomeScreen(announce = true)
                    }
                    chosen.startsWith("Switch Screen") -> {
                        val labels = (listOf("Screen 1") + extras.indices.map { "Screen ${it + 2}" }).toTypedArray()
                        AlertDialog.Builder(this)
                            .setTitle("Choose Screen")
                            .setItems(labels) { _, sIdx ->
                                transitionToHomeScreen(sIdx, slideFromRight = sIdx > activeHomeScreenIndex)
                            }
                            .show()
                    }
                    chosen.startsWith("Launcher Settings") -> openSettingsScreen()
                    chosen.startsWith("Choose Custom Widget") -> showWidgetModuleSelector()
                    chosen.startsWith("Add / Change System Widget") -> startSystemWidgetPicker()
                    chosen == "Remove System Widget" -> removeSystemWidget()
                    chosen.contains("Main App Tray") -> {
                        launcherPrefs.showBottomTray = !launcherPrefs.showBottomTray
                        applyAllVisualSettings()
                        renderBottomDock()
                    }
                    chosen == "System Wallpaper" -> {
                        runCatching { startActivity(Intent(Intent.ACTION_SET_WALLPAPER)) }
                    }
                }
            }
            .show()
    }

    private fun showWidgetModuleSelector() {
        val modules = CornerModule.entries
        val labels = modules.map { it.label }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Select Custom Widget Card")
            .setItems(labels) { _, which ->
                val selected = modules[which]
                launcherPrefs.homeWidgetModule = selected
                renderHomeWidget()
                if (selected == CornerModule.WIDGET && launcherPrefs.hostedAppWidgetId == -1) {
                    startSystemWidgetPicker()
                }
            }
            .show()
    }

    private fun openSettingsScreen() {
        startActivity(Intent(this, SettingsActivity::class.java))
    }

    private fun showAppContextMenu(entry: AppEntry) {
        val maxSlots = launcherPrefs.gridColumns.coerceIn(1, 8)
        val dockList = launcherPrefs.getDockPackages().toMutableList()
        val inDock = entry.packageName in dockList
        val options = mutableListOf(
            if (inDock) "Remove from Main Tray" else "Add to Main Tray",
            "App Info",
            "Uninstall"
        )
        if (isProEdition) {
            options.add("Hide App in Pro")
        }
        AlertDialog.Builder(this)
            .setTitle(entry.label)
            .setItems(options.toTypedArray()) { _, which ->
                when (which) {
                    0 -> {
                        if (inDock) {
                            dockList.remove(entry.packageName)
                        } else if (dockList.size < maxSlots) {
                            dockList.add(entry.packageName)
                        } else if (dockList.isNotEmpty()) {
                            dockList[dockList.lastIndex] = entry.packageName
                        }
                        launcherPrefs.setDockPackages(dockList)
                        renderBottomDock()
                    }
                    1 -> {
                        val infoIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.parse("package:${entry.packageName}")
                        }
                        runCatching { startActivity(infoIntent) }
                    }
                    2 -> {
                        val delIntent = Intent(Intent.ACTION_DELETE).apply {
                            data = Uri.parse("package:${entry.packageName}")
                        }
                        runCatching { startActivity(delIntent) }
                    }
                    3 -> {
                        val updated = launcherPrefs.getHiddenPackages().toMutableSet().apply {
                            add(entry.packageName)
                        }
                        launcherPrefs.setHiddenPackages(updated)
                        applyAppFilters(scrollToStart = false)
                        Toast.makeText(this, "Hidden ${entry.label}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .show()
    }

    private fun launchApp(entry: AppEntry) {
        resetSearchAndScrollToStart()
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = entry.componentName
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        }
        runCatching { startActivity(intent) }
            .onFailure {
                Toast.makeText(this, "Unable to open ${entry.label}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun setupSearchBars() {
        binding.btnDirectSearchGlass.setOnClickListener {
            toggleDirectSearch(binding.directSearchBar.visibility != View.VISIBLE)
        }
        binding.btnClearDirectSearch.setOnClickListener {
            binding.etDirectSearch.setText("")
            toggleDirectSearch(false)
        }
        binding.etDirectSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                directQuery = s?.toString().orEmpty()
                applyAppFilters(scrollToStart = true)
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })

        binding.btnClearDrawerSearch.setOnClickListener {
            binding.etDrawerSearch.setText("")
            toggleDrawerSearch(false)
        }
        binding.etDrawerSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                drawerQuery = s?.toString().orEmpty()
                applyAppFilters(scrollToStart = true)
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })
    }

    private fun toggleDirectSearch(show: Boolean) {
        binding.directSearchBar.visibility = if (show) View.VISIBLE else View.GONE
        if (show) {
            binding.etDirectSearch.requestFocus()
            (getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager)
                ?.showSoftInput(binding.etDirectSearch, InputMethodManager.SHOW_IMPLICIT)
        } else {
            directQuery = ""
            binding.etDirectSearch.setText("")
            (getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager)
                ?.hideSoftInputFromWindow(binding.etDirectSearch.windowToken, 0)
            applyAppFilters(scrollToStart = true)
        }
    }

    private fun toggleDrawerSearch(show: Boolean) {
        binding.drawerSearchBar.visibility = if (show) View.VISIBLE else View.GONE
        if (show) {
            binding.etDrawerSearch.requestFocus()
            (getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager)
                ?.showSoftInput(binding.etDrawerSearch, InputMethodManager.SHOW_IMPLICIT)
        } else {
            drawerQuery = ""
            binding.etDrawerSearch.setText("")
            (getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager)
                ?.hideSoftInputFromWindow(binding.etDrawerSearch.windowToken, 0)
            applyAppFilters(scrollToStart = true)
        }
    }

    private fun setupDrawerInteractions() {
        binding.tvSwipeUpDrawerHint.setOnClickListener { openAppDrawer() }
        binding.drawerHeader.setOnClickListener { closeAppDrawer(animate = isProEdition) }

        var openStartX = 0f
        var openStartY = 0f
        var openedInGesture = false
        val swipeZoneListener = View.OnTouchListener { _, event ->
            if (!launcherPrefs.useDrawerMode) return@OnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    openStartX = event.rawX
                    openStartY = event.rawY
                    openedInGesture = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - openStartX
                    val dy = openStartY - event.rawY
                    if (!openedInGesture && dy > dp(42) && abs(dy) > abs(dx) * 1.2f) {
                        openedInGesture = true
                        openAppDrawer()
                    } else if (!openedInGesture && abs(dx) > dp(65) && abs(dx) > abs(dy) * 1.4f) {
                        openedInGesture = true
                        pruneEmptyTrailingScreens()
                        val maxScreen = launcherPrefs.getExtraTrayScreens().size
                        if (dx < 0 && activeHomeScreenIndex > 0) {
                            transitionToHomeScreen(activeHomeScreenIndex - 1, slideFromRight = false)
                        } else if (dx > 0 && activeHomeScreenIndex < maxScreen) {
                            transitionToHomeScreen(activeHomeScreenIndex + 1, slideFromRight = true)
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!openedInGesture && (openStartY - event.rawY) > dp(32)) {
                        openAppDrawer()
                    }
                    true
                }
                else -> false
            }
        }

        val doubleTapDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (launcherPrefs.doubleTapToSleep && draggedAppEntry == null) {
                    if (!LauncherLockService.lockScreenNow()) {
                        Toast.makeText(
                            this@MainActivity,
                            "Enable Zenith Double Tap to Sleep in Accessibility to lock screen",
                            Toast.LENGTH_SHORT
                        ).show()
                        runCatching {
                            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }
                    }
                    return true
                }
                return false
            }
        })

        binding.drawerSwipeZone.setOnTouchListener { v, event ->
            doubleTapDetector.onTouchEvent(event)
            swipeZoneListener.onTouch(v, event)
        }
        binding.rootContainer.setOnTouchListener { _, event ->
            if (binding.appDrawerOverlay.visibility != View.VISIBLE && draggedAppEntry == null) {
                doubleTapDetector.onTouchEvent(event)
            }
            false
        }

        var closeStartY = 0f
        val closeSwipeListener = View.OnTouchListener { _, event ->
            if (draggedAppEntry != null) return@OnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    closeStartY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (event.rawY - closeStartY > dp(65)) {
                        closeAppDrawer(animate = isProEdition)
                        closeStartY = event.rawY + dp(999)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (event.rawY - closeStartY > dp(55)) {
                        closeAppDrawer(animate = isProEdition)
                    }
                    true
                }
                else -> false
            }
        }
        binding.drawerHeader.setOnTouchListener(closeSwipeListener)
        binding.appDrawerOverlay.setOnTouchListener(closeSwipeListener)

        var listStartY = 0f
        binding.rvDrawerApps.addOnItemTouchListener(object : RecyclerView.SimpleOnItemTouchListener() {
            override fun onInterceptTouchEvent(rv: RecyclerView, e: MotionEvent): Boolean {
                if (draggedAppEntry != null) return true
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> listStartY = e.rawY
                    MotionEvent.ACTION_MOVE -> {
                        val atTop = !rv.canScrollVertically(-1)
                        if (atTop && (e.rawY - listStartY) > dp(90)) {
                            closeAppDrawer(animate = isProEdition)
                            return true
                        }
                    }
                }
                return false
            }
        })
    }

    private fun openAppDrawer() {
        if (isAnimatingDrawer || binding.appDrawerOverlay.visibility == View.VISIBLE) return
        binding.mainVerticalShell.visibility = View.GONE
        binding.rightEdgeColumn.visibility = View.GONE
        (binding.rvDrawerApps.layoutManager as? GridLayoutManager)?.scrollToPositionWithOffset(0, 0)
        syncThumbToRecyclerView(binding.rvDrawerApps, binding.drawerScrollTrack, binding.vDrawerScrollThumb)

        binding.appDrawerOverlay.visibility = View.VISIBLE
        binding.appDrawerOverlay.bringToFront()
        binding.removeDropZone.bringToFront()
        binding.ivFloatingDragIcon.bringToFront()
        binding.alphaJumpBubble.bringToFront()

        if (!isProEdition) {
            binding.drawerSurfaceCard.alpha = 1f
            binding.drawerSurfaceCard.translationY = 0f
            binding.drawerSurfaceCard.scaleX = 1f
            binding.drawerSurfaceCard.scaleY = 1f
            binding.drawerScrollTrack.alpha = 1f
            return
        }

        isAnimatingDrawer = true
        binding.drawerSurfaceCard.alpha = 0f
        binding.drawerSurfaceCard.translationY = dp(48).toFloat()
        binding.drawerSurfaceCard.scaleX = if (launcherPrefs.proSpatialDepth) 0.94f else 0.96f
        binding.drawerSurfaceCard.scaleY = if (launcherPrefs.proSpatialDepth) 0.94f else 0.96f
        binding.drawerScrollTrack.alpha = 0f

        binding.drawerSurfaceCard.animate()
            .alpha(1f)
            .translationY(0f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(220L)
            .setInterpolator(OvershootInterpolator(0.85f))
            .withEndAction { isAnimatingDrawer = false }
            .start()

        binding.drawerScrollTrack.animate()
            .alpha(1f)
            .setDuration(180L)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    private fun closeAppDrawer(animate: Boolean) {
        toggleDrawerSearch(false)
        binding.alphaJumpBubble.visibility = View.GONE
        hideRemoveDropZone()
        binding.drawerSurfaceCard.alpha = 1f
        binding.drawerScrollTrack.alpha = 1f
        if (!animate || !isProEdition) {
            isAnimatingDrawer = false
            binding.drawerSurfaceCard.animate().cancel()
            binding.drawerSurfaceCard.translationY = 0f
            binding.drawerSurfaceCard.scaleX = 1f
            binding.drawerSurfaceCard.scaleY = 1f
            binding.appDrawerOverlay.visibility = View.GONE
            applyAllVisualSettings()
            return
        }
        if (isAnimatingDrawer || binding.appDrawerOverlay.visibility != View.VISIBLE) return
        isAnimatingDrawer = true
        binding.drawerSurfaceCard.animate()
            .alpha(0f)
            .translationY(dp(36).toFloat())
            .scaleX(0.96f)
            .scaleY(0.96f)
            .setDuration(170L)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                binding.appDrawerOverlay.visibility = View.GONE
                binding.drawerSurfaceCard.alpha = 1f
                binding.drawerSurfaceCard.translationY = 0f
                binding.drawerSurfaceCard.scaleX = 1f
                binding.drawerSurfaceCard.scaleY = 1f
                isAnimatingDrawer = false
                applyAllVisualSettings()
            }
            .start()
    }

    private fun fetchWeatherIfNeeded(forceRefresh: Boolean) {
        val now = System.currentTimeMillis()
        if (!forceRefresh && now - launcherPrefs.lastWeatherFetchMs < 30 * 60 * 1000L) return

        bgExecutor.execute {
            runCatching {
                val url = URL("https://api.open-meteo.com/v1/forecast?latitude=19.2183&longitude=72.9781&current=temperature_2m,weather_code,is_day,wind_speed_10m")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = 5000
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val current = JSONObject(body).getJSONObject("current")
                val temp = current.getDouble("temperature_2m").roundToInt()
                val code = current.getInt("weather_code")
                val isDay = current.getInt("is_day") == 1
                val wind = current.getDouble("wind_speed_10m").roundToInt()

                launcherPrefs.cachedWeatherTemp = "${temp}\u00B0C"
                launcherPrefs.cachedWeatherMeta = "Thane \u2022 ${if (isDay) "Day" else "Night"} \u2022 $wind km/h"
                launcherPrefs.cachedWeatherCode = code
                launcherPrefs.cachedWeatherIsDay = isDay
                launcherPrefs.lastWeatherFetchMs = System.currentTimeMillis()

                mainHandler.post { renderHomeWidget() }
            }
        }
    }

    private fun resolveWeatherEmoji(code: Int, isDay: Boolean): String = when (code) {
        0 -> if (isDay) "\u2600\uFE0F" else "\uD83C\uDF19"
        1, 2 -> if (isDay) "\u26C5" else "\u2601\uFE0F"
        3, 45, 48 -> "\u2601\uFE0F"
        in 51..67, in 80..82 -> "\uD83C\uDF27\uFE0F"
        in 95..99 -> "\u26C8\uFE0F"
        else -> "\uD83C\uDF24\uFE0F"
    }

    private fun showEditNoteDialog() {
        val et = EditText(this).apply {
            setText(launcherPrefs.quickNoteText)
            setSelection(text.length)
        }
        AlertDialog.Builder(this)
            .setTitle("Edit Quick Note")
            .setView(et)
            .setPositiveButton("Save") { _, _ ->
                launcherPrefs.quickNoteText = et.text.toString().ifBlank { "Tap to add a quick note..." }
                renderHomeWidget()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showPinAppDialog() {
        val labels = allInstalledApps.map { it.label }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Pin App to Widget")
            .setItems(labels) { _, which ->
                launcherPrefs.pinnedPackage = allInstalledApps[which].packageName
                renderHomeWidget()
            }
            .show()
    }

    private fun showCalculatorPopup() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(12))
        }
        val etA = EditText(this).apply { hint = "First number"; inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL }
        val etB = EditText(this).apply { hint = "Second number"; inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL }
        val tvRes = TextView(this).apply { text = "Result: -"; textSize = 16f; setPadding(0, dp(8), 0, dp(8)) }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

        listOf("+", "-", "x", "/").forEach { op ->
            val btn = Button(this).apply {
                text = op
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    val a = etA.text.toString().toDoubleOrNull() ?: 0.0
                    val b = etB.text.toString().toDoubleOrNull() ?: 0.0
                    val r = when (op) {
                        "+" -> a + b
                        "-" -> a - b
                        "x" -> a * b
                        "/" -> if (b != 0.0) a / b else Double.NaN
                        else -> 0.0
                    }
                    tvRes.text = String.format(Locale.US, "Result: %.4f", r).trimEnd('0').trimEnd('.')
                }
            }
            row.addView(btn)
        }
        layout.addView(etA)
        layout.addView(etB)
        layout.addView(row)
        layout.addView(tvRes)

        AlertDialog.Builder(this)
            .setTitle("Quick Calculator")
            .setView(layout)
            .setPositiveButton("Close", null)
            .show()
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).roundToInt()
}

class WeatherAtmosphereView(
    context: Context,
    private val isRaining: Boolean,
    private val isCloudy: Boolean,
    private val animateRain: Boolean
) : View(context) {

    private val dropPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(145, 224, 242, 254)
        strokeWidth = 3f
        strokeCap = Paint.Cap.ROUND
    }

    private val cloudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(42, 255, 255, 255)
    }

    private val drops = FloatArray(14) { Random.nextFloat() }
    private val dropSpeeds = FloatArray(14) { 0.025f + Random.nextFloat() * 0.025f }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        if (isCloudy || isRaining) {
            canvas.drawCircle(w * 0.78f, h * 0.28f, h * 0.34f, cloudPaint)
            canvas.drawCircle(w * 0.62f, h * 0.36f, h * 0.26f, cloudPaint)
        }

        if (isRaining) {
            for (i in drops.indices) {
                val x = ((i + 0.5f) / drops.size) * w
                val y = drops[i] * h
                canvas.drawLine(x, y, x - 5f, y + 14f, dropPaint)
                if (animateRain) {
                    drops[i] += dropSpeeds[i]
                    if (drops[i] > 1f) drops[i] = 0f
                }
            }
            if (animateRain) {
                postInvalidateDelayed(45L)
            }
        }
    }
}

class AppEntryDiffCallback(
    private val oldList: List<AppEntry>,
    private val newList: List<AppEntry>
) : DiffUtil.Callback() {
    override fun getOldListSize(): Int = oldList.size
    override fun getNewListSize(): Int = newList.size
    override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean =
        oldList[oldItemPosition].componentName == newList[newItemPosition].componentName
    override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean =
        oldList[oldItemPosition].label == newList[newItemPosition].label &&
            oldList[oldItemPosition].icon === newList[newItemPosition].icon
}

class AppGridAdapter(
    private var iconSizeDp: Int,
    private var showLabels: Boolean,
    private var targetRows: Int = 4,
    private var iconShape: IconShape = IconShape.ROUNDED_SQUARE,
    private var iconCornerRadiusPercent: Int = 24,
    private var iconFinish: IconFinish = IconFinish.MATTE,
    private val onAppClick: (AppEntry) -> Unit,
    private val onAppLongClick: (AppEntry) -> Unit,
    private val onAppDragStart: ((AppEntry, Float, Float) -> Unit)? = null
) : RecyclerView.Adapter<AppGridAdapter.AppViewHolder>() {

    var currentList: List<AppEntry> = emptyList()
        private set

    fun submitList(items: List<AppEntry>) {
        val diff = DiffUtil.calculateDiff(AppEntryDiffCallback(currentList, items))
        currentList = items
        diff.dispatchUpdatesTo(this)
    }

    fun updateAppearance(
        newIconSizeDp: Int,
        newShowLabels: Boolean,
        newTargetRows: Int = targetRows,
        newIconShape: IconShape = iconShape,
        newIconCornerRadiusPercent: Int = iconCornerRadiusPercent,
        newIconFinish: IconFinish = iconFinish
    ) {
        val changed = iconSizeDp != newIconSizeDp ||
            showLabels != newShowLabels ||
            targetRows != newTargetRows ||
            iconShape != newIconShape ||
            iconCornerRadiusPercent != newIconCornerRadiusPercent ||
            iconFinish != newIconFinish
        iconSizeDp = newIconSizeDp
        showLabels = newShowLabels
        targetRows = newTargetRows.coerceIn(3, 5)
        iconShape = newIconShape
        iconCornerRadiusPercent = newIconCornerRadiusPercent.coerceIn(0, 50)
        iconFinish = newIconFinish
        if (changed) {
            notifyDataSetChanged()
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AppViewHolder {
        val root = LinearLayout(parent.context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(4, 8, 4, 8)
            layoutParams = RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val iv = ImageView(parent.context)
        val tv = TextView(parent.context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { gravity = Gravity.CENTER_HORIZONTAL }
            setTextColor(Color.WHITE)
            textSize = 11.5f
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
            setPadding(2, 6, 2, 0)
        }
        root.addView(iv)
        root.addView(tv)
        return AppViewHolder(root, iv, tv, onAppClick, onAppLongClick, onAppDragStart)
    }

    override fun onBindViewHolder(holder: AppViewHolder, position: Int) {
        val item = currentList[position]
        holder.currentItem = item
        val dm = holder.itemView.resources.displayMetrics
        val px = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, iconSizeDp.toFloat(), dm).roundToInt()
        val minPx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 34f, dm).roundToInt()
        val maxPx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 76f, dm).roundToInt()
        val rowScale = (4f / targetRows.coerceIn(3, 5)).coerceIn(0.82f, 1.18f)
        val effectivePx = (px * rowScale).roundToInt().coerceIn(minPx, maxPx)
        val vPad = (10f * rowScale).roundToInt().coerceIn(4, 14)

        holder.itemView.setPadding(4, vPad, 4, vPad)
        holder.iconView.layoutParams = LinearLayout.LayoutParams(effectivePx, effectivePx)
        holder.iconView.setImageDrawable(item.icon)
        ZenithIconRenderer.applyBorderlessStyle(
            holder.iconView,
            effectivePx,
            iconShape,
            iconCornerRadiusPercent,
            iconFinish
        )

        holder.labelView.text = item.label
        holder.labelView.gravity = Gravity.CENTER
        holder.labelView.textAlignment = View.TEXT_ALIGNMENT_CENTER
        holder.labelView.visibility = if (showLabels) View.VISIBLE else View.GONE
    }

    override fun getItemCount(): Int = currentList.size

    class AppViewHolder(
        itemView: View,
        val iconView: ImageView,
        val labelView: TextView,
        private val onAppClick: (AppEntry) -> Unit,
        private val onAppLongClick: (AppEntry) -> Unit,
        private val onAppDragStart: ((AppEntry, Float, Float) -> Unit)?
    ) : RecyclerView.ViewHolder(itemView) {
        var currentItem: AppEntry? = null
        private var lastRawX: Float = 0f
        private var lastRawY: Float = 0f
        private var downRawX: Float = 0f
        private var downRawY: Float = 0f
        private val handler = Handler(Looper.getMainLooper())
        private val slop = ViewConfiguration.get(itemView.context).scaledTouchSlop.toFloat()

        private val dragRunnable = Runnable {
            val item = currentItem ?: return@Runnable
            if (onAppDragStart != null) {
                onAppDragStart(item, lastRawX, lastRawY)
            } else {
                onAppLongClick(item)
            }
        }

        init {
            itemView.setOnTouchListener { _, event ->
                lastRawX = event.rawX
                lastRawY = event.rawY
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downRawX = event.rawX
                        downRawY = event.rawY
                        handler.removeCallbacks(dragRunnable)
                        handler.postDelayed(dragRunnable, 230L)
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (abs(event.rawX - downRawX) > slop || abs(event.rawY - downRawY) > slop) {
                            handler.removeCallbacks(dragRunnable)
                        }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        handler.removeCallbacks(dragRunnable)
                    }
                }
                false
            }
            itemView.setOnClickListener {
                handler.removeCallbacks(dragRunnable)
                currentItem?.let(onAppClick)
            }
            itemView.setOnLongClickListener {
                handler.removeCallbacks(dragRunnable)
                val item = currentItem ?: return@setOnLongClickListener true
                if (onAppDragStart != null) {
                    onAppDragStart(item, lastRawX, lastRawY)
                } else {
                    onAppLongClick(item)
                }
                true
            }
        }
    }
}
