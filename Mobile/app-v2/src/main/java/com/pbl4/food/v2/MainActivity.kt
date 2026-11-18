package com.pbl4.food.v2

import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.pbl4.food.v2.data.AppGraph
import com.pbl4.food.v2.data.AppLanguage
import com.pbl4.food.v2.data.ErrorMessages
import com.pbl4.food.v2.ui.app.BumpAppRoot
import com.pbl4.food.v2.ui.theme.BumpTheme
import com.pbl4.food.v2.ui.i18n.TranslationProvider
import com.pbl4.food.v2.ui.i18n.localizedToast
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Vẽ tràn dưới thanh hệ thống. Màu icon thanh hệ thống do từng màn đặt (SystemBarIcons):
        // màn có header 3 khối / nền chàm dùng icon sáng, màn đăng nhập nền kem dùng icon tối.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            BumpTheme { TranslationProvider { BumpAppRoot() } }
        }
        if (savedInstanceState == null) handleOAuth(intent)
    }

    override fun onResume() {
        super.onResume()
        AppLanguage.refresh(this)
        AppGraph.translations.retry()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        AppLanguage.refresh(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleOAuth(intent)
    }

    /** `pbl4food://oauth?code=…` (hoặc `?error=…`) do server chuyển về sau khi đăng nhập Google trong trình duyệt. */
    private fun handleOAuth(intent: Intent?) {
        val uri = intent?.data?.takeIf { it.scheme == "pbl4food" && it.host == "oauth" } ?: return
        val code = uri.getQueryParameter("code")
        if (code == null) {
            // access_denied = người dùng tự huỷ ở trang Google: không báo lỗi
            if (uri.getQueryParameter("error") != "access_denied") localizedToast(this, R.string.error_server, long = true)
            return
        }
        lifecycleScope.launch {
            runCatching { AppGraph.auth.finishOAuth(code) }
                .onFailure { localizedToast(this@MainActivity, ErrorMessages.of(it), long = true) }
        }
    }
}
