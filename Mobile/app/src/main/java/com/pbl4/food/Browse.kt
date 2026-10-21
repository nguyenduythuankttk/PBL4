@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.pbl4.food

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ================= Khám phá =================

@Composable
fun HomeScreen(nav: Nav) {
    val catalog = rememberLoader(Unit) { FoodIndex.get(it) }
    val pager = rememberStorePager("")
    val place = Local.myPlace
    var picking by rememberSaveable { mutableStateOf(false) }
    PullToRefreshBox(
        isRefreshing = catalog.refreshing,
        onRefresh = {
            catalog.load(refresh = true)
            pager.reset()
        },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(Modifier.fillMaxSize()) {
            item(key = "header") {
                Column(Modifier.statusBarsPadding().padding(16.dp)) {
                    Text("Hôm nay ăn gì?", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClickLabel = "Đổi vị trí") { picking = true }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.LocationOn, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            place?.address ?: if (place != null) "Vị trí đã chọn trên bản đồ" else "Chọn vị trí để xem quán gần bạn",
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(if (place == null) "Chọn" else "Đổi", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    Surface(
                        onClick = { nav.tab("search") },
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(12.dp))
                            Text("Tìm món ăn, quán ăn…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            item(key = "foods-title") { SectionTitle("Món phổ biến") }
            item(key = "foods") {
                when (val s = catalog.state) {
                    Load.Loading -> Loading(Modifier.height(190.dp))
                    is Load.Err -> ErrorState(s.message) { catalog.load() }
                    is Load.Ok -> if (s.data.foods.isEmpty()) {
                        Text(
                            "Các quán chưa cập nhật thực đơn.",
                            Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(s.data.foods.take(12), key = { it.foodId }) { hit -> FoodCard(hit) { nav.go("food/${hit.foodId}") } }
                        }
                    }
                }
            }
            item(key = "suggest") { SuggestBanner { nav.go("suggest") } }
            if (place == null) {
                item(key = "stores-title") { SectionTitle("Quán ăn") }
                items(pager.items, key = { it.id }) { StoreCard(it) { nav.go("store/${it.id}") } }
                pagerFooter(pager) { NoStores(nav) }
            } else {
                // ponytail: server chưa lọc theo toạ độ nên sắp xếp trên máy từ danh sách mọi quán đã tải
                item(key = "stores-title") { SectionTitle("Quán gần bạn") }
                when (val s = catalog.state) {
                    Load.Loading -> item(key = "stores-loading") { Loading(Modifier.height(96.dp)) }
                    is Load.Err -> item(key = "stores-error") { ErrorState(s.message) { catalog.load() } }
                    is Load.Ok -> {
                        if (s.data.stores.isEmpty()) item(key = "stores-empty") { NoStores(nav) }
                        items(s.data.stores.sortedBy { place.distanceTo(it) }, key = { it.id }) { StoreCard(it) { nav.go("store/${it.id}") } }
                    }
                }
            }
        }
    }
    if (picking) {
        LocationPicker("Vị trí của bạn", place, onDismiss = { picking = false }) {
            Local.saveMyPlace(it)
            picking = false
        }
    }
}

@Composable
private fun NoStores(nav: Nav) = EmptyState(
    RestaurantIcon, "Chưa có quán nào", "Hãy đề nghị quán bạn biết để mọi người cùng khám phá.",
    actionLabel = "Đề nghị thêm quán",
) { nav.go("suggest") }

@Composable
private fun FoodCard(hit: FoodHit, onClick: () -> Unit) {
    Column(Modifier.width(148.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(bottom = 4.dp)) {
        NetImage(foodCover(hit.foodId), Modifier.fillMaxWidth().height(108.dp).clip(RoundedCornerShape(16.dp)))
        Text(hit.name, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        hit.minPrice?.let {
            Text("Từ ${formatPrice(it)}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Text(if (hit.offersLoaded) "${hit.storeCount} quán bán" else "Xem quán bán", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SuggestBanner(onClick: () -> Unit) = Surface(
    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 24.dp),
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.primaryContainer,
) {
    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Chưa thấy quán quen?", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text("Đề nghị thêm quán để mọi người cùng biết.", style = MaterialTheme.typography.bodySmall)
        }
        Button(onClick = onClick, Modifier.padding(start = 12.dp)) { Text("Đề nghị") }
    }
}

// ================= Tìm kiếm =================

@Composable
fun SearchScreen(nav: Nav, initial: String) {
    var text by rememberSaveable { mutableStateOf(initial) }
    var query by rememberSaveable { mutableStateOf(initial.trim()) }
    LaunchedEffect(text) {
        if (text.isNotBlank()) delay(300)
        query = text.trim()
    }
    val index = rememberLoader(Unit) { FoodIndex.get(it) }
    val pager = rememberStorePager(query)
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var autoFocused by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!autoFocused && text.isEmpty()) focus.requestFocus()
        autoFocused = true
    }
    fun pick(keyword: String) {
        text = keyword
        query = keyword
    }
    fun open(route: String) {
        Local.addKeyword(query)
        nav.go(route)
    }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(16.dp).focusRequester(focus),
            placeholder = { Text("Tìm món ăn, quán ăn…") },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            trailingIcon = {
                if (text.isNotEmpty()) {
                    IconButton(onClick = {
                        text = ""
                        focus.requestFocus()
                    }) { Icon(Icons.Filled.Close, "Xoá từ khoá") }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(50),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {
                query = text.trim()
                Local.addKeyword(text)
                focusManager.clearFocus()
            }),
        )
        LazyColumn(Modifier.fillMaxSize().imePadding()) {
            if (query.isEmpty()) {
                if (Local.keywords.isNotEmpty()) {
                    item { SectionTitle("Tìm gần đây") { TextButton(onClick = Local::clearKeywords) { Text("Xoá") } } }
                    item {
                        FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Local.keywords.forEach { k ->
                                AssistChip(
                                    onClick = { pick(k) },
                                    label = { Text(k) },
                                    leadingIcon = { Icon(HistoryIcon, null, Modifier.size(18.dp)) },
                                )
                            }
                        }
                    }
                }
                item { SectionTitle("Gợi ý món") }
                item {
                    when (val s = index.state) {
                        Load.Loading -> Loading(Modifier.height(80.dp))
                        is Load.Err -> ErrorState(s.message) { index.load() }
                        is Load.Ok -> FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            s.data.foods.take(12).forEach { SuggestionChip(onClick = { pick(it.name) }, label = { Text(it.name) }) }
                        }
                    }
                }
            } else {
                when (val s = index.state) {
                    Load.Loading -> {
                        item { SectionTitle("Món ăn") }
                        item { Loading(Modifier.height(80.dp)) }
                    }
                    is Load.Err -> {
                        item { SectionTitle("Món ăn") }
                        item { ErrorState(s.message) { index.load() } }
                    }
                    is Load.Ok -> {
                        val foods = s.data.foods.filter { matches(it.name, query) }
                        item { SectionTitle("Món ăn (${foods.size})") }
                        if (foods.isEmpty()) {
                            item {
                                Text(
                                    "Không có món nào khớp “$query”.",
                                    Modifier.padding(horizontal = 16.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        items(foods, key = { "f${it.foodId}" }) { hit -> FoodRow(hit) { open("food/${hit.foodId}") } }
                    }
                }
                item { SectionTitle("Quán ăn") }
                items(pager.items, key = { "s${it.id}" }) { store -> StoreCard(store) { open("store/${store.id}") } }
                pagerFooter(pager) {
                    EmptyState(
                        Icons.Filled.Search,
                        "Không tìm thấy quán “$query”",
                        "Thử từ khoá khác như “phở”, “cơm tấm”, hoặc đề nghị thêm quán bạn biết.",
                        actionLabel = "Đề nghị thêm quán",
                    ) { nav.go("suggest") }
                }
            }
        }
    }
}

// ================= Yêu thích =================

@Composable
fun FavoritesScreen(nav: Nav) {
    var filter by rememberSaveable { mutableStateOf("") }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val items = Local.favorites.filter { filter.isEmpty() || it.kind == filter }
    Scaffold(topBar = { TopAppBar(title = { Text("Yêu thích") }) }, snackbarHost = { SnackbarHost(snackbar) }) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad)) {
            item {
                Text(
                    if (Local.session == null) "Yêu thích của khách được lưu riêng trên máy. Đăng nhập để dùng danh sách trên tài khoản."
                    else "Yêu thích được lưu vào tài khoản của bạn.",
                    Modifier.padding(16.dp), style = MaterialTheme.typography.bodySmall,
                )
                if (Local.busy) Loading(Modifier.height(48.dp))
                Local.syncError?.let { ErrorState(it) { Local.refresh() } }
            }
            item {
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("" to "Tất cả", "food" to "Món ăn", "store" to "Quán ăn").forEach { (k, label) ->
                        FilterChip(selected = filter == k, onClick = { filter = k }, label = { Text(label) })
                    }
                }
            }
            if (items.isEmpty()) {
                item {
                    EmptyState(
                        Icons.Filled.FavoriteBorder,
                        "Chưa có mục yêu thích",
                        "Nhấn biểu tượng trái tim ở quán hoặc món ăn để lưu lại tại đây.",
                        actionLabel = "Khám phá",
                    ) { nav.tab("home") }
                }
            }
            items(items, key = { it.kind + it.id }) { s ->
                SavedRow(s, onClick = { nav.go("${s.kind}/${s.id}") }) {
                    IconButton(enabled = !Local.busy, onClick = { Local.toggleFavorite(s) }) {
                        Icon(Icons.Filled.Favorite, "Bỏ “${s.name}” khỏi yêu thích", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
