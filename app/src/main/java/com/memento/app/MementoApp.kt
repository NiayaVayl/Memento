package com.memento.app

import androidx.compose.runtime.Composable
import androidx.navigation.compose.rememberNavController
import com.memento.app.navigation.MementoNavHost
import com.memento.core.designsystem.theme.MementoTheme

/**
 * Root composable: applies the product theme and hosts the navigation graph.
 */
@Composable
fun MementoApp() {
    MementoTheme {
        MementoNavHost(navController = rememberNavController())
    }
}
