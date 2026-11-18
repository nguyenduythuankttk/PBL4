package com.pbl4.food.v2.ui.showcase

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toArgb
import com.pbl4.food.v2.ui.i18n.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.pbl4.food.v2.R
import com.pbl4.food.v2.ui.theme.BumpTheme

/**
 * Màn xem thử theme (giai đoạn 1): 7 màu, 6 cấp chữ, 3 bo góc.
 * Tạm thời. Giai đoạn 2 thay bằng màn Gallery chỉ có trong bản debug.
 */
@Composable
fun ThemeShowcase(modifier: Modifier = Modifier) {
    val c = BumpTheme.colors
    val t = BumpTheme.typography
    val d = BumpTheme.dimens
    Column(
        modifier
            .fillMaxSize()
            .background(c.paper)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = d.screenPadding, vertical = d.blockGap),
        verticalArrangement = Arrangement.spacedBy(d.blockGap),
    ) {
        Text(stringResource(R.string.showcase_title), style = t.title, color = c.ink)

        Section(stringResource(R.string.showcase_colors))
        listOf(
            "Brick" to c.brick, "Turmeric" to c.turmeric, "Sun" to c.sun, "Moss" to c.moss,
            "Paper" to c.paper, "Indigo" to c.indigo, "Ink" to c.ink,
        ).forEach { (name, color) -> Swatch(name, color) }

        Section(stringResource(R.string.showcase_type))
        val sample = stringResource(R.string.showcase_sample_vi)
        TypeRow("Display 32", t.display, sample)
        TypeRow("Title 22", t.title, sample)
        TypeRow("Heading 18", t.heading, sample)
        TypeRow("Body 16", t.body, sample)
        TypeRow("Label 14", t.label, sample)
        TypeRow("Caption 12", t.caption, sample)
        TypeRow("Title 22 · JA", t.title, stringResource(R.string.showcase_sample_ja))

        Section(stringResource(R.string.showcase_shapes))
        Row(horizontalArrangement = Arrangement.spacedBy(d.blockGap)) {
            ShapeBox(stringResource(R.string.showcase_shape_card) + " 16", BumpTheme.shapes.card)
            ShapeBox(stringResource(R.string.showcase_shape_button) + " 14", BumpTheme.shapes.button)
            ShapeBox(stringResource(R.string.showcase_shape_small) + " 10", BumpTheme.shapes.small)
        }
    }
}

@Composable
private fun Section(title: String) {
    Text(title, style = BumpTheme.typography.heading, color = BumpTheme.colors.ink, modifier = Modifier.padding(top = 8.dp))
}

/** Ô màu: chữ trên ô dùng đúng quy tắc [com.pbl4.food.v2.ui.theme.BumpColors.contentOn]. */
@Composable
private fun Swatch(name: String, color: Color) {
    val c = BumpTheme.colors
    val hex = "#%06X".format(color.toArgb() and 0xFFFFFF)
    Row(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(color, BumpTheme.shapes.small)
            .border(1.dp, c.ink, BumpTheme.shapes.small)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(name, style = BumpTheme.typography.heading, color = c.contentOn(color))
        Text(hex, style = BumpTheme.typography.label, color = c.contentOn(color))
    }
}

@Composable
private fun TypeRow(label: String, style: TextStyle, sample: String) {
    Column {
        Text(label, style = BumpTheme.typography.caption, color = BumpTheme.colors.moss)
        Text(sample, style = style, color = BumpTheme.colors.ink)
    }
}

@Composable
private fun ShapeBox(label: String, shape: Shape) {
    val c = BumpTheme.colors
    Box(
        Modifier
            .size(96.dp)
            .background(c.turmeric, shape)
            .border(BumpTheme.dimens.handStroke, c.ink, shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = BumpTheme.typography.label, color = c.contentOn(c.turmeric))
    }
}

@Preview(name = "VI", locale = "vi", showBackground = true, widthDp = 360, heightDp = 1400)
@Preview(name = "JA", locale = "ja", showBackground = true, widthDp = 360, heightDp = 1400)
@Composable
private fun ThemeShowcasePreview() {
    BumpTheme { ThemeShowcase() }
}
