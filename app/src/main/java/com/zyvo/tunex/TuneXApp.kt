package com.zyvo.tunex

import android.app.Application
import com.zyvo.tunex.core.TuneXRuntime

class TuneXApp : Application() {
    override fun onCreate() {
        super.onCreate()
        TuneXRuntime.init(this)
    }
}
