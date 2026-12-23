package com.memento.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.rememberNavController
import com.memento.app.navigation.MementoNavHost
import com.memento.data.AppDataContainer
import com.memento.core.designsystem.component.CompanionArt

/**
 * Root composable: applies the product theme, creates the local data container once per
 * composition and hosts the navigation graph. No cloud client or DI framework is involved.
 */
@Composable
fun MementoApp() {
    val context = LocalContext.current
    val dataContainer = remember(context.applicationContext) {
        AppDataContainer(context.applicationContext)
    }
    CompanionArt {
        ThemeHost {
            MementoNavHost(
                navController = rememberNavController(),
                dataContainer = dataContainer,
            )
        }
    }
}
