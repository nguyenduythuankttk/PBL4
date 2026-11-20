package com.pbl4.food.v2.ui.community

import com.pbl4.food.v2.ui.i18n.translatedText
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import com.pbl4.food.v2.ui.i18n.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pbl4.food.v2.R
import com.pbl4.food.v2.ui.components.BumpButton
import com.pbl4.food.v2.ui.components.BumpHeader
import com.pbl4.food.v2.ui.components.BumpIcons
import com.pbl4.food.v2.ui.components.BumpScale
import com.pbl4.food.v2.ui.components.ColorIcon
import com.pbl4.food.v2.ui.components.FoodSticker
import com.pbl4.food.v2.ui.components.HeaderAction
import com.pbl4.food.v2.ui.components.StampFrame
import com.pbl4.food.v2.ui.components.handBorder
import com.pbl4.food.v2.ui.components.paperGrain
import com.pbl4.food.v2.ui.components.scaled
import com.pbl4.food.v2.ui.theme.BumpTheme

/**
 * Viết bài (bút chì Trang 12, mockup bump-man-thieu-1.png màn phải): màn phụ, header ← "Viết bài"; ảnh vừa chọn trong
 * khung tem ngang; ô chữ nhiều dòng "Viết cảm nhận…"; hàng "Món:" (sticker + tên) và "Quán:" (ghim + tên); nút "Đăng".
 * [photo] null = chưa có ảnh -> hiện sticker [foodLabel] trong tem.
 * API đăng bài hiện chỉ nhận ảnh + chú thích (Cần backend: gắn món / quán) -> app thật truyền [foodName] = null,
 * [storeName] = null và 2 hàng đó ẩn.
 * Khung tem: tem VÀNG NGANG như mockup (frame_stamp_v xoay 90°, StampFrame chọn theo màu turmeric + horizontal).
 */
@Composable
fun CreatePostScreen(
    photo: ImageBitmap?,
    posting: Boolean,
    onBack: () -> Unit,
    onPost: (String) -> Unit,
    modifier: Modifier = Modifier,
    foodName: String? = null,
    foodLabel: String? = null,
    storeName: String? = null,
    initialCaption: String = "",
) {
    val c = BumpTheme.colors
    var caption by rememberSaveable { mutableStateOf(initialCaption) }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val w = maxWidth
        val side = w * 0.06f
        Scaffold(
            containerColor = c.paper,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                BumpHeader(
                    title = stringResource(R.string.community_write_title),
                    start = HeaderAction(BumpIcons.Back, stringResource(R.string.cd_back), onBack),
                )
            },
        ) { inner ->
            BoxWithConstraints(Modifier.padding(inner).fillMaxSize().paperGrain(c.ink, seed = 321).navigationBarsPadding().imePadding()) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .fillMaxWidth()
                    .heightIn(min = maxHeight)
                    .padding(horizontal = side, vertical = w * 0.04f),
                verticalArrangement = Arrangement.spacedBy(w * 0.04f),
            ) {
                // tem ngang rộng 0,88W như mockup
                StampFrame(c.turmeric, Modifier.fillMaxWidth(), tilt = 0f, horizontal = true) {
                    if (photo != null) Image(photo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else Box(Modifier.fillMaxSize().background(c.turmeric), contentAlignment = Alignment.Center) {
                        FoodSticker("", size = w * 0.5f, food = foodLabel ?: "bun_bo_hue")
                    }
                }
                CaptionField(caption, { caption = it }, w)
                if (foodName != null) InfoRow(R.string.community_write_food, translatedText(foodName), w) { FoodSticker("", size = w * 0.18f, food = foodLabel) }
                if (foodName != null && storeName != null) Box(Modifier.fillMaxWidth().height(1.5.dp).background(c.ink.copy(alpha = 0.35f)))
                if (storeName != null) InfoRow(R.string.community_write_store, storeName, w) { ColorIcon(BumpIcons.Pin, w * 0.1f, fill = c.brick) }
                Spacer(Modifier.weight(1f))
                if (posting) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = c.turmeric) }
                else BumpButton(stringResource(R.string.community_post), { onPost(caption) }, Modifier.fillMaxWidth())
            }
            }
        }
    }
}

/** Ô chữ nhiều dòng cao 0,36W, viền mực, chữ mờ "Viết cảm nhận…". */
@Composable
private fun CaptionField(value: String, onChange: (String) -> Unit, w: Dp) {
    val c = BumpTheme.colors
    val shape = BumpTheme.shapes.small
    val style = scaled(BumpScale.field(), FontWeight.Normal)
    BasicTextField(
        value = value,
        onValueChange = onChange,
        textStyle = style.copy(color = c.ink),
        cursorBrush = SolidColor(c.ink),
        modifier = Modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = w * 0.36f)
                    .clip(shape)
                    .background(c.paper)
                    .handBorder(c.ink, shape, seed = 322, width = 2.dp)
                    .padding(horizontal = w * 0.04f, vertical = w * 0.03f),
            ) {
                if (value.isEmpty()) Text(stringResource(R.string.community_write_hint), style = style, color = BumpScale.PlaceholderColor)
                inner()
            }
        },
    )
}

@Composable
private fun InfoRow(label: Int, value: String, w: Dp, picture: @Composable () -> Unit) {
    val c = BumpTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(w * 0.02f)) {
        // đo 15/11: chữ hoa mockup 0,070W (cỡ 0,098W). Ở 0,09W "Bún bò mụ Rơi" mất chữ "Rơi" -> 0,088W + khe 0,02W
        // (chữ hoa 0,063W, −10,5%: Roboto Condensed rộng hơn chữ Gemini vẽ); tên dài hơn nữa thì "…"
        Text(stringResource(label), style = scaled(BumpScale.sp(0.088f, 28f, 36f), FontWeight.SemiBold), color = c.ink)
        picture()
        Text(
            value, style = scaled(BumpScale.sp(0.088f, 28f, 36f), FontWeight.Normal), color = c.ink,
            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}

@Preview(name = "Viết bài 360×800", widthDp = 360, heightDp = 800)
@Composable
private fun CreatePostPreview() = BumpTheme {
    CreatePostScreen(null, false, {}, {}, foodName = "Bún bò Huế", foodLabel = "bun_bo_hue", storeName = "Bún bò mụ Rơi")
}
