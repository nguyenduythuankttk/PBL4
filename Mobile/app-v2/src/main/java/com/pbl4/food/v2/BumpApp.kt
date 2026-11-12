package com.pbl4.food.v2

import android.app.Application
import com.pbl4.food.v2.data.AppGraph

/** Application của app-v2: khởi tạo đối tượng dùng chung (AppGraph) một lần khi app mở. */
class BumpApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppGraph.init(this)
    }
}
