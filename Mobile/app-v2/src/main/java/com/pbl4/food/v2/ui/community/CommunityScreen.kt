package com.pbl4.food.v2.ui.community

import com.pbl4.food.v2.ui.i18n.translatedText
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.Dp
import com.pbl4.food.v2.ui.components.scaled
import com.pbl4.food.v2.ui.components.ColorIcon
import com.pbl4.food.v2.ui.components.BumpScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.pbl4.food.v2.ui.i18n.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import com.pbl4.food.v2.R
import com.pbl4.food.v2.ui.common.RemoteImage
import com.pbl4.food.v2.ui.common.agoText
import com.pbl4.food.v2.ui.components.Avatar
import com.pbl4.food.v2.ui.components.BumpBottomNav
import com.pbl4.food.v2.ui.components.BumpDialog
import com.pbl4.food.v2.ui.components.BumpHeader
import com.pbl4.food.v2.ui.components.BumpIcons
import com.pbl4.food.v2.ui.components.BumpTab
import com.pbl4.food.v2.ui.components.BumpTextField
import com.pbl4.food.v2.ui.components.FoodSticker
import com.pbl4.food.v2.ui.components.HeaderAction
import com.pbl4.food.v2.ui.components.StampFrame
import com.pbl4.food.v2.ui.components.handBorder
import com.pbl4.food.v2.ui.components.paperGrain
import com.pbl4.food.v2.ui.theme.BumpTheme

/** 3 nút cảm xúc của app (người dùng chốt 13/11): tim = love, ớt = wow, ngón cái = like (API PUT /posts/:id/reaction). */
enum class Reaction(val api: String, val label: Int) {
    Love("love", R.string.reaction_love),
    Chili("wow", R.string.reaction_chili),
    Like("like", R.string.reaction_like),
    ;

    companion object {
        fun ofApi(type: String?): Reaction? = entries.firstOrNull { it.api == type }
    }
}

/** API chưa trả mã ngôn ngữ nội dung; chú thích và bình luận hiện được coi là nguồn tiếng Việt. */
@Immutable
data class FeedPost(
    val id: String,
    val author: String,
    val avatarUrl: String?,
    val createdAtMillis: Long?,
    val imageUrl: String?,
    val caption: String?,
    /** số lượt theo loại API ("love" -> 3) */
    val reactions: Map<String, Int>,
    val myReaction: String?,
    val commentCount: Int,
)

@Immutable
data class CommentItem(val id: String, val author: String, val avatarUrl: String?, val text: String)

/**
 * Trang 12 — Cộng đồng (mockup bump-dot-C.png, khung phải). Bảng tin: mỗi bài là thẻ kem viền mực: tác giả + thời gian,
 * ảnh trong tem vàng nghệ nghiêng nhẹ, chú thích chữ nghiêng, 3 nút cảm xúc (nút đã chọn tô màu) + số bình luận.
 * Bấm bài -> [PostDetailScreen] (giống phần dưới mockup: bình luận trên nền chàm + ô nhập). Header: ☰ / "Cộng đồng" /
 * bút chì (đăng bài). Thanh dưới: tab chat sáng.
 */
@Composable
fun CommunityScreen(
    posts: List<FeedPost>,
    loading: Boolean,
    errorRes: Int?,
    onMenu: () -> Unit,
    onCreate: () -> Unit,
    onOpen: (FeedPost) -> Unit,
    onReact: (FeedPost, Reaction) -> Unit,
    onSelectTab: (BumpTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = BumpTheme.colors
    BoxWithConstraints(modifier.fillMaxSize()) {
        val w = maxWidth
        val side = max(w * 0.05f, 16.dp)
        Scaffold(
            containerColor = c.paper,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                BumpHeader(
                    title = stringResource(R.string.community_title),
                    start = HeaderAction(BumpIcons.Menu, stringResource(R.string.cd_menu), onMenu),
                    end = listOf(HeaderAction(BumpIcons.Pencil, stringResource(R.string.cd_create_post), onCreate)),
                )
            },
            bottomBar = { BumpBottomNav(selected = BumpTab.Chat, onSelect = onSelectTab) },
        ) { inner ->
            Box(Modifier.padding(inner).fillMaxSize().paperGrain(c.ink, seed = 121)) {
                when {
                    loading && posts.isEmpty() -> CircularProgressIndicator(color = c.turmeric, modifier = Modifier.align(Alignment.Center))
                    errorRes != null && posts.isEmpty() -> CenterText(stringResource(errorRes))
                    // mockup bump-man-thieu-5 "Cộng đồng trống": 2 bong bóng chat lòng kem, câu, nút "Viết bài đầu tiên"
                    posts.isEmpty() -> com.pbl4.food.v2.ui.components.EmptyState(
                        text = stringResource(R.string.community_empty),
                        picture = { com.pbl4.food.v2.ui.components.ColorIcon(BumpIcons.ChatDouble, w * 0.7f, fill = c.paper) },
                        buttonText = stringResource(R.string.community_write_first),
                        onButton = onCreate,
                    )
                    else -> {
                        val listState = androidx.compose.foundation.lazy.rememberLazyListState()
                        // bài đầu đổi (vừa đăng bài mới) và đang ở gần đầu danh sách: cuộn lên để thấy bài mới
                        androidx.compose.runtime.LaunchedEffect(posts.first().id) {
                            if (listState.firstVisibleItemIndex <= 1) listState.scrollToItem(0)
                        }
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(horizontal = side, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            items(posts, key = { it.id }) { post ->
                                PostCard(post, onReact = { onReact(post, it) }, modifier = Modifier.clickable(role = Role.Button) { onOpen(post) })
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Chi tiết bài (phần dưới mockup Trang 12): thẻ bài + bình luận dạng bong bóng kem trên nền chàm + ô nhập dính đáy
 * (không chữ gợi ý, spec 1.11) với nút gửi vàng nghệ.
 */
@Composable
fun PostDetailScreen(
    post: FeedPost,
    comments: List<CommentItem>,
    sending: Boolean,
    errorRes: Int?,
    onBack: () -> Unit,
    onReact: (Reaction) -> Unit,
    onSend: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** Bài của mình: hiện bút chì trên header, mở hộp sửa caption (PUT /posts/:id). null = bài người khác. */
    onEditCaption: ((String) -> Unit)? = null,
) {
    val c = BumpTheme.colors
    var draft by rememberSaveable(post.id) { mutableStateOf("") }
    var editing by rememberSaveable(post.id) { mutableStateOf<String?>(null) }
    editing?.let { text ->
        BumpDialog(
            title = stringResource(R.string.post_edit),
            onDismiss = { editing = null },
            confirmText = stringResource(R.string.settings_save),
            onConfirm = { onEditCaption?.invoke(text); editing = null },
            dismissText = stringResource(R.string.common_cancel),
        ) {
            BumpTextField(text, { editing = it.take(1000) }, Modifier.fillMaxWidth(), placeholder = stringResource(R.string.community_caption))
        }
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val side = max(maxWidth * 0.05f, 16.dp)
        val bw = maxWidth
        Scaffold(
            containerColor = c.indigo,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                BumpHeader(
                    title = stringResource(R.string.community_title),
                    start = HeaderAction(BumpIcons.Back, stringResource(R.string.cd_back), onBack),
                    end = listOfNotNull(onEditCaption?.let {
                        HeaderAction(BumpIcons.Pencil, stringResource(R.string.post_edit), onClick = { editing = post.caption.orEmpty() })
                    }),
                )
            },
            bottomBar = {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(c.indigo)
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = side, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val send = { if (draft.isNotBlank() && !sending) { onSend(draft.trim()); draft = "" } }
                    BumpTextField(
                        draft, { draft = it }, Modifier.weight(1f),
                        placeholder = stringResource(R.string.community_comment_hint),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { send() }),
                        seed = 122,
                        height = bw * 0.13f,
                        textStyle = scaled(BumpScale.sp(0.055f, 18f, 22f), FontWeight.SemiBold),
                        shape = RoundedCornerShape(50),
                    )
                    Box(
                        Modifier.size(max(bw * 0.12f, 48.dp)).clip(CircleShape).clickable(enabled = !sending, role = Role.Button) { send() },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (sending) CircularProgressIndicator(color = c.turmeric, modifier = Modifier.size(24.dp))
                        else ColorIcon(BumpIcons.Send, bw * 0.1f, fill = c.turmeric, contentDescription = stringResource(R.string.cd_send_comment))
                    }
                }
            },
        ) { inner ->
            val w = bw
            LazyColumn(
                Modifier.padding(inner).fillMaxSize(),
                contentPadding = PaddingValues(bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Box(Modifier.fillMaxWidth().background(c.paper).paperGrain(c.ink, seed = 123).padding(horizontal = side, vertical = 14.dp)) {
                        PostCard(post, onReact = onReact)
                    }
                }
                errorRes?.let { item { Text(stringResource(it), style = BumpTheme.typography.label, color = c.paper, modifier = Modifier.padding(horizontal = side)) } }
                items(comments, key = { it.id }) { comment -> CommentBubble(comment, w, Modifier.padding(horizontal = side)) }
            }
        }
    }
}

@Composable
private fun PostCard(post: FeedPost, onReact: (Reaction) -> Unit, modifier: Modifier = Modifier) {
    val c = BumpTheme.colors
    val shape = BumpTheme.shapes.card
    Box(modifier.fillMaxWidth()) {
        val w = BumpScale.w().dp // số 0,13W / 0,6W / 0,7W của SUA-LAN-2 tính theo bề ngang MÀN HÌNH (trước dùng bề ngang thẻ ≈ 0,9W nên nhỏ đi 10%)
        Column(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(c.paper)
                .handBorder(c.ink, shape, seed = post.id.hashCode())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Avatar(post.author, BumpScale.dp(0.11f, 40f, 52f), image = post.avatarUrl?.let { url -> { RemoteImage(url, null, Modifier.fillMaxSize()) } })
                Column {
                    Text(post.author, style = scaled(BumpScale.sp(0.06f, 20f, 24f), FontWeight.Bold), color = c.ink)
                    Text(agoText(post.createdAtMillis), style = scaled(BumpScale.small(), FontWeight.Normal), color = c.ink.copy(alpha = 0.7f))
                }
            }
            // khung tem vàng nghệ dọc (asset-frame.png hình 1), ảnh lấp hết lòng khung
            StampFrame(c.turmeric, Modifier.width(w * 0.7f), tilt = -1.5f) {
                Box(Modifier.fillMaxSize().background(c.paper), contentAlignment = Alignment.Center) {
                    if (post.imageUrl != null) RemoteImage(post.imageUrl, stringResource(R.string.cd_post_photo, post.author), Modifier.fillMaxSize())
                    // chưa có ảnh thật: sticker món to trên nền giấy (SUA-LAN-2), không còn ô xanh rêu có icon bát
                    else FoodSticker("", size = w * 0.6f, food = "banh_xeo")
                }
            }
            post.caption?.let {
                Text(translatedText(it), style = BumpTheme.typography.body.copy(fontStyle = FontStyle.Italic), color = c.ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            // 3 hình cảm xúc 0,13W, căn giữa, cách nhau 0,08W, không nền tròn; KHÔNG có số bình luận (mockup không có)
            // hộp bấm rộng 1,25 × hình -> trừ phần thừa 0,25 × 0,13W để khe giữa 2 HÌNH đúng 0,08W
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(w * 0.08f - w * 0.13f * 0.25f)) {
                ReactionButton(Reaction.Love, post, onReact, w) {
                    ColorIcon(BumpIcons.Heart, it, fill = c.brick)
                }
                ReactionButton(Reaction.Chili, post, onReact, w) {
                    Image(painterResource(R.drawable.ic_chili), contentDescription = null, modifier = Modifier.size(it)) // lượt C
                }
                ReactionButton(Reaction.Like, post, onReact, w) {
                    Image(painterResource(R.drawable.ic_thumb_up), contentDescription = null, modifier = Modifier.size(it)) // lượt C
                }
            }
        }
    }
}

/**
 * Nút cảm xúc: hình màu 0,13W, chưa chọn độ đậm 100%; đã chọn to lên 1,1 lần kèm vòng vàng nhạt mờ phía sau.
 * Không hiện số (mockup không có; số vẫn đọc cho trình đọc màn hình).
 */
@Composable
private fun ReactionButton(reaction: Reaction, post: FeedPost, onReact: (Reaction) -> Unit, w: Dp, image: @Composable (Dp) -> Unit) {
    val c = BumpTheme.colors
    val mine = post.myReaction == reaction.api
    val count = post.reactions[reaction.api] ?: 0
    val description = stringResource(reaction.label)
    val size = w * 0.13f
    Box(
        Modifier
            .size(max(size * 1.25f, 48.dp))
            .clip(CircleShape)
            .clickable(role = Role.Button) { onReact(reaction) }
            .semantics(mergeDescendants = true) { contentDescription = "$description $count" },
        contentAlignment = Alignment.Center,
    ) {
        if (mine) Box(Modifier.size(size * 1.25f).background(c.sun.copy(alpha = 0.35f), CircleShape))
        image(if (mine) size * 1.1f else size)
    }
}

/** Bình luận: ảnh đại diện 0,11W + bong bóng kem chữ hẹp 0,055W (bỏ dòng tên như mockup). */
@Composable
private fun CommentBubble(comment: CommentItem, w: Dp, modifier: Modifier = Modifier) {
    val c = BumpTheme.colors
    val text = translatedText(comment.text)
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Avatar(comment.author, w * 0.11f, image = comment.avatarUrl?.let { url -> { RemoteImage(url, null, Modifier.fillMaxSize()) } })
        Box(
            Modifier
                .clip(RoundedCornerShape(50))
                .background(c.paper)
                .semantics(mergeDescendants = true) { contentDescription = comment.author + ": " + text }
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(text, style = scaled(BumpScale.sp(0.055f, 18f, 22f), FontWeight.SemiBold), color = c.ink)
        }
    }
}

@Composable
private fun CenterText(text: String) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, style = BumpTheme.typography.body, color = BumpTheme.colors.ink, textAlign = TextAlign.Center)
    }
}

// ---------- dữ liệu giả cho @Preview và màn debug ----------

internal val PreviewFeed = listOf(
    FeedPost("a", "Thảo", null, System.currentTimeMillis() - 2 * 3_600_000L, null, "Bánh xèo miền Trung ngon xuất sắc", mapOf("love" to 12, "wow" to 3, "like" to 5), "love", 2),
    FeedPost("b", "Minh Anh", null, System.currentTimeMillis() - 26 * 3_600_000L, null, "Bún bò mụ Rơi, cay đã đời", mapOf("like" to 4), null, 0),
)

internal val PreviewComments = listOf(
    CommentItem("1", "Lan", null, "Quán này ở đâu vậy?"),
    CommentItem("2", "Huy", null, "Mình cũng muốn thử"),
)

@Preview(name = "12 · Bảng tin · 393×852", widthDp = 393, heightDp = 852)
@Composable
private fun CommunityPreview() = BumpTheme { CommunityScreen(PreviewFeed, false, null, {}, {}, {}, { _, _ -> }, {}) }

@Preview(name = "12 · Bảng tin · nhỏ 360×640", widthDp = 360, heightDp = 640)
@Composable
private fun CommunityPreviewSmall() = BumpTheme { CommunityScreen(PreviewFeed, false, null, {}, {}, {}, { _, _ -> }, {}) }

@Preview(name = "12 · Chi tiết bài · 393×852", widthDp = 393, heightDp = 852)
@Composable
private fun PostDetailPreview() = BumpTheme { PostDetailScreen(PreviewFeed[0], PreviewComments, false, null, {}, {}, {}) }

@Preview(name = "12 · Chi tiết bài · cỡ chữ 1,3", widthDp = 393, heightDp = 852, fontScale = 1.3f)
@Composable
private fun PostDetailPreviewFont() = BumpTheme { PostDetailScreen(PreviewFeed[0], PreviewComments, false, null, {}, {}, {}) }

@Preview(name = "12 · Trống · tiếng Anh", locale = "en", widthDp = 393, heightDp = 852)
@Composable
private fun CommunityPreviewEmpty() = BumpTheme { CommunityScreen(emptyList(), false, null, {}, {}, {}, { _, _ -> }, {}) }
