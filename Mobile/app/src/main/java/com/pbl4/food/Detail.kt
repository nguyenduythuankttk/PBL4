@file:OptIn(ExperimentalMaterial3Api::class)

package com.pbl4.food

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.text.style.TextOverflow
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
    val thread = rememberThread(nav) { reviews.loader.load(refresh = true) }
    val uri = LocalUriHandler.current
    val context = LocalContext.current
    val groups = d.menu.groupBy { it.foodId }.values.toList()
    val tight = PaddingValues(horizontal = 8.dp)

    LazyColumn(Modifier.fillMaxSize()) {
        item { Hero(s.images, s.name, nav::back, saved) }
        item {
            AppCard(Modifier.fillMaxWidth().padding(start = gutter, end = gutter, top = 12.dp)) {
                Column(Modifier.padding(gutter), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(s.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        OpenBadge(s)
                        // tính từ danh sách đánh giá đã tải để cập nhật ngay khi viết/sửa/xoá; chưa tải xong thì dùng điểm của quán
                        val loaded = (reviews.loader.state as? Load.Ok)?.data
                        RatingLine(loaded?.let { r -> if (r.isEmpty()) 0.0 else r.map { it.score }.average() } ?: s.rating, loaded?.size ?: s.ratingCount)
                    }
                    InfoLine(Icons.Filled.LocationOn, listOfNotNull(s.address, Local.myPlace?.distanceTo(s)?.let { "cách bạn ${formatDistance(it)}" }).joinToString(" · "))
                    s.phone?.let { InfoLine(Icons.Filled.Phone, it) }
                    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { uri.openUri("https://www.google.com/maps/dir/?api=1&destination=${s.lat},${s.lng}") },
                            Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = tight,
                        ) { Text("Chỉ đường") }
                        s.phone?.let { p ->
                            OutlinedButton(
                                onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$p"))) } },
                                Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = tight,
                            ) { Text("Gọi quán") }
                        }
                        OutlinedButton(
                            onClick = { reviews.edit() },
                            Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = tight,
                        ) { Text("Đánh giá") }
                    }
                }
            }
        }
        item { SectionTitle("Thực đơn (${groups.size} món)") }
        if (groups.isEmpty()) {
            item { Text("Quán chưa cập nhật thực đơn.", Modifier.padding(horizontal = gutter), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(groups, key = { it.first().foodId }) { rows ->
            MenuRow(rows, d.sizes, Modifier.animateItem()) { nav.go("food/${rows.first().foodId}") }
        }
        item { SectionTitle("Đánh giá") }
        item { ReviewList(reviews, thread) }
        item { Spacer(Modifier.height(24.dp)) }
    }
    ReviewDialogs(reviews, nav)
    ThreadDialogs(thread)
}

@Composable
private fun InfoLine(icon: ImageVector, text: String) = Row(verticalAlignment = Alignment.Top) {
    Icon(icon, null, Modifier.size(18.dp).padding(top = 2.dp), tint = MaterialTheme.colorScheme.primary)
    Spacer(Modifier.width(8.dp))
    Text(text, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun MenuRow(rows: List<MenuItem>, sizes: Map<String, String>, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val first = rows.first()
    val soldOut = rows.none { it.available }
    AppCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().padding(horizontal = gutter, vertical = 5.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NetImage(foodCover(first.foodId), Modifier.size(60.dp.scaled).clip(RoundedCornerShape(12.dp)))
            Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    first.foodName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (soldOut) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (soldOut) TextDecoration.LineThrough else null,
                )
                Text(
                    rows.joinToString(" · ") { sizePrice(sizes, it.size, it.price, it.available) },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (soldOut) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                    fontWeight = if (soldOut) FontWeight.Normal else FontWeight.Medium,
                )
                if (soldOut) Text("Tạm hết", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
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
    val thread = rememberThread(nav) { reviews.loader.load(refresh = true) }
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
            AppCard(Modifier.fillMaxWidth().padding(start = gutter, end = gutter, top = 12.dp)) {
                Column(Modifier.padding(gutter), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(f.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    if (low != null && high != null) {
                        Text(
                            if (low == high) formatPrice(low) else "${formatPrice(low)} – ${formatPrice(high)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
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
                    OutlinedButton(
                        onClick = { reviews.edit() },
                        Modifier.padding(top = 4.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Filled.Star, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.tertiary)
                        Spacer(Modifier.width(8.dp))
                        Text("Đánh giá món")
                    }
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
        items(byStore, key = { it.first().store.id }) { offers ->
            OfferRow(offers, d.sizes, Modifier.animateItem()) { nav.go("store/${offers.first().store.id}") }
        }
        item { SectionTitle("Đánh giá món") }
        item { ReviewList(reviews, thread) }
        item { Spacer(Modifier.height(24.dp)) }
    }
    ReviewDialogs(reviews, nav)
    ThreadDialogs(thread)
}

@Composable
private fun OfferRow(offers: List<Offer>, sizes: Map<String, String>, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val s = offers.first().store
    AppCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().padding(horizontal = gutter, vertical = 5.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NetImage(s.images.firstOrNull(), Modifier.size(64.dp.scaled).clip(RoundedCornerShape(12.dp)))
            Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    listOfNotNull(s.name, Local.myPlace?.distanceTo(s)?.let(::formatDistance)).joinToString(" · "),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    offers.joinToString(" · ") { sizePrice(sizes, it.size, it.price, it.available) },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                )
                OpenBadge(s)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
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
private fun ReviewList(reviews: Reviews, thread: Thread) {
    var limit by remember { mutableIntStateOf(10) }
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = gutter), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when (val state = reviews.loader.state) {
            Load.Loading -> Loading(Modifier.height(64.dp))
            is Load.Err -> ErrorState(state.message) { reviews.loader.load() }
            is Load.Ok -> {
                if (state.data.isEmpty()) Text("Chưa có đánh giá. Hãy chia sẻ trải nghiệm của bạn.", color = c.onSurfaceVariant)
                else RatingLine(state.data.map { it.score }.average(), state.data.size)
                val sorted = state.data.sortedByDescending { it.userId == Local.session?.userId }
                val me = Local.session?.userId
                sorted.take(limit).forEach { review ->
                    val own = review.userId == me
                    // react + trả lời 1 lớp như bình luận bài đăng (Thread.kt)
                    val path = "/${reviews.kind}s/${reviews.id}/reviews/${review.id}"
                    AppCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Avatar(review.avatar, review.author ?: "?", Modifier.size(36.dp))
                                Text(
                                    if (own) "Đánh giá của bạn" else review.author ?: "Tài khoản đã xoá",
                                    Modifier.weight(1f).padding(horizontal = 10.dp),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    for (s in 1..5) {
                                        Icon(
                                            Icons.Filled.Star,
                                            null,
                                            Modifier.size(14.dp),
                                            tint = if (s <= review.score) c.tertiary else c.outlineVariant,
                                        )
                                    }
                                    Spacer(Modifier.width(4.dp))
                                    Text("${review.score}/5 sao", style = MaterialTheme.typography.labelMedium, color = c.tertiary, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            review.comment?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                            if (review.images.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                review.images.forEachIndexed { i, url -> NetImage(url, Modifier.size(96.dp.scaled).clip(RoundedCornerShape(12.dp)), "Ảnh đánh giá ${i + 1}") }
                            }
                            val name = if (own) "bạn" else review.author ?: "đánh giá"
                            ReactionBar(
                                review.reactions, review.reactionCount, review.myReaction, thread.reacting == path,
                                onReact = { thread.react(path, it) }, onReply = { thread.write("Trả lời $name", "$path/replies") },
                            ) {
                                if (own) {
                                    TextButton(onClick = reviews::edit) { Text("Sửa") }
                                    TextButton(onClick = { reviews.deleting = review }) { Text("Xoá", color = c.error) }
                                }
                            }
                        }
                    }
                    review.replies.forEach { r ->
                        val at = "$path/replies/${r.id}"
                        CommentRow(
                            r, reply = true, own = r.userId == me, canDelete = r.userId == me || Local.session?.isAdmin == true,
                            reacting = thread.reacting == at,
                            onReact = { thread.react(at, it) },
                            onReply = { thread.write("Trả lời ${r.author ?: "bình luận"}", "$path/replies", r.author) },
                            onEdit = { thread.edit("Sửa trả lời", at, r) },
                            onDelete = { thread.delete(at, "Xoá trả lời?", "Trả lời và ảnh kèm theo sẽ bị xoá.") },
                        )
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
                reviews.loader.load(refresh = true)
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
                        reviews.loader.load(refresh = true)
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
    val c = MaterialTheme.colorScheme
    ModalBottomSheet(onDismissRequest = { if (!busy) onDismiss() }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        // Sheet tự đẩy lên trên bàn phím; nội dung phải cuộn được vì bàn phím mở thì không đủ chỗ:
        // không cuộn thì nút Gửi bị che một nửa, bấm vào chỉ đóng sheet và mất đánh giá đang viết
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = gutter).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Đánh giá $title", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Row(Modifier.selectableGroup()) {
                for (i in 1..5) {
                    val active = i <= stars
                    val scale by animateFloatAsState(
                        if (i == stars) 1.2f else 1f,
                        spring(dampingRatio = Spring.DampingRatioHighBouncy, stiffness = Spring.StiffnessMedium),
                        label = "starScale",
                    )
                    IconButton(
                        enabled = !busy,
                        onClick = { stars = i },
                        modifier = Modifier.size(48.dp).semantics {
                            contentDescription = "$i sao"; selected = i == stars
                        },
                    ) {
                        Icon(
                            Icons.Filled.Star,
                            null,
                            Modifier.size(34.dp).graphicsLayer { scaleX = scale; scaleY = scale },
                            tint = if (active) c.tertiary else c.outline,
                        )
                    }
                }
            }
            Text(if (stars == 0) "Chạm để chọn số sao" else "Bạn chọn $stars/5 sao", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            OutlinedTextField(
                value = comment,
                onValueChange = { if (it.length <= 1000) comment = it },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Nhận xét (không bắt buộc)") },
                supportingText = { Text("${comment.length}/1000") },
                minLines = 3,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = c.surfaceContainerLowest,
                    unfocusedContainerColor = c.surfaceContainerLow,
                ),
            )
            Text("Ảnh món / quán (không bắt buộc)", style = MaterialTheme.typography.labelLarge)
            val uploading = ImagePicker(images, { images = it }, max = 5, enabled = !busy)
            error?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = c.error) }
            GradientButton(
                text = if (existing == null) "Gửi đánh giá" else "Lưu đánh giá",
                enabled = stars > 0 && !uploading,
                busy = busy,
                onClick = {
                    busy = true; error = null
                    scope.launch {
                        try { onSave(stars, comment, images) }
                        catch (e: CancellationException) { throw e }
                        catch (e: Exception) { error = errorText(e) }
                        finally { busy = false }
                    }
                },
            )
            TextButton(enabled = !busy, onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Huỷ") }
        }
    }
}
