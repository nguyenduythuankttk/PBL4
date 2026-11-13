package com.pbl4.food.v2.ui.search

import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import com.pbl4.food.v2.R
import com.pbl4.food.v2.ui.components.BumpBottomNav
import com.pbl4.food.v2.ui.components.BumpHeader
import com.pbl4.food.v2.ui.components.BumpIcons
import com.pbl4.food.v2.ui.components.BumpTab
import com.pbl4.food.v2.ui.components.BumpTextField
import com.pbl4.food.v2.ui.components.FoodSticker
import com.pbl4.food.v2.ui.components.HeaderAction
import com.pbl4.food.v2.ui.components.StallPicture
import com.pbl4.food.v2.ui.components.StampFrame
import com.pbl4.food.v2.ui.components.handBorder
import com.pbl4.food.v2.ui.components.paperGrain
import com.pbl4.food.v2.ui.theme.BumpTheme

@Immutable
data class SearchFood(val id: Long, val name: String)

/** [distanceText] đã định dạng ("120 m"); null = chưa có vị trí, hiện địa chỉ. */
@Immutable
data class SearchStore(val id: Long, val name: String, val distanceText: String?, val address: String)

/**
 * Dữ liệu Trang 16. [showFoods] / [showStores]: 2 nút lọc bật / tắt độc lập (tự suy: mockup có 2 nút nhưng vẫn hiện cả
 * 2 nhóm; bỏ tiêu đề nhóm "MÓN", "QUÁN" theo spec 1.11 vì nút lọc đã thể hiện). [searched] = đã gõ đủ để tìm.
 */
@Immutable
data class SearchUiState(
    val query: String,
    val showFoods: Boolean = true,
    val showStores: Boolean = true,
    val foods: List<SearchFood> = emptyList(),
    val stores: List<SearchStore> = emptyList(),
    val loading: Boolean = false,
    val errorRes: Int? = null,
    val searched: Boolean = false,
)

/**
 * Trang 16 — Tìm kiếm (mockup bump-dot-E.png, khung trái): header ← "Tìm kiếm" + nút QR (tự suy: lối vào Trang 17);
 * ô tìm (kính lúp, không chữ gợi ý); 2 nút lọc tô / mái hiên; danh sách món (sticker 0,13W + tên), vạch ngăn, danh sách
 * quán (tem nhỏ 0,18W + tên + ghim + khoảng cách). Thanh dưới: la bàn sáng (như mockup).
 */
@Composable
fun SearchScreen(
    state: SearchUiState,
    onBack: () -> Unit,
    onQuery: (String) -> Unit,
    onToggleFoods: () -> Unit,
    onToggleStores: () -> Unit,
    onFood: (SearchFood) -> Unit,
    onStore: (SearchStore) -> Unit,
    onScanQr: () -> Unit,
    onSelectTab: (BumpTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = BumpTheme.colors
    BoxWithConstraints(modifier.fillMaxSize()) {
        val w = maxWidth
        val side = max(w * 0.05f, 16.dp)
        val sticker = (w * 0.18f).coerceIn(52.dp, 84.dp)
        val stamp = (w * 0.24f).coerceIn(72.dp, 110.dp)
        Scaffold(
            containerColor = c.paper,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                BumpHeader(
                    title = stringResource(R.string.search_title),
                    start = HeaderAction(BumpIcons.Back, stringResource(R.string.cd_back), onBack),
                )
            },
            bottomBar = { BumpBottomNav(selected = BumpTab.Explore, onSelect = onSelectTab) },
        ) { inner ->
            Column(Modifier.padding(inner).fillMaxSize().paperGrain(c.ink, seed = 161)) {
                BumpTextField(
                    state.query, onQuery,
                    Modifier.fillMaxWidth().padding(start = side, end = side, top = w * 0.04f),
                    icon = BumpIcons.Search,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    seed = 162,
                    trailingIcon = BumpIcons.Viewfinder,
                    trailingDescription = stringResource(R.string.cd_scan_qr),
                    onTrailing = onScanQr,
                )
                Row(Modifier.padding(horizontal = side, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ToggleChip(BumpIcons.Bowl, R.string.search_filter_foods, state.showFoods, onToggleFoods, 163)
                    ToggleChip(BumpIcons.Storefront, R.string.search_filter_stores, state.showStores, onToggleStores, 164)
                }
                when {
                    state.loading -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = c.turmeric)
                    }
                    state.errorRes != null -> Message(stringResource(state.errorRes))
                    state.searched && state.foods.isEmpty() && state.stores.isEmpty() -> Message(stringResource(R.string.search_none))
                    else -> LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = side, vertical = 4.dp)) {
                        // tiêu đề nhóm "MÓN", "QUÁN" như mockup (SUA-TRANG-10-17 bỏ quy tắc cũ cho màn này)
                        if (state.showFoods && state.foods.isNotEmpty()) item { GroupTitle(R.string.search_group_foods) }
                        if (state.showFoods) items(state.foods, key = { "f${it.id}" }) { food -> FoodRow(food, sticker) { onFood(food) } }
                        if (state.showFoods && state.showStores && state.foods.isNotEmpty() && state.stores.isNotEmpty()) {
                            item { Box(Modifier.padding(vertical = 8.dp).fillMaxWidth().height(2.dp).background(c.ink)) }
                        }
                        if (state.showStores && state.stores.isNotEmpty()) item { GroupTitle(R.string.search_group_stores) }
                        if (state.showStores) itemsIndexed(state.stores, key = { _, st -> "s${st.id}" }) { i, store -> StoreRow(store, stamp, i) { onStore(store) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupTitle(label: Int) {
    Text(stringResource(label), style = BumpTheme.typography.display.copy(fontSize = 26.sp, lineHeight = 32.sp), color = BumpTheme.colors.ink, modifier = Modifier.padding(top = 6.dp, bottom = 2.dp))
}

@Composable
private fun Message(text: String) {
    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, style = BumpTheme.typography.body, color = BumpTheme.colors.ink)
    }
}

/** Nút lọc viên thuốc: bật = nền vàng nghệ, tắt = nền kem; viền mực, icon đen mực. */
@Composable
private fun ToggleChip(icon: Int, label: Int, on: Boolean, onToggle: () -> Unit, seed: Int) {
    val c = BumpTheme.colors
    val shape = RoundedCornerShape(50)
    val description = stringResource(label)
    Box(
        Modifier
            .size(width = 88.dp, height = 52.dp)
            .toggleable(value = on, role = Role.Switch, onValueChange = { onToggle() })
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(width = 88.dp, height = 46.dp)
                .clip(shape)
                .background(if (on) c.turmeric else c.paper)
                .handBorder(c.ink, shape, seed = seed, width = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(icon), contentDescription = null, tint = c.ink, modifier = Modifier.size(26.dp))
        }
    }
}

@Composable
private fun FoodRow(food: SearchFood, sticker: Dp, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        FoodSticker(contentDescription = "", size = sticker, food = food.name)
        Text(food.name, style = BumpTheme.typography.title, color = BumpTheme.colors.ink)
    }
}

@Composable
private fun StoreRow(store: SearchStore, stamp: Dp, index: Int, onClick: () -> Unit) {
    val c = BumpTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        StampFrame(c.brick, Modifier.width(stamp), tilt = -2f) {
            StallPicture(Modifier.fillMaxSize(), variant = index)
        }
        Column(Modifier.weight(1f)) {
            Text(store.name, style = BumpTheme.typography.title, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(BumpIcons.Pin), contentDescription = null, tint = c.brick, modifier = Modifier.size(18.dp))
                Text(store.distanceText ?: store.address, style = BumpTheme.typography.label, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

// ---------- @Preview ----------

internal val PreviewSearch = SearchUiState(
    query = "bún",
    foods = listOf(SearchFood(1, "Bún bò Huế"), SearchFood(2, "Bún riêu"), SearchFood(3, "Bún thịt nướng")),
    stores = listOf(SearchStore(1, "Bún bò mụ Rơi", "120 m", "18 Nguyễn Huệ"), SearchStore(3, "Gánh bún cô Ba", "610 m", "7 Hùng Vương")),
    searched = true,
)

@Composable
private fun SearchPreview(state: SearchUiState = PreviewSearch) {
    BumpTheme { SearchScreen(state, {}, {}, {}, {}, {}, {}, {}, {}) }
}

@Preview(name = "16 · Nhỏ 360×640", widthDp = 360, heightDp = 640)
@Composable
private fun SearchPreviewSmall() = SearchPreview()

@Preview(name = "16 · Phổ biến 393×852", widthDp = 393, heightDp = 852)
@Composable
private fun SearchPreviewCommon() = SearchPreview()

@Preview(name = "16 · Không thấy · tiếng Anh", locale = "en", widthDp = 393, heightDp = 852)
@Composable
private fun SearchPreviewNone() = SearchPreview(SearchUiState("pizza", searched = true))

@Preview(name = "16 · Cỡ chữ 1,3", widthDp = 393, heightDp = 852, fontScale = 1.3f)
@Composable
private fun SearchPreviewFont() = SearchPreview()
