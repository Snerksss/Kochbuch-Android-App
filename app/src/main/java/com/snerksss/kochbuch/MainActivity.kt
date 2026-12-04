package com.snerksss.kochbuch

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.snerksss.kochbuch.data.ApiClient
import com.snerksss.kochbuch.data.SessionStore
import com.snerksss.kochbuch.ui.AppState
import com.snerksss.kochbuch.ui.screens.AuthScreen
import com.snerksss.kochbuch.ui.screens.HouseholdScreen
import com.snerksss.kochbuch.ui.screens.ProfileScreen
import com.snerksss.kochbuch.ui.screens.RecipeDetailScreen
import com.snerksss.kochbuch.ui.screens.RecipeWizardScreen
import com.snerksss.kochbuch.ui.screens.RecipesScreen
import com.snerksss.kochbuch.ui.theme.KochbuchTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KochbuchApp()
        }
    }
}

@Composable
fun KochbuchApp() {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val appState = remember {
        val store = SessionStore(context)
        val api = ApiClient(context, store)
        AppState(api, scope)
    }

    KochbuchTheme(darkModePref = appState.darkModePref) {
        Surface(modifier = Modifier.fillMaxSize()) {
            when {
                appState.authLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                appState.user == null -> {
                    AuthScreen(appState = appState)
                }
                else -> {
                    val navController = rememberNavController()
                    NavHost(navController = navController, startDestination = "recipes") {
                        composable("recipes") {
                            RecipesScreen(
                                appState = appState,
                                onOpenRecipe = { id -> navController.navigate("recipe/$id") },
                                onNewRecipe = { navController.navigate("wizard") },
                                onOpenHousehold = { navController.navigate("household") },
                                onOpenProfile = { navController.navigate("profile") }
                            )
                        }
                        composable(
                            route = "recipe/{recipeId}",
                            arguments = listOf(navArgument("recipeId") { type = NavType.StringType })
                        ) { backStack ->
                            val id = backStack.arguments?.getString("recipeId") ?: return@composable
                            RecipeDetailScreen(
                                recipeId = id,
                                appState = appState,
                                onBack = { navController.popBackStack() },
                                onEdit = { editId -> navController.navigate("wizard/$editId") }
                            )
                        }
                        composable("wizard") {
                            RecipeWizardScreen(
                                editRecipeId = null,
                                appState = appState,
                                onBack = { navController.popBackStack() },
                                onPublished = { savedId ->
                                    navController.navigate("recipe/$savedId") {
                                        popUpTo("recipes")
                                    }
                                }
                            )
                        }
                        composable(
                            route = "wizard/{recipeId}",
                            arguments = listOf(navArgument("recipeId") { type = NavType.StringType })
                        ) { backStack ->
                            val id = backStack.arguments?.getString("recipeId")
                            RecipeWizardScreen(
                                editRecipeId = id,
                                appState = appState,
                                onBack = { navController.popBackStack() },
                                onPublished = { savedId ->
                                    navController.navigate("recipe/$savedId") {
                                        popUpTo("recipes")
                                    }
                                }
                            )
                        }
                        composable("household") {
                            HouseholdScreen(
                                appState = appState,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable("profile") {
                            ProfileScreen(
                                appState = appState,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
