package com.vgleadsheets.remaster

import android.content.Intent
import androidx.core.net.toUri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metrox.viewmodel.LocalMetroViewModelFactory
import net.sigmabeta.sage.android.firstcontent.firstContentReporter
import net.sigmabeta.sage.logging.Hatchet
import com.vgleadsheets.nav.ActivityEvent
import com.vgleadsheets.nav.NavViewModel
import com.vgleadsheets.nav.SystemUiVisibility
import com.vgleadsheets.pdf.LocalSheetDecoderSource
import net.sigmabeta.sage.ui.composables.subs.LocalFirstContentReporter
import net.sigmabeta.sage.ui.perf.LocalLogger
import net.sigmabeta.sage.ui.themes.ThemedSystemBars
import com.vgleadsheets.scaffold.AppUiViewModel
import com.vgleadsheets.scaffold.RemasterAppUi
import com.vgleadsheets.scaffold.systemui.SystemUiState
import com.vgleadsheets.scaffold.systemui.SystemUiViewModel
import com.vgleadsheets.composables.ProvideVglsRenderers
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow

class RemasteredActivity : ComponentActivity() {
    // The Application implements ActivityGraph; this replaces Hilt's @AndroidEntryPoint member injection.
    private val activityGraph: ActivityGraph get() = application as ActivityGraph

    private val hatchet: Hatchet get() = activityGraph.hatchet
    private val stringProvider get() = activityGraph.stringProvider

    private val navViewModel: NavViewModel by viewModels { activityGraph.metroViewModelFactory }

    private val systemUiViewModel: SystemUiViewModel by viewModels { activityGraph.metroViewModelFactory }

    private val appUiViewModel: AppUiViewModel by viewModels { activityGraph.metroViewModelFactory }

    // Per Activity, so a warm launch's recreated Activity reports its own first content. Null outside the
    // benchmark build, which costs the image composables a null check.
    private val firstContentReporter: (() -> Unit)? by lazy {
        firstContentReporter(enabled = activityGraph.firstContentEnabled)
    }

    // Edge-to-edge with bar icons that follow the app's own theme setting, not just the system's.
    private val systemBars = ThemedSystemBars(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Bind this Activity so the (AppScope) wake-lock manager can toggle its window flags, and
        // touch the dependency initializer to preserve its former eager (Hilt-injected) side effects.
        activityGraph.bindActivity(this)
        activityGraph.activityDependencyInitializer

        installSplashScreen()
        setupEdgeToEdge()
        printDisplayDetails()

        val windowInsetController = WindowInsetsControllerCompat(window, window.decorView)
        // API 30 and below otherwise spend the user's first touch re-showing the hidden bars (and consume
        // it), so a swipe meant to turn the viewer's page would do nothing. Swipe-to-reveal is the
        // default from API 31 up; asking for it here makes older versions behave the same.
        windowInsetController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        setupNavEventListener()
        handleLaunchLink(savedInstanceState)
        setupSystemUiListener(windowInsetController)

        setContent {
            // AppTheme is applied inside RemasterAppUi so the persisted theme choice (read from the
            // shell's AppUiViewModel) picks the color scheme.
            CompositionLocalProvider(
                LocalSheetDecoderSource provides activityGraph.sheetDecoderSource,
                LocalMetroViewModelFactory provides activityGraph.metroViewModelFactory,
                LocalFirstContentReporter provides firstContentReporter,
            ) {
                ProvideVglsRenderers(stringProvider) {
                CompositionLocalProvider(LocalLogger provides hatchet) {
                    RemasterAppUi(
                        modifier = Modifier
                    )
                    // PdfTestScreen(modifier = Modifier)
                }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openLinkFrom(intent)
    }

    override fun onDestroy() {
        activityGraph.unbindActivity()
        super.onDestroy()
    }

    /**
     * Opens the link this Activity was launched with, once. A recreated Activity (rotation, process
     * death) gets the same intent back with a non-null saved state, and a task resumed from Recents
     * is marked as launched from history; neither is a new request.
     */
    private fun handleLaunchLink(savedInstanceState: Bundle?) {
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromHistory) {
            openLinkFrom(intent)
        }
    }

    private fun openLinkFrom(intent: Intent) {
        if (intent.action != Intent.ACTION_VIEW) return
        val text = intent.dataString ?: return
        if (!navViewModel.openLink(text)) {
            hatchet.w("Ignoring invalid link: $text")
        }
    }

    private fun restartApp() {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
        val componentName = intent!!.component
        val mainIntent = Intent.makeRestartActivityTask(componentName)

        // Required for API 34 and later
        // Ref: https://developer.android.com/about/versions/14/behavior-changes-14#safer-intents
        mainIntent.setPackage(packageName)
        startActivity(mainIntent)
        Runtime.getRuntime().exit(0)
    }

    private fun setupNavEventListener() {
        navViewModel.activityEvents
            .receiveAsFlow()
            .onEach { handleNavEvent(it) }
            .launchIn(navViewModel.viewModelScope)
    }

    private fun setupSystemUiListener(windowInsetController: WindowInsetsControllerCompat) {
        systemUiViewModel.uiState
            .onEach { handleSystemUiState(it, windowInsetController) }
            .launchIn(systemUiViewModel.viewModelScope)
    }

    private fun handleNavEvent(event: ActivityEvent) {
        when (event) {
            ActivityEvent.Finish -> finish()
            is ActivityEvent.LaunchUrl -> startActivity(Intent(Intent.ACTION_VIEW, event.url.toUri()))
            ActivityEvent.Restart -> restartApp()
        }
    }

    private fun handleSystemUiState(state: SystemUiState, windowInsetController: WindowInsetsControllerCompat) {
        if (state.actualVisibility == SystemUiVisibility.VISIBLE) {
            windowInsetController.show(WindowInsetsCompat.Type.systemBars())
        } else {
            windowInsetController.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun setupEdgeToEdge() {
        systemBars.enable()

        // lifecycleScope, not the ViewModel's scope: this touches the Activity's window.
        appUiViewModel.themeMode
            .onEach { systemBars.setDarkTheme(it.darkOverride) }
            .launchIn(lifecycleScope)
    }

    private fun printDisplayDetails() {
        val displayMetrics = resources.displayMetrics
        val widthPixels = displayMetrics.widthPixels
        val heightPixels = displayMetrics.heightPixels

        hatchet.v("Device screen DPI: ${displayMetrics.densityDpi}")
        hatchet.v("Device screen scaling factor: ${displayMetrics.density}")
        hatchet.v("Device screen size: ${widthPixels}x$heightPixels")
        hatchet.v(
            "Device screen size (scaled): ${(widthPixels / displayMetrics.density).roundToInt()}" +
                "x${(heightPixels / displayMetrics.density).roundToInt()}"
        )
    }
}
