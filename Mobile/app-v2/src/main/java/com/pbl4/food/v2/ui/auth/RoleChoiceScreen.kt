package com.pbl4.food.v2.ui.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pbl4.food.v2.R
import com.pbl4.food.v2.ui.components.BumpLogo
import com.pbl4.food.v2.ui.components.BumpScale
import com.pbl4.food.v2.ui.components.handBorder
import com.pbl4.food.v2.ui.components.scaled
import com.pbl4.food.v2.ui.i18n.stringResource
import com.pbl4.food.v2.ui.theme.BumpTheme

/**
 * Chọn vai trò (mockup bump-chu-quan-1.png màn 1): logo, câu dẫn, 2 thẻ lớn "Khách hàng" (tranh du khách illus_traveler)
 * và "Chủ quán" (tranh xe đẩy illus_cart); bấm cả thẻ là chọn, không có nút "Tiếp tục". Chủ quán vẫn dùng mọi tính năng
 * khách hàng. Hiện trước form Đăng ký email, và ngay sau khi đăng nhập Google tạo tài khoản mới (BumpAppRoot).
 */
@Composable
fun RoleChoiceScreen(
    onBack: () -> Unit,
    onPick: (seller: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    busy: Boolean = false,
    errorRes: Int? = null,
) {
    val c = BumpTheme.colors
    AuthScaffold(R.string.role_title, onBack, modifier) { w ->
        // 1 khối (logo, câu dẫn, 2 thẻ) để khung không dàn câu dẫn và thẻ ra 2 đầu màn
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(w * 0.055f), horizontalAlignment = Alignment.CenterHorizontally) {
            BumpLogo(w * 0.34f)
            Text(stringResource(R.string.role_intro), style = scaled(BumpScale.row() * 0.87f, FontWeight.Normal), color = c.ink, textAlign = TextAlign.Center)
            RoleCard(R.drawable.illus_traveler, w * 0.2f, w * 0.36f, R.string.role_customer, R.string.role_customer_desc, 201, w) { if (!busy) onPick(false) }
            RoleCard(R.drawable.illus_cart, w * 0.27f, w * 0.27f, R.string.role_seller, R.string.role_seller_desc, 202, w) { if (!busy) onPick(true) }
            ErrorLine(errorRes)
            if (busy) CircularProgressIndicator(color = c.turmeric)
        }
    }
}

@Composable
private fun RoleCard(illustration: Int, imageWidth: Dp, imageHeight: Dp, title: Int, description: Int, seed: Int, w: Dp, onClick: () -> Unit) {
    val c = BumpTheme.colors
    val shape = BumpTheme.shapes.card
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.paper)
            .clickable(role = Role.Button, onClick = onClick)
            .handBorder(c.ink, shape, seed = seed, width = 2.dp)
            .padding(horizontal = w * 0.04f, vertical = w * 0.035f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(w * 0.04f),
    ) {
        // tranh du khách vẽ trên khung gần vuông như illus_cart: cắt bớt 2 bên trống (Crop) để chừa chỗ cho chữ
        // ô tranh cùng bề ngang 0,27W ở 2 thẻ để chữ 2 thẻ thẳng hàng (mockup)
        Box(Modifier.width(w * 0.27f), contentAlignment = Alignment.Center) {
            Image(painterResource(illustration), contentDescription = null, modifier = Modifier.size(imageWidth, imageHeight), contentScale = ContentScale.Crop)
        }
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = scaled(BumpScale.section(), FontWeight.Bold), maxLines = 1, color = c.ink)
            Text(stringResource(description), style = scaled(BumpScale.row() * 0.78f, FontWeight.Normal), color = c.ink)
        }
    }
}

@Preview(name = "Chọn vai trò 360×800", widthDp = 360, heightDp = 800)
@Composable
private fun RoleChoicePreview() = BumpTheme { RoleChoiceScreen({}, {}) }
