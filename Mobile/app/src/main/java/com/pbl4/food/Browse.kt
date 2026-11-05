@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.pbl4.food

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

// ================= Khám phá =================

@Composable
fun HomeScreen(nav: Nav) {
    val catalog = rememberLoader(Unit) { FoodIndex.get(it) }
    // Mở lại app từ nền khi Khám phá vẫn đang hiện: danh sách quá 1 phút thì tải lại, giữ danh sách cũ trên màn lúc tải
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(catalog, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (snapshotFlow { catalog.state }.first { it != Load.Loading } is Load.Ok && FoodIndex.stale) catalog.load(refresh = true)
        }
    }
    val pager = rememberStorePager("")
    val place = Local.myPlace
    var picking by rememberSaveable { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme
    PullToRefreshBox(
        isRefreshing = catalog.refreshing,
        onRefresh = {
            catalog.load(refresh = true)
            pager.reset()
        },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
            item(key = "header") {
                Column(Modifier.statusBarsPadding().padding(horizontal = gutter, vertical = 12.dp)) {
                    Text(
                        "Hôm nay ăn gì?",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            brush = Brush.linearGradient(listOf(c.onSurface, c.primary)),
                        ),
                        fontWeight = FontWeight.Bold,
                    )
                    AppCard(
                        onClick = { picking = true },
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val gps = place != null && Local.myPlaceFromGps
                            Surface(shape = CircleShape, color = c.primaryContainer) {
                                Icon(
                                    if (gps) MyLocationIcon else Icons.Filled.LocationOn,
                                    if (gps) "Vị trí hiện tại theo GPS" else null,
                                    Modifier.padding(6.dp).size(16.dp),
                                    tint = c.onPrimaryContainer,
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                place?.address ?: when {
                                    place == null -> "Chọn vị trí để xem quán gần bạn"
                                    gps -> "Vị trí hiện tại của bạn"
                                    else -> "Vị trí đã chọn trên bản đồ"
                                },
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (place != null) c.onSurface else c.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                if (place == null) "Chọn" else "Đổi",
                                Modifier.padding(start = 8.dp),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = c.primary,
                            )
                        }
                    }
                    AppCard(
                        onClick = { nav.go("search") },
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        shape = RoundedCornerShape(50),
                        color = c.surfaceContainerLowest,
                        border = BorderStroke(1.dp, c.outline),
                    ) {
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Search, null, tint = c.primary)
                            Spacer(Modifier.width(12.dp))
                            Text("Tìm món ăn, quán ăn…", color = c.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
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
                            Modifier.padding(horizontal = gutter),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        LazyRow(contentPadding = PaddingValues(horizontal = gutter), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(s.data.foods.take(12), key = { it.foodId }) { hit ->
                                FoodCard(hit, Modifier.animateItem()) { nav.go("food/${hit.foodId}") }
                            }
                        }
                    }
                }
            }
            item(key = "suggest") { SuggestBanner { nav.go("suggest") } }
            if (place == null) {
                item(key = "stores-title") { SectionTitle("Quán ăn") }
                items(pager.items, key = { it.id }) { StoreCard(it, Modifier.animateItem()) { nav.go("store/${it.id}") } }
                pagerFooter(pager) { NoStores(nav) }
            } else {
                // ponytail: server chưa lọc theo toạ độ nên sắp xếp trên máy từ danh sách mọi quán đã tải
                item(key = "stores-title") { SectionTitle("Quán gần bạn") }
                when (val s = catalog.state) {
                    Load.Loading -> item(key = "stores-loading") { Loading(Modifier.height(96.dp)) }
                    is Load.Err -> item(key = "stores-error") { ErrorState(s.message) { catalog.load() } }
                    is Load.Ok -> {
                        if (s.data.stores.isEmpty()) item(key = "stores-empty") { NoStores(nav) }
                        items(s.data.stores.sortedBy { place.distanceTo(it) }, key = { it.id }) {
                            StoreCard(it, Modifier.animateItem()) { nav.go("store/${it.id}") }
                        }
                    }
                }
            }
        }
    }
    if (picking) {
        LocationPicker("Vị trí của bạn", place, onDismiss = { picking = false }) { picked, fromGps ->
            // bấm "Chọn điểm này" ngay tại vị trí GPS đang dùng (không đổi chỗ) vẫn là theo GPS
            val unchanged = Local.myPlaceFromGps && place != null && samePoint(picked.lat, picked.lng, place.lat, place.lng)
            Local.saveMyPlace(picked, fromGps || unchanged)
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
private fun FoodCard(hit: FoodHit, modifier: Modifier = Modifier, onClick: () -> Unit) {
    AppCard(
        onClick = onClick,
        modifier = modifier.width(156.dp.scaled),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column {
            Box(Modifier.fillMaxWidth().height(112.dp.scaled)) {
                NetImage(foodCover(hit.foodId), Modifier.fillMaxSize())
                hit.minPrice?.let {
                    Surface(
                        Modifier.align(Alignment.BottomStart).padding(8.dp),
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Black.copy(alpha = 0.68f),
                        contentColor = Color.White,
                    ) {
                        Text(
                            "Từ ${formatPrice(it)}",
                            Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(hit.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (hit.offersLoaded) "${hit.storeCount} quán bán" else "Xem quán bán",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SuggestBanner(onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    AppCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(start = gutter, end = gutter, top = 20.dp),
        shape = RoundedCornerShape(16.dp),
        color = c.primaryContainer,
        border = BorderStroke(1.dp, c.primary.copy(alpha = 0.2f)),
    ) {
        Row(Modifier.padding(gutter), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = CircleShape, color = c.primary.copy(alpha = 0.15f)) {
                Icon(Icons.Filled.Add, null, Modifier.padding(10.dp).size(20.dp), tint = c.primary)
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text("Chưa thấy quán quen?", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = c.onPrimaryContainer)
                Text("Đề nghị thêm quán để mọi người cùng biết.", style = MaterialTheme.typography.bodySmall, color = c.onPrimaryContainer.copy(alpha = 0.85f))
            }
            Button(onClick = onClick, shape = RoundedCornerShape(12.dp)) { Text("Đề nghị") }
        }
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

    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = gutter, vertical = 12.dp).focusRequester(focus),
            placeholder = { Text("Tìm món ăn, quán ăn…") },
            leadingIcon = { IconButton(onClick = nav::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại", tint = c.primary) } },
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
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = c.surfaceContainerLowest,
                unfocusedContainerColor = c.surfaceContainerLow,
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {
                query = text.trim()
                Local.addKeyword(text)
                focusManager.clearFocus()
            }),
        )
        LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(bottom = 16.dp)) {
            if (query.isEmpty()) {
                if (Local.keywords.isNotEmpty()) {
                    item { SectionTitle("Tìm gần đây") { TextButton(onClick = Local::clearKeywords) { Text("Xoá") } } }
                    item {
                        FlowRow(Modifier.padding(horizontal = gutter), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Local.keywords.forEach { k ->
                                AssistChip(
                                    onClick = { pick(k) },
                                    label = { Text(k) },
                                    leadingIcon = { Icon(HistoryIcon, null, Modifier.size(18.dp), tint = c.primary) },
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
                        is Load.Ok -> FlowRow(Modifier.padding(horizontal = gutter), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                    Modifier.padding(horizontal = gutter),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        items(foods, key = { "f${it.foodId}" }) { hit -> FoodRow(hit, Modifier.animateItem()) { open("food/${hit.foodId}") } }
                    }
                }
                item { SectionTitle("Quán ăn") }
                items(pager.items, key = { "s${it.id}" }) { store -> StoreCard(store, Modifier.animateItem()) { open("store/${store.id}") } }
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
    val items = Local.favorites.filter { filter.isEmpty() || it.kind == filter }
    Scaffold(
        topBar = { BackBar("Yêu thích", nav::back) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(bottom = 16.dp)) {
            item {
                Text(
                    if (Local.session == null) "Yêu thích của khách được lưu riêng trên máy. Đăng nhập để dùng danh sách trên tài khoản."
                    else "Yêu thích được lưu vào tài khoản của bạn.",
                    Modifier.padding(horizontal = gutter, vertical = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (Local.busy) Loading(Modifier.height(48.dp))
                Local.syncError?.let { ErrorState(it) { Local.refresh() } }
            }
            item {
                Row(Modifier.padding(horizontal = gutter, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                SavedRow(s, Modifier.animateItem(), onClick = { nav.go("${s.kind}/${s.id}") }) {
                    IconButton(enabled = !Local.busy, onClick = { Local.toggleFavorite(s) }) {
                        Icon(Icons.Filled.Favorite, "Bỏ “${s.name}” khỏi yêu thích", tint = LoveRed)
                    }
                }
            }
        }
    }
}
