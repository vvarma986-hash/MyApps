package com.shreejewellers.app

import android.app.Application
import com.shreejewellers.app.security.SecurityManager

class ShreeJewellersApp : Application() {
    override fun onCreate() {
        super.onCreate()
        SecurityManager.initialize(this)
    }
}
