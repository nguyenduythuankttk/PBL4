@file:OptIn(ExperimentalMaterial3Api::class)

package com.pbl4.food

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import java.math.BigDecimal

private fun sizePrice(sizes: Map<String, String>, size: String, price: BigDecimal, available: Boolean) =
    "${sizes[size] ?: size} ${if (available) formatPrice(price) else "hết"}"

// ================= Quán =================

private class StoreData(val store: Store, val menu: List<MenuItem>, val sizes: Map<String, String>)

@Composable
fun StoreScreen(nav: Nav, id: Long) {
    val data = rememberLoader(id) {
        coroutineScope {
            val s = async { Api.store(id) }
            val m = async { Api.menu(id) }
            StoreData(s.await(), m.await(), Api.sizes())
        }
    }
    when (val st = data.state) {
        Load.Loading -> Column {
            BackBar("Quán ăn", nav::back)
            Loading()
        }
        is Load.Err -> Column {
            BackBar("Quán ăn", nav::back)
            ErrorState(st.message) { data.load() }
        }
        is Load.Ok -> StoreContent(nav, st.data)
    }
}

@Composable
private fun StoreContent(nav: Nav, d: StoreData) {
    val s = d.store
    val saved = Saved("store", s.id, s.name, s.images.firstOrNull(), s.address)
    LaunchedEffect(s.id) { Local.addViewed(saved) }
    val reviews = rememberReviews("store", s.id, s.name)
    val uri = LocalUriHandler.current
    val context = LocalContext.current
    val groups = d.menu.groupBy { it.foodId }.values.toList()
    val tight = PaddingValues(horizontal = 8.dp)

    LazyColumn(Modifier.fillMaxSize()) {
        item { Hero(s.images, s.name, nav::back, saved) }
        item {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(s.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OpenBadge(s)
                    RatingLine(s.rating, s.ratingCount)
                }
                InfoLine(Icons.Filled.LocationOn, listOfNotNull(s.address, Local.myPlace?.distanceTo(s)?.let { "cách bạn ${formatDistance(it)}" }).joinToString(" · "))
                s.phone?.let { InfoLine(Icons.Filled.Phone, it) }
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { uri.openUri("https://www.google.com/maps/dir/?api=1&destination=${s.lat},${s.lng}") },
                        Modifier.weight(1f),
                        contentPadding = tight,
                    ) { Text("Chỉ đường") }
                    s.phone?.let { p ->
                        OutlinedButton(
                            onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$p"))) } },
                            Modifier.weight(1f),
                            contentPadding = tight,
                        ) { Text("Gọi quán") }
                    }
                    OutlinedButton(onClick = { reviews.edit() }, Modifier.weight(1f), contentPadding = tight) { Text("Đánh giá") }
                }
            }
        }
        item { SectionTitle("Thực đơn (${groups.size} món)") }
        if (groups.isEmpty()) {
            item { Text("Quán chưa cập nhật thực đơn.", Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(groups, key = { it.first().foodId }) { rows -> MenuRow(rows, d.sizes) { nav.go("food/${rows.first().foodId}") } }
        item { SectionTitle("Đánh giá") }
        item { ReviewList(reviews) }
        item { Spacer(Modifier.height(24.dp)) }
    }
    ReviewDialogs(reviews, nav)
}

@Composable
private fun InfoLine(icon: ImageVector, text: String) = Row(verticalAlignment = Alignment.Top) {
    Icon(icon, null, Modifier.size(18.dp).padding(top = 2.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.width(8.dp))
    Text(text, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun MenuRow(rows: List<MenuItem>, sizes: Map<String, String>, onClick: () -> Unit) {
    val soldOut = rows.none { it.available }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                rows.first().foodName,
                style = MaterialTheme.typography.titleSmall,
                color = if (soldOut) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                textDecoration = if (soldOut) TextDecoration.LineThrough else null,
            )
            Text(
                rows.joinToString(" · ") { sizePrice(sizes, it.size, it.price, it.available) },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (soldOut) Text("Tạm hết", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ================= Món =================

private class FoodData(val food: Food, val hit: FoodHit?, val sizes: Map<String, String>)

@Composable
fun FoodScreen(nav: Nav, id: Long) {
    val data = rememberLoader(id) {
        coroutineScope {
            val f = async { Api.food(id) }
            val offers = async { FoodIndex.offers(id) }
            FoodData(f.await(), offers.await(), Api.sizes())
        }
    }
    when (val st = data.state) {
        Load.Loading -> Column {
            BackBar("Món ăn", nav::back)
            Loading()
        }
        is Load.Err -> Column {
            BackBar("Món ăn", nav::back)
            ErrorState(st.message) { data.load() }
        }
        is Load.Ok -> FoodContent(nav, st.data)
    }
}

@Composable
private fun FoodContent(nav: Nav, d: FoodData) {
    val f = d.food
    val low = d.hit?.minPrice
    val high = d.hit?.maxPrice
    val saved = Saved("food", f.id, f.name, f.images.firstOrNull(), low?.let { "Từ ${formatPrice(it)}" })
    LaunchedEffect(f.id) { Local.addViewed(saved) }
    val reviews = rememberReviews("food", f.id, f.name)
    // quán đang mở đứng trước, rồi gần hơn (nếu đã chọn vị trí) hoặc rẻ hơn
    val place = Local.myPlace
    val byStore = d.hit?.offers.orEmpty().groupBy { it.store.id }.values.sortedWith(
        compareBy<List<Offer>> { !it.first().store.isOpen }.thenBy { o ->
            if (place != null) place.distanceTo(o.first().store).toBigDecimal()
            else o.filter { it.available }.minOfOrNull { it.price } ?: BigDecimal(Long.MAX_VALUE)
        }
    )

    LazyColumn(Modifier.fillMaxSize()) {
        item { Hero(f.images, f.name, nav::back, saved) }
        item {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(f.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                if (low != null && high != null) {
                    Text(
                        if (low == high) formatPrice(low) else "${formatPrice(low)} – ${formatPrice(high)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                f.description?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                if (f.sizes.isNotEmpty()) {
                    Text(
                        "Có size: " + f.sizes.joinToString(", ") { d.sizes[it] ?: it },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(onClick = { reviews.edit() }, Modifier.padding(top = 4.dp)) {
                    Icon(Icons.Filled.Star, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Đánh giá món")
                }
            }
        }
        item { SectionTitle("Quán có bán (${byStore.size})") }
        if (byStore.isEmpty()) {
            item {
                EmptyState(
                    RestaurantIcon, "Chưa có quán nào bán món này", "Biết quán nào bán? Đề nghị thêm quán nhé.",
                    actionLabel = "Đề nghị thêm quán",
                ) { nav.go("suggest") }
            }
        }
        items(byStore, key = { it.first().store.id }) { offers -> OfferRow(offers, d.sizes) { nav.go("store/${offers.first().store.id}") } }
        item { SectionTitle("Đánh giá món") }
        item { ReviewList(reviews) }
        item { Spacer(Modifier.height(24.dp)) }
    }
    ReviewDialogs(reviews, nav)
}

@Composable
private fun OfferRow(offers: List<Offer>, sizes: Map<String, String>, onClick: () -> Unit) {
    val s = offers.first().store
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NetImage(s.images.firstOrNull(), Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)))
        Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                listOfNotNull(s.name, Local.myPlace?.distanceTo(s)?.let(::formatDistance)).joinToString(" · "),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                offers.joinToString(" · ") { sizePrice(sizes, it.size, it.price, it.available) },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OpenBadge(s)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ================= Đánh giá =================

private class Reviews(val kind: String, val id: Long, val title: String, val loader: Loader<List<Review>>) {
    var editing by mutableStateOf(false)
    var deleting by mutableStateOf<Review?>(null)
    val own get() = (loader.state as? Load.Ok)?.data?.firstOrNull { it.userId == Local.session?.userId }
    fun edit() { editing = true }
}

@Composable
private fun rememberReviews(kind: String, id: Long, title: String): Reviews {
    val loader = rememberLoader("$kind:$id:${Local.sessionGeneration}") { allPages { Api.reviews(kind, id, it) } }
    return remember(loader) { Reviews(kind, id, title, loader) }
}

@Composable
private fun ReviewList(reviews: Reviews) {
    var limit by remember { mutableIntStateOf(10) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (val state = reviews.loader.state) {
            Load.Loading -> Loading(Modifier.height(64.dp))
            is Load.Err -> ErrorState(state.message) { reviews.loader.load() }
            is Load.Ok -> {
                if (state.data.isEmpty()) Text("Chưa có đánh giá. Hãy chia sẻ trải nghiệm của bạn.")
                else RatingLine(state.data.map { it.score }.average(), state.data.size)
                val sorted = state.data.sortedByDescending { it.userId == Local.session?.userId }
                sorted.take(limit).forEach { review ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val own = review.userId == Local.session?.userId
                        Text(if (own) "Đánh giá của bạn" else "Thành viên ${review.userId.take(8)}", style = MaterialTheme.typography.titleSmall)
                        Text("${review.score}/5 sao", color = MaterialTheme.colorScheme.tertiary)
                        review.comment?.takeIf { it.isNotBlank() }?.let { Text(it) }
                        if (review.images.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            review.images.forEachIndexed { i, url -> NetImage(url, Modifier.size(96.dp).clip(RoundedCornerShape(12.dp)), "Ảnh đánh giá ${i + 1}") }
                        }
                        if (own) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = reviews::edit) { Text("Sửa đánh giá") }
                            TextButton(onClick = { reviews.deleting = review }) { Text("Xoá đánh giá", color = MaterialTheme.colorScheme.error) }
                        }
                        HorizontalDivider()
                    }
                }
                if (limit < sorted.size) TextButton(onClick = { limit += 10 }) { Text("Xem thêm đánh giá") }
            }
        }
    }
}

@Composable
private fun ReviewDialogs(reviews: Reviews, nav: Nav) {
    val scope = rememberCoroutineScope()
    var deleting by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    if (reviews.editing) {
        if (Local.session == null) AlertDialog(
            onDismissRequest = { reviews.editing = false },
            title = { Text("Đăng nhập để đánh giá") },
            text = { Text("Bạn có thể xem mọi đánh giá. Đăng nhập để gửi và quản lý đánh giá của mình.") },
            confirmButton = { TextButton(onClick = { reviews.editing = false; nav.go("login") }) { Text("Đăng nhập") } },
            dismissButton = { TextButton(onClick = { reviews.editing = false }) { Text("Để sau") } },
        ) else when (val state = reviews.loader.state) {
            is Load.Ok -> ReviewSheet(reviews.title, reviews.own, onDismiss = { reviews.editing = false }) { score, comment, images ->
                Api.saveReview(reviews.kind, reviews.id, score, comment, images, reviews.own?.id)
                FoodIndex.invalidate()
                reviews.loader.load()
                Local.notify("Đã lưu đánh giá.")
                reviews.editing = false
            }
            else -> AlertDialog(
                onDismissRequest = { reviews.editing = false }, title = { Text("Đánh giá") },
                text = { if (state is Load.Err) Text(state.message) else Text("Đang tải đánh giá của bạn…") },
                confirmButton = { TextButton(onClick = { reviews.loader.load() }) { Text("Thử lại") } },
                dismissButton = { TextButton(onClick = { reviews.editing = false }) { Text("Đóng") } },
            )
        }
    }
    reviews.deleting?.let { review ->
        AlertDialog(
            onDismissRequest = { if (!deleting) { reviews.deleting = null; deleteError = null } },
            title = { Text("Xoá đánh giá của bạn?") },
            text = { Text(deleteError ?: "Đánh giá và số sao này sẽ được xoá khỏi hệ thống.") },
            confirmButton = { TextButton(enabled = !deleting, onClick = {
                deleting = true
                scope.launch {
                    try {
                        Api.deleteReview(reviews.kind, reviews.id, review.id)
                        reviews.deleting = null
                        FoodIndex.invalidate()
                        reviews.loader.load()
                        Local.notify("Đã xoá đánh giá.")
                    } catch (e: CancellationException) { throw e
                    } catch (e: Exception) { deleteError = errorText(e)
                    } finally { deleting = false }
                }
            }) { Text(if (deleting) "Đang xoá…" else "Xoá", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(enabled = !deleting, onClick = { reviews.deleting = null; deleteError = null }) { Text("Huỷ") } },
        )
    }
}

@Composable
private fun ReviewSheet(title: String, existing: Review?, onDismiss: () -> Unit, onSave: suspend (Int, String, List<String>) -> Unit) {
    var stars by rememberSaveable(existing?.id) { mutableIntStateOf(existing?.score ?: 0) }
    var comment by rememberSaveable(existing?.id) { mutableStateOf(existing?.comment.orEmpty()) }
    var images by rememberSaveable(existing?.id) { mutableStateOf(existing?.images.orEmpty()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = { if (!busy) onDismiss() }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp).imePadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Đánh giá $title", style = MaterialTheme.typography.titleLarge)
            Row(Modifier.selectableGroup()) {
                for (i in 1..5) IconButton(enabled = !busy, onClick = { stars = i }, modifier = Modifier.size(48.dp).semantics {
                    contentDescription = "$i sao"; selected = i == stars
                }) { Icon(Icons.Filled.Star, null, Modifier.size(32.dp), tint = if (i <= stars) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline) }
            }
            Text(if (stars == 0) "Chạm để chọn số sao" else "Bạn chọn $stars/5 sao", style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(value = comment, onValueChange = { if (it.length <= 1000) comment = it }, enabled = !busy,
                modifier = Modifier.fillMaxWidth(), label = { Text("Nhận xét (không bắt buộc)") }, supportingText = { Text("${comment.length}/1000") }, minLines = 3)
            Text("Ảnh món / quán (không bắt buộc)", style = MaterialTheme.typography.labelLarge)
            val uploading = ImagePicker(images, { images = it }, max = 5, enabled = !busy)
            error?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error) }
            Button(enabled = stars > 0 && !busy && !uploading, modifier = Modifier.fillMaxWidth().height(52.dp), onClick = {
                busy = true; error = null
                scope.launch {
                    try { onSave(stars, comment, images) }
                    catch (e: CancellationException) { throw e }
                    catch (e: Exception) { error = errorText(e) }
                    finally { busy = false }
                }
            }) { if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text(if (existing == null) "Gửi đánh giá" else "Lưu đánh giá") }
            TextButton(enabled = !busy, onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Huỷ") }
        }
    }
}
