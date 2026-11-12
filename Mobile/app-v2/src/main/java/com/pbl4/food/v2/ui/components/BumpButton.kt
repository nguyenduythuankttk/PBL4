package com.pbl4.food.v2.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.pbl4.food.v2.R
import com.pbl4.food.v2.ui.theme.BumpTheme

/**
 * Nút chính (spec 1.5): nền vàng nghệ, chữ đen mực 18sp đậm, cao 52dp, bo 14dp, viền tay. Tối đa 2 từ.
 * [icon] tùy chọn, đặt trước chữ (vd ghim ở nút "Tìm quán" Trang 6); icon chỉ minh họa, trình đọc màn hình đọc chữ.
 */
@Composable
fun BumpButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    seed: Int = 31,
) {
    val c = BumpTheme.colors
    val shape = BumpTheme.shapes.button
    Row(
        modifier
            .height(52.dp)
            .clip(shape)
            .background(c.turmeric)
            .paperGrain(c.ink, seed = seed)
            .clickable(role = Role.Button, onClick = onClick)
            .handBorder(c.ink, shape, seed = seed)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = c.contentOn(c.turmeric), modifier = Modifier.size(22.dp))
        Text(
            text,
            style = BumpTheme.typography.heading,
            color = c.contentOn(c.turmeric),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Nút phụ (spec 1.5): nền kem, viền đen mực, icon 24dp, không chữ.
 * Mặc định tròn 52dp. [shape] khác hình tròn (vd nút ghim cạnh "Chi tiết", spec 1.14): cao 52dp bằng nút chính,
 * bề ngang do [modifier] quyết định (tối thiểu 52dp).
 */
@Composable
fun BumpIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    seed: Int = 32,
) {
    val c = BumpTheme.colors
    Box(
        modifier
            .then(if (shape == CircleShape) Modifier.size(52.dp) else Modifier.height(52.dp).widthIn(min = 52.dp))
            .clip(shape)
            .background(c.paper)
            .clickable(role = Role.Button, onClick = onClick)
            .handBorder(c.ink, shape, seed = seed),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = c.ink, modifier = Modifier.size(24.dp))
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF3EEE0)
@Composable
private fun BumpButtonPreview() {
    BumpTheme {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BumpButton(stringResource(R.string.result_details), {}, Modifier.weight(1f, fill = false))
            BumpIconButton(Icons.Filled.LocationOn, stringResource(R.string.cd_show_stores), {})
        }
    }
}
