package com.vaultx.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vaultx.app.vault.VaultManager
import com.vaultx.app.vault.VaultState

private enum class Page { HOME, SETTINGS, CHANGE_CODE }

@Composable
fun VaultRoot(vault: VaultManager, activity: FragmentActivity) {
    val state by vault.state.collectAsStateWithLifecycle()
    AnimatedContent(
        targetState = state,
        transitionSpec = {
            (fadeIn(tween(450)) + scaleIn(tween(450), initialScale = 0.9f)) togetherWith fadeOut(tween(200))
        },
        label = "vault-state",
    ) { s ->
        when (s) {
            VaultState.NotSetUp -> SetupScreen(vault)
            VaultState.Locked -> LockScreen(vault, activity)
            VaultState.Unlocked -> UnlockedArea(vault, activity)
        }
    }
}

@Composable
private fun UnlockedArea(vault: VaultManager, activity: FragmentActivity) {
    var page by rememberSaveable { mutableStateOf(Page.HOME) }
    BackHandler {
        if (page == Page.HOME) {
            // Leaving the app locks the vault immediately.
            vault.lock()
            activity.finish()
        } else {
            page = if (page == Page.CHANGE_CODE) Page.SETTINGS else Page.HOME
        }
    }
    when (page) {
        Page.HOME -> HomeScreen(vault) { page = Page.SETTINGS }
        Page.SETTINGS -> SettingsScreen(vault, activity, onBack = { page = Page.HOME }, onChangeCode = { page = Page.CHANGE_CODE })
        Page.CHANGE_CODE -> ChangeCodeScreen(vault) { page = Page.SETTINGS }
    }
}
