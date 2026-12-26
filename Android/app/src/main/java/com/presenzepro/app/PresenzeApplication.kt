package com.presenzepro.app

import android.app.Application
import com.presenzepro.app.services.NotificationService

class PresenzeApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationService.ensureChannel(this)
    }
}
