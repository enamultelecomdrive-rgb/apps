package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.ui.AppNavigation
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.BanglaStrings
import com.example.ui.i18n.EnglishStrings
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.LocalToggleLanguage
import com.example.ui.theme.AppColorPalette
import com.example.ui.theme.AppThemeController
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.DokanHisabTheme
import com.example.ui.theme.LocalAppThemeController

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var appLanguage by remember { mutableStateOf(AppLanguage.load(this)) }
            var colorPalette by remember { mutableStateOf(AppColorPalette.load(this)) }
            var themeMode by remember { mutableStateOf(AppThemeMode.load(this)) }

            val strings = if (appLanguage == AppLanguage.BANGLA) BanglaStrings else EnglishStrings
            val toggleLanguage: () -> Unit = {
                val next = appLanguage.toggle()
                appLanguage = next
                AppLanguage.save(this, next)
            }
            val themeController = remember(colorPalette, themeMode) {
                AppThemeController(
                    palette = colorPalette,
                    mode = themeMode,
                    setPalette = { next ->
                        colorPalette = next
                        AppColorPalette.save(this, next)
                    },
                    setMode = { next ->
                        themeMode = next
                        AppThemeMode.save(this, next)
                    },
                )
            }

            CompositionLocalProvider(
                LocalAppStrings provides strings,
                LocalToggleLanguage provides toggleLanguage,
                LocalAppThemeController provides themeController,
            ) {
                DokanHisabTheme(
                    palette = colorPalette,
                    themeMode = themeMode,
                ) {
                    AppNavigation()
                }
            }
        }
    }
}
