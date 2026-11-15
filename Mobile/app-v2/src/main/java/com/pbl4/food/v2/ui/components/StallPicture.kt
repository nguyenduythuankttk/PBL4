package com.pbl4.food.v2.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.pbl4.food.v2.R

/** 3 tranh quán (asset-illus.png): xe đẩy, gánh hàng, bàn ghế nhựa. Thẻ quán Trang 8 xoay vòng như mockup. */
@DrawableRes
fun stallPictureRes(variant: Int): Int = when (Math.floorMod(variant, 3)) {
    0 -> R.drawable.illus_cart
    1 -> R.drawable.illus_carry_pole
    else -> R.drawable.illus_street_stall
}

/**
 * Tranh quán vẽ tay (asset-illus.png) ở thẻ quán Trang 8, tem quán Trang 16 và ảnh mặc định trong khung tem Trang 9
 * khi quán chưa có ảnh (spec 1.5). [variant] chọn 1 trong 3 tranh.
 */
@Composable
fun StallPicture(modifier: Modifier, variant: Int = 0) {
    Image(painterResource(stallPictureRes(variant)), contentDescription = null, contentScale = ContentScale.Fit, modifier = modifier)
}
