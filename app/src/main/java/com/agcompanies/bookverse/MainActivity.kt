package com.agcompanies.bookverse

import android.os.Bundle
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import com.agcompanies.bookverse.app.BookVerseApplication
import com.agcompanies.bookverse.app.BookVerseShell
import com.agcompanies.bookverse.app.BookVerseViewModel
import com.agcompanies.bookverse.core.theme.BookVerseTheme
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private val viewModel: BookVerseViewModel by viewModels {
        val app = application as BookVerseApplication
        BookVerseViewModel.Factory(app.container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val app = application as BookVerseApplication
            val languageManager = app.container.languageManager
            val performanceMonitor = app.container.performanceMonitor

            val languageMode by viewModel.languageMode.collectAsState()
            val reduceEffects by viewModel.reduceEffects.collectAsState()

            val effectiveLocale = remember(languageMode) {
                languageManager.resolveEffectiveLocale(languageMode, Locale.getDefault())
            }
            val localizedContext = remember(effectiveLocale, this) {
                languageManager.createLocalizedContext(this, effectiveLocale)
            }
            val layoutDirection = remember(effectiveLocale) {
                languageManager.layoutDirectionFor(effectiveLocale)
            }
            val isUrdu = effectiveLocale.language == "ur"

            DisposableEffect(this) {
                val detach = performanceMonitor.attachFrameMetricsObserver(this@MainActivity) {
                    viewModel.onSlowFramesDetected()
                }
                onDispose { detach?.invoke() }
            }

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalLayoutDirection provides layoutDirection,
                LocalActivityResultRegistryOwner provides this@MainActivity,
            ) {
                BookVerseTheme(
                    isUrdu = isUrdu,
                    reduceEffects = reduceEffects,
                ) {
                    BookVerseShell(viewModel = viewModel)
                }
            }
        }
    }
}
