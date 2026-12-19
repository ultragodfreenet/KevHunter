package com.example

import android.app.Application
import com.example.data.local.LocalDatabase
import com.example.data.local.SecureConfigStore
import com.example.data.local.SettingsStore
import com.example.network.NetworkInfoProvider

class KevHunterApp : Application() {
    lateinit var localDb: LocalDatabase
        private set
    lateinit var secureConfigStore: SecureConfigStore
        private set
    lateinit var settingsStore: SettingsStore
        private set
    lateinit var networkInfoProvider: NetworkInfoProvider
        private set

    override fun onCreate() {
        super.onCreate()
        localDb = LocalDatabase.getInstance(this)
        secureConfigStore = SecureConfigStore(this)
        settingsStore = SettingsStore(this)
        networkInfoProvider = NetworkInfoProvider(this)
    }
}
