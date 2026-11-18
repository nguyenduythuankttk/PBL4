package com.pbl4.food.v2

import android.app.Application
import android.content.res.Configuration
import com.pbl4.food.v2.data.AppGraph
import com.pbl4.food.v2.data.AppLanguage

/** Application của app-v2: khởi tạo đối tượng dùng chung (AppGraph) một lần khi app mở. */
class BumpApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppGraph.init(this)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        AppLanguage.refresh(this)
    }
}
