@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.recur.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Toll
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.Toll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.recur.data.CreditPool
import com.example.recur.domain.UiState

enum class HomeTab(val label: String, val icon: ImageVector, val selectedIcon: ImageVector) {
    Overview("Overview", Icons.Outlined.DonutLarge, Icons.Rounded.DonutLarge),
    Subscriptions("Subscriptions", Icons.Outlined.Autorenew, Icons.Rounded.Autorenew),
    Credits("Credits", Icons.Outlined.Toll, Icons.Rounded.Toll),
}

@Composable
fun HomeScreen(
    state: UiState,
    snackbar: SnackbarHostState,
    newId: () -> Long,
    onOpenSub: (id: Long, source: String) -> Unit,
    onAddSub: () -> Unit,
    onDeleteSub: (Long) -> Unit,
    onSettings: () -> Unit,
    onLoadSample: () -> Unit,
    onSavePool: (CreditPool) -> Unit,
    onDeletePool: (Long) -> Unit,
    onSetRemaining: (Long, Double) -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(HomeTab.Overview) }
    // null = closed, -1 = new pool, otherwise the id being edited.
    var poolEditor by rememberSaveable { mutableStateOf<Long?>(null) }
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text(if (tab == HomeTab.Overview) "Recur" else tab.label, fontWeight = FontWeight.SemiBold) },
                actions = { IconButton(onClick = onSettings) { Icon(Icons.Outlined.Settings, contentDescription = "Settings") } },
                scrollBehavior = scroll,
            )
        },
        bottomBar = {
            NavigationBar {
                HomeTab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Icon(if (tab == t) t.selectedIcon else t.icon, contentDescription = null) },
                        label = { Text(t.label) },
                        modifier = Modifier.testTag("tab_${t.name}"),
                    )
                }
            }
        },
        floatingActionButton = {
            val showFab = state.loaded && (state.data.subscriptions.isNotEmpty() || state.data.pools.isNotEmpty() || tab != HomeTab.Overview)
            if (showFab) {
                if (tab == HomeTab.Credits) {
                    if (state.pools.isNotEmpty()) {
                        ExtendedFloatingActionButton(
                            onClick = { poolEditor = -1L },
                            icon = { Icon(Icons.Rounded.Add, contentDescription = "Add credits") },
                            text = { Text("Add credits", Modifier.clearAndSetSemantics {}) },
                            modifier = Modifier.testTag("fab_credits"),
                        )
                    }
                } else if (tab == HomeTab.Overview || state.rows.isNotEmpty()) {
                    ExtendedFloatingActionButton(
                        onClick = onAddSub,
                        icon = { Icon(Icons.Rounded.Add, contentDescription = "Add subscription") },
                        text = { Text("Add", Modifier.clearAndSetSemantics {}) },
                        modifier = Modifier.sharedContainer("fab-add", RoundedCornerShape(16.dp)).testTag("fab_add"),
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        AnimatedContent(
            targetState = tab,
            transitionSpec = {
                (fadeIn(tween(220, delayMillis = 70)) + scaleIn(tween(220, delayMillis = 70), initialScale = 0.97f)) togetherWith
                    fadeOut(tween(90))
            },
            label = "tabs",
        ) { t ->
            when (t) {
                HomeTab.Overview -> OverviewTab(
                    state, padding,
                    onOpenSub = { onOpenSub(it, "up-") },
                    onAddSub = onAddSub,
                    onLoadSample = onLoadSample,
                    onOpenCredits = { tab = HomeTab.Credits },
                )
                HomeTab.Subscriptions -> SubscriptionsTab(
                    state, padding,
                    onOpenSub = { onOpenSub(it, "") },
                    onDelete = onDeleteSub,
                    onAddSub = onAddSub,
                )
                HomeTab.Credits -> CreditsTab(
                    state, padding,
                    onAdd = { poolEditor = -1L },
                    onEdit = { poolEditor = it },
                    onSetRemaining = onSetRemaining,
                )
            }
        }
    }

    poolEditor?.let { id ->
        PoolEditorSheet(
            existing = state.data.pools.find { it.id == id },
            newId = newId,
            onDismiss = { poolEditor = null },
            onSave = { onSavePool(it); poolEditor = null },
            onDelete = { onDeletePool(it); poolEditor = null },
        )
    }
}

