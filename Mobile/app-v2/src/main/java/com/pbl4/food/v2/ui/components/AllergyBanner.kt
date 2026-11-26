package com.pbl4.food.v2.ui.components

import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.pbl4.food.v2.ui.i18n.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.pbl4.food.v2.R
import com.pbl4.food.v2.ui.theme.BumpTheme

/**
 * Cảnh báo dị ứng (spec 1.5): nền đỏ gạch, icon chấm than, chữ kem.
 * Luôn giữ chữ, không rút thành icon. Danh sách dài thì xuống dòng, không cắt.
 */
@Composable
fun AllergyBanner(allergens: List<String>, modifier: Modifier = Modifier) {
    val c = BumpTheme.colors
    val shape = BumpTheme.shapes.button
    // Rỗng = chưa có thông tin dị ứng: vẫn hiện dải (spec 1.15), không để khách hiểu nhầm là "không có chất gây dị ứng".
    // Tên chất dị ứng KHÔNG dịch máy (hợp đồng đa ngôn ngữ, an toàn cho khách): đã lấy theo mã từ values-<lang> (allergenNames).
    val text = if (allergens.isEmpty()) stringResource(R.string.detail_allergy_unknown)
    else stringResource(R.string.detail_allergy, allergens.joinToString(stringResource(R.string.list_separator)))
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp) // mockup: dải mỏng, không viền đen
            .background(c.brick, shape)
            .paperGrain(c.ink, seed = 81)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ColorIcon(BumpIcons.Warning, 26.dp, fill = c.paper, stroke = c.brick)
        Text(text, style = BumpTheme.typography.heading, color = c.contentOn(c.brick))
    }
}

@Preview(widthDp = 360, showBackground = true, backgroundColor = 0xFFF3EEE0)
@Composable
private fun AllergyBannerPreview() {
    BumpTheme { AllergyBanner(listOf("mắm ruốc", "hải sản"), Modifier.padding(16.dp)) }
}
