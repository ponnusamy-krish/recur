@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.example.recur

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.recur.ui.HomeScreen
import com.example.recur.ui.LocalNavScope
import com.example.recur.ui.LocalSharedScope
import com.example.recur.ui.RecurTheme
import com.example.recur.ui.SettingsScreen
import com.example.recur.ui.SubscriptionDetailScreen
import com.example.recur.ui.SubscriptionEditorScreen
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable object HomeRoute
@Serializable data class DetailRoute(val id: Long, val source: String = "")
@Serializable data class EditorRoute(val id: Long = -1L)
@Serializable object SettingsRoute

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { RecurTheme { RecurNavigation() } }
    }
}

@Composable
fun RecurNavigation(vm: AppViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LifecycleResumeEffect(Unit) {
        vm.refreshToday()
        onPauseOrDispose { }
    }

    fun withUndo(message: String, undo: () -> Unit) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val r = snackbar.showSnackbar(message, actionLabel = "Undo", duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) undo()
        }
    }

    fun deleteSub(id: Long) {
        vm.deleteSubscription(id)?.let { removed -> withUndo("${removed.name} deleted") { vm.restoreSubscription(removed) } }
    }

    SharedTransitionLayout {
        CompositionLocalProvider(LocalSharedScope provides this) {
            NavHost(
                navController = nav,
                startDestination = HomeRoute,
                enterTransition = { fadeIn(tween(300)) },
                exitTransition = { fadeOut(tween(250)) },
                popEnterTransition = { fadeIn(tween(300)) },
                popExitTransition = { fadeOut(tween(250)) },
            ) {
                composable<HomeRoute> {
                    CompositionLocalProvider(LocalNavScope provides this) {
                        HomeScreen(
                            state = state,
                            snackbar = snackbar,
                            newId = vm::newId,
                            onOpenSub = dropUnlessResumedArgs { id, source -> nav.navigate(DetailRoute(id, source)) },
                            onAddSub = dropUnlessResumed { nav.navigate(EditorRoute()) },
                            onDeleteSub = ::deleteSub,
                            onSettings = dropUnlessResumed { nav.navigate(SettingsRoute) },
                            onLoadSample = vm::loadSample,
                            onSavePool = vm::savePool,
                            onDeletePool = { id -> vm.deletePool(id)?.let { p -> withUndo("${p.name} deleted") { vm.restorePool(p) } } },
                            onSetRemaining = vm::setRemaining,
                        )
                    }
                }
                composable<DetailRoute> { entry ->
                    val route = entry.toRoute<DetailRoute>()
                    CompositionLocalProvider(LocalNavScope provides this) {
                        SubscriptionDetailScreen(
                            row = state.rows.find { it.sub.id == route.id },
                            source = route.source,
                            mainCurrency = state.data.settings.mainCurrency,
                            today = state.today,
                            onBack = dropUnlessResumed { nav.popBackStack() },
                            onEdit = dropUnlessResumed { nav.navigate(EditorRoute(route.id)) },
                            onToggleCancel = {
                                val active = state.rows.find { it.sub.id == route.id }?.active ?: true
                                vm.setCancelled(route.id, active)
                            },
                            onDelete = dropUnlessResumed {
                                nav.popBackStack()
                                deleteSub(route.id)
                            },
                        )
                    }
                }
                composable<EditorRoute> { entry ->
                    val route = entry.toRoute<EditorRoute>()
                    CompositionLocalProvider(LocalNavScope provides this) {
                        if (state.loaded) {
                            SubscriptionEditorScreen(
                                existing = state.data.subscriptions.find { it.id == route.id },
                                defaultCurrency = state.data.settings.mainCurrency,
                                newId = vm::newId,
                                onSave = { sub ->
                                    vm.saveSubscription(sub)
                                    nav.popBackStack()
                                },
                                onClose = dropUnlessResumed { nav.popBackStack() },
                            )
                        }
                    }
                }
                composable<SettingsRoute> {
                    CompositionLocalProvider(LocalNavScope provides this) {
                        SettingsScreen(
                            settings = state.data.settings,
                            onBack = dropUnlessResumed { nav.popBackStack() },
                            onChange = vm::updateSettings,
                            onLoadSample = vm::loadSample,
                            onClearAll = vm::clearAll,
                        )
                    }
                }
            }
        }
    }
}

/** Like dropUnlessResumed, for callbacks with arguments: ignores taps while a transition is running. */
@Composable
private fun <A, B> dropUnlessResumedArgs(block: (A, B) -> Unit): (A, B) -> Unit {
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    return remember(owner, block) {
        { a, b -> if (owner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) block(a, b) }
    }
}
