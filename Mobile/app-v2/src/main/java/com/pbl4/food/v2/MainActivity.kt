package com.pbl4.food.v2

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.pbl4.food.v2.ui.showcase.ThemeShowcase
import com.pbl4.food.v2.ui.theme.BumpTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Vẽ tràn dưới thanh trạng thái; icon thanh trạng thái màu tối vì nền app luôn sáng (kem),
        // không theo chế độ tối của máy. Các màn có nền chàm sẽ chỉnh lại khi làm.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            BumpTheme {
                // Giai đoạn 1: chỉ có màn xem thử theme. Giai đoạn 1B thay bằng Trang 5 Kết quả.
                ThemeShowcase()
            }
        }
    }
}
