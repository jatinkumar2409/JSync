package com.example.jsync

import android.app.Application
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import com.example.jsync.core.helpers.RemoteConfigManager
import com.example.jsync.koin.dataModule
import com.example.jsync.koin.domainModule
import com.example.jsync.koin.helperModule
import com.example.jsync.koin.presentationModule
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.workmanager.koin.workManagerFactory
import org.koin.core.context.startKoin

class JSyncApp : Application() {
    companion object {
        val isAppForeground: Boolean
            get() = try {
                ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            } catch (_: Exception) {
                false
            }
    }

    override fun onCreate() {
        super.onCreate()
        val koinApp = startKoin {
            androidContext(this@JSyncApp)
            workManagerFactory()
            modules(dataModule, helperModule, domainModule, presentationModule)
        }
        koinApp.koin.get<RemoteConfigManager>().initialize()
    }
}
