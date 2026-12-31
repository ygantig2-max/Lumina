package com.lumina.reader

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.lumina.reader.data.preferences.ReaderSettings
import com.lumina.reader.ui.i18n.LocalStrings
import com.lumina.reader.ui.i18n.resolveStrings
import com.lumina.reader.ui.library.LibraryScreen
import com.lumina.reader.ui.library.LibraryViewModel
import com.lumina.reader.ui.reader.ReaderScreen
import com.lumina.reader.ui.reader.ReaderViewModel
import com.lumina.reader.ui.theme.LuminaTheme

class VolumeKeyController {
    var onVolumeKey: ((isDown: Boolean) -> Boolean)? = null
}

val LocalVolumeKeyController = staticCompositionLocalOf<VolumeKeyController> {
    error("LocalVolumeKeyController not provided")
}

class MainActivity : ComponentActivity() {

    private val volumeKeyController = VolumeKeyController()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as LuminaApplication).container

        setContent {
            val settings by container.settingsDataStore.settingsFlow
                .collectAsStateWithLifecycle(initialValue = ReaderSettings())
            val strings = remember(settings.appLanguage) {
                resolveStrings(settings.appLanguage)
            }

            CompositionLocalProvider(
                LocalVolumeKeyController provides volumeKeyController,
                LocalStrings provides strings
            ) {
                LuminaTheme(themeMode = settings.themeMode) {
                    LuminaNavHost(container = container)
                }
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val handler = volumeKeyController.onVolumeKey
        if (handler != null && (event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || event.keyCode == KeyEvent.KEYCODE_VOLUME_UP)) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                val handled = handler(event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)
                if (handled) return true
            } else if (event.action == KeyEvent.ACTION_UP) {
                // Konsumsi ACTION_UP juga bila handler aktif agar suara sistem tidak berubah
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }
}

@Composable
private fun LuminaNavHost(container: AppContainer) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = "library"
    ) {
        composable("library") {
            val libraryViewModel: LibraryViewModel = viewModel(
                factory = LibraryViewModel.factory(
                    repository = container.bookRepository,
                    settingsDataStore = container.settingsDataStore
                )
            )
            LibraryScreen(
                viewModel = libraryViewModel,
                onOpenBook = { bookId ->
                    navController.navigate("reader/$bookId")
                }
            )
        }

        composable(
            route = "reader/{bookId}",
            arguments = listOf(navArgument("bookId") { type = NavType.StringType })
        ) { backStackEntry ->
            val bookId = backStackEntry.arguments?.getString("bookId").orEmpty()
            val readerViewModel: ReaderViewModel = viewModel(
                key = "reader_$bookId",
                factory = ReaderViewModel.factory(
                    bookId = bookId,
                    repository = container.bookRepository,
                    settingsDataStore = container.settingsDataStore
                )
            )
            ReaderScreen(
                viewModel = readerViewModel,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
