package com.vaultx.app

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.vaultx.app.vault.VaultManager
import com.vaultx.app.vault.VaultPrefs

class VaultApp : Application() {
    lateinit var vault: VaultManager
        private set

    override fun onCreate() {
        super.onCreate()
        vault = VaultManager(VaultPrefs(this))
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) = vault.onAppBackground()
            override fun onStart(owner: LifecycleOwner) = vault.onAppForeground()
        })
    }
}
