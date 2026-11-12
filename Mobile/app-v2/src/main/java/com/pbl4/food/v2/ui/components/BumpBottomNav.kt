package com.pbl4.food.v2.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.pbl4.food.v2.R
import com.pbl4.food.v2.ui.theme.BumpTheme

/** 5 tab chính, đúng thứ tự spec 1.5: nhà, la bàn, chat, chuông, người. */
enum class BumpTab(val icon: ImageVector, val label: Int) {
    Home(Icons.Filled.Home, R.string.cd_nav_home),
    Explore(BumpIcons.Compass, R.string.cd_nav_explore),
    Chat(BumpIcons.Chat, R.string.cd_nav_chat),
    Notifications(Icons.Filled.Notifications, R.string.cd_nav_notifications),
    Profile(Icons.Filled.Person, R.string.cd_nav_profile),
}

/**
 * Thanh điều hướng: nền chàm, cao 64dp (cộng thêm phần thanh điều hướng hệ thống), đúng 5 icon 28dp,
 * không nhãn chữ. Chỉ icon đang chọn tô vàng tươi, còn lại màu kem (spec 1.5).
 */
@Composable
fun BumpBottomNav(selected: BumpTab, onSelect: (BumpTab) -> Unit, modifier: Modifier = Modifier) {
    val c = BumpTheme.colors
    Box(
        modifier
            .fillMaxWidth()
            .background(c.indigo)
            .paperGrain(c.paper, alpha = 0.06f, seed = 21),
    ) {
        Row(
            Modifier
                .navigationBarsPadding()
                .fillMaxWidth()
                .height(64.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BumpTab.entries.forEach { tab ->
                val isSelected = tab == selected
                Box(
                    Modifier
                        .size(56.dp)
                        .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(tab) }),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        tab.icon,
                        contentDescription = stringResource(tab.label),
                        tint = if (isSelected) c.sun else c.paper,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun BumpBottomNavPreview() {
    BumpTheme { BumpBottomNav(selected = BumpTab.Home, onSelect = {}) }
}
