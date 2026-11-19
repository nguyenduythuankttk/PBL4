package com.pbl4.food.v2.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.pbl4.food.v2.R
import com.pbl4.food.v2.ui.theme.BumpTheme

/** 3 ngôn ngữ nội dung. [code] là mã gửi lên API (?lang=vi|en|ja, theo đề xuất mục 6 của spec API). */
enum class ContentLang(val code: String, val shortLabel: Int, val fullName: Int) {
    VI("vi", R.string.lang_short_vi, R.string.lang_vi),
    EN("en", R.string.lang_short_en, R.string.lang_en),
    JA("ja", R.string.lang_short_ja, R.string.lang_ja);

    companion object {
        /** Mã server trả ("en"...) -> ngôn ngữ; mã lạ / null (server cũ) = tiếng Việt, giống luật lùi của server. */
        fun of(code: String?): ContentLang = entries.firstOrNull { it.code == code } ?: VI
    }
}

/**
 * Chọn ngôn ngữ (spec 1.5): VI · EN · JA. Ô đang chọn nền vàng nghệ, ô khác nền kem viền tay.
 * Trình đọc màn hình đọc tên đầy đủ (Tiếng Việt / English / 日本語).
 */
@Composable
fun LanguageChips(selected: ContentLang, onSelect: (ContentLang) -> Unit, modifier: Modifier = Modifier) {
    val c = BumpTheme.colors
    val shape = BumpTheme.shapes.small
    Row(
        modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ContentLang.entries.forEachIndexed { i, lang ->
            val isSelected = lang == selected
            val bg = if (isSelected) c.turmeric else c.paper
            val fullName = stringResource(lang.fullName)
            Box(
                Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(shape)
                    .background(bg)
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(lang) })
                    .then(if (isSelected) Modifier else Modifier.handBorder(c.ink, shape, seed = 90 + i)) // mockup: ô đang chọn không viền
                    .semantics { contentDescription = fullName },
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(lang.shortLabel), style = BumpTheme.typography.heading, color = c.contentOn(bg))
            }
        }
    }
}

@Preview(widthDp = 360, showBackground = true, backgroundColor = 0xFFF3EEE0)
@Composable
private fun LanguageChipsPreview() {
    BumpTheme { LanguageChips(ContentLang.VI, {}, Modifier.padding(16.dp)) }
}
