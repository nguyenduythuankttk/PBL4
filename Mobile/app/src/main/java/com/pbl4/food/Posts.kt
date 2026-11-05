@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.pbl4.food

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min

// ================= Bài đăng: chồng thẻ kiểu Tinder =================

private val ChatIcon = icon("Chat", "M20,2H4c-1.1,0 -2,0.9 -2,2v18l4,-4h14c1.1,0 2,-0.9 2,-2V4c0,-1.1 -0.9,-2 -2,-2zM20,16H6l-2,2V4h16v12z")

/** "❤️😆 12 · 3 bình luận" */
private fun summary(p: Post): String = listOfNotNull(
    reactionSummary(p.reactions, p.reactionCount),
    if (p.commentCount == 0) null else "${p.commentCount} bình luận",
).joinToString(" · ").ifEmpty { "Chưa có ai thả react" }

/** Chồng thẻ: tải từng trang GET /posts (mới nhất trước), còn ít thẻ thì tải trước trang sau */
private class Deck(val generation: Long) {
    val cards = mutableStateListOf<Post>()
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var done by mutableStateOf(false)
        private set
    private var page = 1
    private val seen = HashSet<String>() // bài mới đăng chen vào đầu làm trang sau lặp lại bài đã tải
    val empty get() = seen.isEmpty()

    fun more(scope: CoroutineScope) {
        if (loading || done) return
        loading = true
        error = null
        scope.launch {
            try {
                val p = Api.posts(page)
                page++
                cards += p.items.filter { seen.add(it.id) }
                done = p.items.isEmpty() || seen.size >= p.total
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) { error = errorText(e)
            } finally { loading = false }
        }
    }

    fun remove(id: String) {
        cards.removeAll { it.id == id }
    }

    fun update(post: Post) {
        val i = cards.indexOfFirst { it.id == post.id }
        if (i >= 0) cards[i] = post
    }
}

/**
 * Chồng thẻ sống suốt lúc app chạy: mở bình luận rồi quay lại vẫn ở đúng thẻ đang xem.
 * Đổi tài khoản thì tạo mới (my_reaction khác); gán null để tải lại từ bài mới nhất.
 */
private var savedDeck: Deck? = null

private fun currentDeck(): Deck =
    savedDeck?.takeIf { it.generation == Local.sessionGeneration } ?: Deck(Local.sessionGeneration).also { savedDeck = it }

@Composable
fun PostsScreen(nav: Nav) {
    val scope = rememberCoroutineScope()
    var deck by remember { mutableStateOf(currentDeck()) }
    LaunchedEffect(deck, deck.cards.size) { if (deck.cards.size < 3) deck.more(scope) }
    var width by remember { mutableFloatStateOf(1f) }
    val top = deck.cards.firstOrNull()
    val offset = remember(top?.id) { Animatable(Offset.Zero, Offset.VectorConverter) }

    // vuốt phải = thả tim, vuốt trái = bỏ qua; thẻ bay khỏi màn rồi mới bỏ khỏi chồng
    fun swipe(post: Post, love: Boolean) = scope.launch {
        offset.animateTo(Offset(if (love) width * 1.5f else -width * 1.5f, offset.value.y), tween(250))
        deck.remove(post.id)
        if (!love || post.myReaction == "love") return@launch
        if (Local.session == null) return@launch Local.notify("Đăng nhập để thả tim bài đăng nhé.")
        try { Api.react(post.id, "love") } catch (e: CancellationException) { throw e } catch (e: Exception) { Local.notify(errorText(e)) }
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Cộng đồng", fontWeight = FontWeight.Bold) },
            actions = {
                IconButton(onClick = { savedDeck = null; deck = currentDeck() }) { Icon(Icons.Filled.Refresh, "Tải lại từ bài mới nhất") }
                IconButton(onClick = { if (loginFirst(nav, "đăng bài")) nav.go("newpost") }) { Icon(Icons.Filled.Add, "Đăng bài") }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        )
    }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = gutter, vertical = 8.dp).onSizeChanged { width = it.width.toFloat() }) {
                val err = deck.error
                when {
                    top != null -> {
                        // thẻ kế nằm dưới, to dần lên khi kéo thẻ trên ra
                        deck.cards.getOrNull(1)?.let { next ->
                            PostCard(next, Modifier.fillMaxSize().graphicsLayer {
                                scaleX = 0.94f + 0.06f * min(1f, abs(offset.value.x) / width * 2)
                                scaleY = scaleX
                            })
                        }
                        val current by rememberUpdatedState(top)
                        Box(
                            Modifier.fillMaxSize()
                                .graphicsLayer {
                                    translationX = offset.value.x
                                    translationY = offset.value.y
                                    rotationZ = offset.value.x / width * 12f
                                }
                                .pointerInput(top.id) {
                                    detectDragGestures(
                                        onDragEnd = {
                                            if (abs(offset.value.x) > width / 3) swipe(current, offset.value.x > 0)
                                            else scope.launch { offset.animateTo(Offset.Zero, spring()) }
                                        },
                                        onDragCancel = { scope.launch { offset.animateTo(Offset.Zero, spring()) } },
                                    ) { change, drag ->
                                        change.consume()
                                        scope.launch { offset.snapTo(offset.value + drag) }
                                    }
                                },
                        ) {
                            PostCard(top, Modifier.fillMaxSize()) { nav.go("post/${top.id}") }
                            Stamp("❤️", Modifier.align(Alignment.TopStart)) { offset.value.x / width * 3 }
                            Stamp("✕", Modifier.align(Alignment.TopEnd)) { -offset.value.x / width * 3 }
                        }
                    }
                    err != null -> ErrorState(err) { deck.more(scope) }
                    !deck.done -> Loading()
                    deck.empty -> EmptyState(ChatIcon, "Chưa có bài đăng nào", "Chia sẻ món ngon bạn vừa ăn để mọi người cùng xem.", actionLabel = "Đăng bài đầu tiên") {
                        if (loginFirst(nav, "đăng bài")) nav.go("newpost")
                    }
                    else -> EmptyState(ChatIcon, "Bạn đã xem hết bài đăng", "Quay lại sau để xem bài mới, hoặc xem lại từ đầu.", actionLabel = "Xem lại từ đầu") {
                        savedDeck = null
                        deck = currentDeck()
                    }
                }
            }
            if (top != null) Row(
                Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DeckButton(Icons.Filled.Close, "Bỏ qua", MaterialTheme.colorScheme.onSurfaceVariant) { swipe(top, false) }
                DeckButton(ChatIcon, "Xem bình luận", MaterialTheme.colorScheme.primary, 52.dp) { nav.go("post/${top.id}") }
                DeckButton(Icons.Filled.Favorite, "Thả tim", LoveRed) { swipe(top, true) }
            }
        }
    }
}

/** Nhãn hiện dần theo hướng kéo (alpha đọc trong lớp vẽ nên kéo không làm dựng lại cả màn) */
@Composable
private fun Stamp(text: String, modifier: Modifier, alpha: () -> Float) = Text(
    text,
    modifier.padding(24.dp).graphicsLayer {
        val a = alpha().coerceIn(0f, 1f)
        this.alpha = a
        val s = 0.75f + 0.25f * a
        scaleX = s
        scaleY = s
        rotationZ = if (text == "❤️") -12f else 12f
    },
    fontSize = 56.sp,
    color = Color.White,
)

@Composable
private fun DeckButton(icon: ImageVector, label: String, tint: Color, size: Dp = 64.dp, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.9f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "deckBtn",
    )
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 4.dp,
        modifier = Modifier.size(size).graphicsLayer { scaleX = scale; scaleY = scale },
    ) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, label, Modifier.size(size / 2), tint = tint) }
    }
}

/** Thẻ bài đăng: chạm mép trái/phải để xem ảnh trước/sau như Tinder, chạm giữa để mở bài */
@Composable
private fun PostCard(post: Post, modifier: Modifier = Modifier, onOpen: (() -> Unit)? = null) {
    var image by remember(post.id) { mutableIntStateOf(0) }
    val last = post.images.lastIndex
    val open by rememberUpdatedState(onOpen)
    Surface(modifier, shape = RoundedCornerShape(24.dp), shadowElevation = 4.dp) {
        Box(
            Modifier.fillMaxSize()
                .pointerInput(post.id) {
                    detectTapGestures { p ->
                        when {
                            p.x < size.width / 3f -> image = maxOf(image - 1, 0)
                            p.x > size.width * 2 / 3f -> image = minOf(image + 1, last)
                            else -> open?.invoke()
                        }
                    }
                }
                .semantics(mergeDescendants = true) {
                    onOpen?.let { onClick("Mở bài đăng") { it(); true } }
                    if (last > 0) customActions = listOf(
                        CustomAccessibilityAction("Ảnh trước") { image = maxOf(image - 1, 0); true },
                        CustomAccessibilityAction("Ảnh sau") { image = minOf(image + 1, last); true },
                    )
                },
        ) {
            NetImage(post.images.getOrNull(image), Modifier.fillMaxSize(), "Ảnh ${image + 1}/${post.images.size}")
            if (last > 0) Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                post.images.indices.forEach { i ->
                    val barColor by animateColorAsState(
                        Color.White.copy(alpha = if (i == image) 0.95f else 0.4f),
                        label = "storyBar",
                    )
                    Box(Modifier.weight(1f).height(3.dp).clip(CircleShape).background(barColor))
                }
            }
            Column(
                Modifier.align(Alignment.BottomStart).fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))))
                    .padding(start = gutter, end = gutter, top = 48.dp, bottom = 16.dp),
            ) {
                AuthorLine(post.author, post.avatar, post.createdAt, Color.White)
                post.caption?.let { Text(it, Modifier.padding(top = 8.dp), color = Color.White, maxLines = 3, overflow = TextOverflow.Ellipsis) }
                Text(summary(post), Modifier.padding(top = 8.dp), color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

// ================= Chi tiết bài: react + bình luận =================

@Composable
fun PostScreen(nav: Nav, id: String) {
    val data = rememberLoader(id) { Api.post(id).also { savedDeck?.update(it) } }
    when (val st = data.state) {
        Load.Loading -> Column {
            BackBar("Bài đăng", nav::back)
            Loading()
        }
        is Load.Err -> Column {
            BackBar("Bài đăng", nav::back)
            ErrorState(st.message) { data.load() }
        }
        is Load.Ok -> PostContent(nav, st.data)
    }
}

@Composable
private fun PostContent(nav: Nav, loaded: Post) {
    var post by remember(loaded) { mutableStateOf(loaded) }
    // đổi tài khoản thì tải lại để my_reaction của từng bình luận là của đúng người
    val comments = rememberLoader("comments:${post.id}:${Local.sessionGeneration}") { allPages { Api.comments(post.id, it) } }
    val scope = rememberCoroutineScope()
    val me = Local.session?.userId
    val admin = Local.session?.isAdmin == true // admin xoá được bài/bình luận của mọi người (kiểm duyệt)
    var reacting by remember { mutableStateOf(false) }
    var deletingPost by remember { mutableStateOf(false) }

    fun react(type: String?) {
        if (reacting || !loginFirst(nav, "thả react")) return
        reacting = true
        scope.launch {
            try { post = Api.react(post.id, type).also { savedDeck?.update(it) } }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { Local.notify(errorText(e)) }
            finally { reacting = false }
        }
    }

    // bình luận đổi thì tải lại danh sách và số bình luận (trên trang này lẫn thẻ trong chồng).
    // Chạy trong scope của trang: sheet / hộp xác nhận vừa đóng thì scope của chúng đã bị huỷ.
    // refresh: giữ danh sách cũ trên màn hình trong lúc tải để không nhảy về đầu trang
    val thread = rememberThread(nav) {
        comments.load(refresh = true)
        scope.launch { runCatching { Api.post(post.id) }.getOrNull()?.let { post = it; savedDeck?.update(it) } }
    }
    val list = "/posts/${post.id}/comments"

    LazyColumn(Modifier.fillMaxSize()) {
        item { Hero(post.images, post.author ?: "bài đăng", nav::back, null) }
        item {
            AppCard(Modifier.fillMaxWidth().padding(start = gutter, end = gutter, top = 12.dp)) {
                Column(Modifier.padding(gutter), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { AuthorLine(post.author, post.avatar, post.createdAt) }
                        if (post.userId == me || admin) IconButton(onClick = { deletingPost = true }) {
                            Icon(Icons.Filled.Delete, "Xoá bài đăng", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                    post.caption?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        reactions.forEach { r ->
                            val mine = post.myReaction == r.type
                            val count = post.reactions[r.type] ?: 0
                            val chipScale by animateFloatAsState(
                                if (mine) 1.06f else 1f,
                                spring(dampingRatio = Spring.DampingRatioHighBouncy, stiffness = Spring.StiffnessMedium),
                                label = "reactScale",
                            )
                            FilterChip(
                                selected = mine,
                                enabled = !reacting,
                                onClick = { react(if (mine) null else r.type) },
                                label = { Text("${r.emoji} $count") },
                                modifier = Modifier.graphicsLayer { scaleX = chipScale; scaleY = chipScale }
                                    .semantics { contentDescription = "${r.label}, $count lượt" + if (mine) ", bạn đã chọn" else "" },
                            )
                        }
                    }
                }
            }
        }
        item {
            SectionTitle("Bình luận (${post.commentCount})") {
                TextButton(onClick = { thread.write("Viết bình luận", list) }) { Text("Viết bình luận") }
            }
        }
        when (val st = comments.state) {
            Load.Loading -> item { Loading(Modifier.height(64.dp)) }
            is Load.Err -> item { ErrorState(st.message) { comments.load() } }
            is Load.Ok -> {
                if (st.data.isEmpty()) item {
                    Text("Chưa có bình luận. Hãy là người đầu tiên!", Modifier.padding(horizontal = gutter), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                // bình luận rồi tới các trả lời của nó (1 lớp); trả lời một trả lời vẫn vào cùng bình luận, kèm @tên
                st.data.forEach { root ->
                    val path = "$list/${root.id}"
                    (listOf(root) + root.replies).forEach { c ->
                        val reply = c !== root
                        val at = if (reply) "$path/replies/${c.id}" else path
                        item(key = c.id) {
                            CommentRow(
                                c, reply, own = c.userId == me, canDelete = c.userId == me || admin, reacting = thread.reacting == at,
                                Modifier.animateItem().padding(horizontal = gutter, vertical = 5.dp),
                                onReact = { thread.react(at, it) },
                                onReply = { thread.write("Trả lời ${c.author ?: "bình luận"}", "$path/replies", c.author.takeIf { reply }) },
                                onEdit = { thread.edit(if (reply) "Sửa trả lời" else "Sửa bình luận", at, c) },
                                onDelete = {
                                    thread.delete(
                                        at, if (c.userId == me) "Xoá ${if (reply) "trả lời" else "bình luận"}?" else "Xoá nội dung của ${c.author ?: "người này"}?",
                                        if (reply || c.replies.isEmpty()) "Nội dung và ảnh kèm theo sẽ bị xoá."
                                        else "Bình luận, ảnh kèm theo và ${c.replies.size} trả lời sẽ bị xoá.",
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    ThreadDialogs(thread)
    if (deletingPost) ConfirmDelete(
        if (post.userId == me) "Xoá bài đăng?" else "Xoá bài của ${post.author ?: "người này"}?",
        "Bài đăng, react và mọi bình luận sẽ bị xoá.", onDismiss = { deletingPost = false },
    ) {
        Api.deletePost(post.id)
        savedDeck?.remove(post.id)
        Local.notify("Đã xoá bài đăng.")
        nav.back()
    }
}

// ================= Đăng bài =================

@Composable
fun NewPostScreen(nav: Nav) {
    var caption by rememberSaveable { mutableStateOf("") }
    var images by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val c = MaterialTheme.colorScheme
    Scaffold(topBar = { BackBar("Đăng bài", nav::back) }) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(gutter),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(gutter), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Ảnh (1–10, ảnh đầu làm ảnh bìa của thẻ)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    val uploading = ImagePicker(images, { images = it }, max = 10, enabled = !busy)
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { if (it.length <= 1000) caption = it },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Bạn muốn chia sẻ gì? (không bắt buộc)") },
                        supportingText = { Text("${caption.length}/1000") },
                        minLines = 3,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = c.surfaceContainerLowest,
                            unfocusedContainerColor = c.surface,
                        ),
                    )
                    error?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = c.error) }
                    GradientButton(
                        text = "Đăng bài",
                        enabled = images.isNotEmpty() && !uploading,
                        busy = busy,
                        onClick = {
                            busy = true; error = null
                            scope.launch {
                                try {
                                    val p = Api.createPost(caption, images)
                                    savedDeck = null // tải lại để bài vừa đăng lên đầu chồng thẻ
                                    Local.notify("Đã đăng bài.")
                                    nav.replace("post/${p.id}")
                                } catch (e: CancellationException) { throw e
                                } catch (e: Exception) { error = errorText(e)
                                } finally { busy = false }
                            }
                        },
                    )
                }
            }
        }
    }
}
