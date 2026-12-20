package com.example.stonechat_ai.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.example.stonechat_ai.ui.chat.ChatRoute
import com.example.stonechat_ai.ui.settings.ProviderModelsRoute
import com.example.stonechat_ai.ui.settings.ProvidersRoute
import com.example.stonechat_ai.ui.settings.SettingsScreen
import com.example.stonechat_ai.ui.settings.WebToolsRoute

@Composable
fun StonechatNavHost(navController: NavHostController) {
    NavHost(navController = navController, startDestination = ChatDestination()) {
        composable<ChatDestination> {
            ChatRoute(
                onOpenConversation = { id ->
                    navController.navigate(ChatDestination(id)) {
                        popUpTo<ChatDestination> { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onOpenSettings = { navController.navigate(SettingsDestination) },
                onOpenProviders = { navController.navigate(ProvidersDestination) },
            )
        }
        composable<SettingsDestination> {
            SettingsScreen(
                onBack = navController::popBackStack,
                onProviders = { navController.navigate(ProvidersDestination) },
                onWebTools = { navController.navigate(WebToolsDestination) },
            )
        }
        composable<ProvidersDestination> {
            ProvidersRoute(
                onBack = navController::popBackStack,
                onOpenModels = { providerId -> navController.navigate(ProviderModelsDestination(providerId)) },
            )
        }
        composable<ProviderModelsDestination> {
            ProviderModelsRoute(onBack = navController::popBackStack)
        }
        composable<WebToolsDestination> {
            WebToolsRoute(onBack = navController::popBackStack)
        }
    }
}
