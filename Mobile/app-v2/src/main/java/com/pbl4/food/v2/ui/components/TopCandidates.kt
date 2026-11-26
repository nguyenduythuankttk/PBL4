package com.pbl4.food.v2.ui.components

import com.pbl4.food.v2.ui.i18n.translatedText
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.pbl4.food.v2.ui.i18n.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pbl4.food.v2.R
import com.pbl4.food.v2.ui.theme.BumpTheme

/**
 * Một món trong kết quả nhận diện: tên + độ tin cậy 0..1 (lấy từ API, không tự tính); [foodId] để mở Trang 6;
 * [lang] = tiếng của [name] (xem parseScan), truyền vào translatedText.
 */
data class Candidate(val name: String, val confidence: Float, val foodId: Long = 0, val lang: String = "vi")

/**
 * Hộp "các món gần giống" ở Trang 5 (spec 1.14): tối đa 4 dòng, mỗi dòng tên món + thanh vàng nghệ tô đặc.
 * Độ dài thanh tính SO VỚI MÓN ĐẦU DANH SÁCH (món thứ 2 của kết quả) như mockup, nên không hiện số %;
 * số % thật vẫn được đọc cho trình đọc màn hình.
 * Hộp cao theo nội dung (spec 1.14); [barHeight]: độ dày thanh, 10dp.
 */
@Composable
fun TopCandidates(candidates: List<Candidate>, modifier: Modifier = Modifier, barHeight: Dp = 10.dp) {
    val c = BumpTheme.colors
    val shape = BumpTheme.shapes.card
    val max = candidates.maxOfOrNull { it.confidence }?.takeIf { it > 0f } ?: 1f
    Column(
        modifier
            .fillMaxWidth()
            .background(c.paper, shape)
            .handBorder(c.ink, shape, seed = 51)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        candidates.forEach { item ->
            val name = translatedText(item.name, item.lang)
            val description = stringResource(R.string.cd_candidate, name, percentOf(item.confidence))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clearAndSetSemantics { contentDescription = description },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    name,
                    style = BumpTheme.typography.body,
                    color = c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(0.38f),
                )
                Box(Modifier.weight(0.62f)) {
                    Box(
                        Modifier
                            .fillMaxWidth((item.confidence / max).coerceIn(0.04f, 1f)) // tối thiểu 4% để vẫn thấy
                            .height(barHeight)
                            .background(c.turmeric, RoundedCornerShape(50)),
                    )
                }
            }
        }
    }
}
