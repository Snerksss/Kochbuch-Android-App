package com.snerksss.kochbuch

import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.os.Bundle
import android.os.VibrationEffect
import android.os.VibratorManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.snerksss.kochbuch.ui.KochbuchViewModel
import com.snerksss.kochbuch.ui.components.AnimatedStartupSplash
import com.snerksss.kochbuch.ui.screens.AuthScreen
import com.snerksss.kochbuch.ui.screens.HouseholdScreen
import com.snerksss.kochbuch.ui.screens.ProfileScreen
import com.snerksss.kochbuch.ui.screens.RecipeDetailScreen
import com.snerksss.kochbuch.ui.screens.RecipeWizardScreen
import com.snerksss.kochbuch.ui.screens.RecipesScreen
import com.snerksss.kochbuch.ui.screens.SharedRecipeScreen
import com.snerksss.kochbuch.ui.screens.ShoppingListScreen
import com.snerksss.kochbuch.ui.theme.KochbuchTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

private fun extractShareToken(intent: Intent?): String? {
    val uri = intent?.data ?: return null
    val segments = uri.pathSegments ?: return null
    val shareIdx = segments.indexOf("share")
    return if (shareIdx >= 0 && shareIdx + 1 < segments.size) {
        segments[shareIdx + 1].takeIf { it.isNotBlank() }
    } else {
        null
    }
}

class MainActivity : ComponentActivity() {
    private var incomingShareToken by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        incomingShareToken = extractShareToken(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            KochbuchApp(
                sharedToken = incomingShareToken,
                onClearSharedToken = { incomingShareToken = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractShareToken(intent)?.let { incomingShareToken = it }
    }
}

private data class BottomTab(
    val label: String,
    val icon: ImageVector
)

private val bottomTabs = listOf(
    BottomTab("Rezepte", Icons.Rounded.RestaurantMenu),
    BottomTab("Einkauf", Icons.Rounded.ShoppingCart),
    BottomTab("Haushalt", Icons.Rounded.Groups),
    BottomTab("Profil", Icons.Rounded.Person)
)

@Composable
private fun KochbuchBottomBar(
    selectedIndex: Int,
    shoppingUncheckedCount: Int,
    onSelectTab: (Int) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                bottomTabs.forEachIndexed { idx, tab ->
                    val selected = selectedIndex == idx
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectTab(idx) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)) {
                                val iconTint = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                if (idx == 1 && shoppingUncheckedCount > 0) {
                                    BadgedBox(
                                        badge = {
                                            Badge {
                                                Text(
                                                    if (shoppingUncheckedCount > 99) "99+" else "$shoppingUncheckedCount",
                                                    fontSize = 9.sp
                                                )
                                            }
                                        }
                                    ) {
                                        Icon(
                                            tab.icon,
                                            contentDescription = tab.label,
                                            tint = iconTint,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                } else {
                                    Icon(
                                        tab.icon,
                                        contentDescription = tab.label,
                                        tint = iconTint,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = tab.label,
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            maxLines = 1,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun KochbuchApp(
    sharedToken: String? = null,
    onClearSharedToken: () -> Unit = {}
) {
    val context = LocalContext.current
    val viewModel: KochbuchViewModel = viewModel()
    val appState = viewModel.appState

    var splashMotionSettled by rememberSaveable { mutableStateOf(false) }
    var splashDone by rememberSaveable { mutableStateOf(false) }
    val showSplash = sharedToken == null && !splashDone
    val mountMainContent = sharedToken != null || splashMotionSettled

    val finishedTimer = appState.timerManager.justFinished
    LaunchedEffect(finishedTimer?.id) {
        if (finishedTimer != null) {
            try {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(
                    VibrationEffect.createWaveform(longArrayOf(0, 350, 180, 350, 180, 500), -1)
                )
            } catch (_: Exception) {
            }
            try {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val ringtone = RingtoneManager.getRingtone(context, uri)
                ringtone?.play()
                delay(3500)
                if (ringtone?.isPlaying == true) {
                    ringtone.stop()
                }
            } catch (_: Exception) {
            }
        }
    }

    LaunchedEffect(splashMotionSettled, appState.authLoading, sharedToken) {
        if (sharedToken != null) {
            splashDone = true
        } else if (splashMotionSettled && !appState.authLoading && !splashDone) {
            // Let the newly mounted NavHost/screen complete initial layout behind the resting splash
            withFrameNanos { }
            withFrameNanos { }
            delay(120)
            splashDone = true
        }
    }

    KochbuchTheme(
        darkModePref = appState.darkModePref,
        forceLightSystemBarIcons = showSplash
    ) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (mountMainContent) {
                    when {
                        sharedToken != null -> {
                            SharedRecipeScreen(
                                token = sharedToken,
                                api = appState.api,
                                onClose = onClearSharedToken
                            )
                        }
                        appState.authLoading -> {
                            if (!showSplash) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator()
                                }
                            } else {
                                Box(modifier = Modifier.fillMaxSize())
                            }
                        }
                        appState.user == null -> {
                            AuthScreen(appState = appState)
                        }
                        else -> {
                            val navController = rememberNavController()

                            NavHost(navController = navController, startDestination = "main") {
                                composable("main") {
                                    val pagerState = rememberPagerState(initialPage = 0, pageCount = { bottomTabs.size })
                                    val pagerScope = rememberCoroutineScope()
                                    var pendingTab by remember { mutableStateOf<Int?>(null) }

                                    val navigateToTab: (Int) -> Unit = { idx ->
                                        if (idx != pagerState.currentPage) {
                                            pendingTab = idx
                                            val distance = abs(idx - pagerState.currentPage)
                                            pagerScope.launch {
                                                try {
                                                    if (distance == 1) {
                                                        pagerState.animateScrollToPage(
                                                            page = idx,
                                                            animationSpec = tween(
                                                                durationMillis = 220,
                                                                easing = FastOutSlowInEasing
                                                            )
                                                        )
                                                    } else {
                                                        pagerState.scrollToPage(idx)
                                                    }
                                                } finally {
                                                    pendingTab = null
                                                }
                                            }
                                        }
                                    }

                                    BackHandler(enabled = pagerState.currentPage != 0) {
                                        navigateToTab(0)
                                    }

                                    val navigateToHousehold: () -> Unit = {
                                        navigateToTab(2)
                                    }

                                    Column(modifier = Modifier.fillMaxSize()) {
                                        HorizontalPager(
                                            state = pagerState,
                                            beyondViewportPageCount = bottomTabs.size - 1,
                                            key = { it },
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxWidth()
                                        ) { page ->
                                            when (page) {
                                                0 -> RecipesScreen(
                                                    appState = appState,
                                                    onOpenRecipe = { id -> navController.navigate("recipe/$id") },
                                                    onNewRecipe = { navController.navigate("wizard") },
                                                    onOpenHousehold = navigateToHousehold
                                                )
                                                1 -> ShoppingListScreen(
                                                    appState = appState,
                                                    onOpenHousehold = navigateToHousehold
                                                )
                                                2 -> HouseholdScreen(appState = appState)
                                                3 -> ProfileScreen(appState = appState)
                                            }
                                        }

                                        if (appState.isOffline) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 14.dp, vertical = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Icon(
                                                            Icons.Rounded.CloudOff,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Spacer(Modifier.width(8.dp))
                                                        Text(
                                                            text = "Offline – gespeicherte Daten",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                            maxLines = 1
                                                        )
                                                    }
                                                    TextButton(onClick = { appState.retryConnection() }) {
                                                        Text("Neu laden", style = MaterialTheme.typography.labelSmall)
                                                    }
                                                }
                                            }
                                        }

                                        KochbuchBottomBar(
                                            selectedIndex = pendingTab ?: pagerState.currentPage,
                                            shoppingUncheckedCount = appState.shoppingUncheckedCount,
                                            onSelectTab = navigateToTab
                                        )
                                    }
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
                                                popUpTo("main")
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
                                                popUpTo("main")
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Box(modifier = Modifier.fillMaxSize())
                }

                if (finishedTimer != null && !showSplash) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        tonalElevation = 6.dp,
                        shadowElevation = 6.dp,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    Icons.Rounded.Alarm,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Timer abgelaufen!",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = finishedTimer.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            IconButton(onClick = { appState.timerManager.acknowledgeFinished() }) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Schließen",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = showSplash,
                    enter = EnterTransition.None,
                    exit = fadeOut(tween(260))
                ) {
                    AnimatedStartupSplash(
                        waitingForAuth = appState.authLoading && splashMotionSettled,
                        onMotionSettled = { splashMotionSettled = true }
                    )
                }
            }
        }
    }
}
