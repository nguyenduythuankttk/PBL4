package com.pbl4.food.v2.ui.community

import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.ThumbUp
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
import androidx.compose.ui.res.stringResource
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
                    posts.isEmpty() -> CenterText(stringResource(R.string.community_empty))
                    else -> LazyColumn(
                        contentPadding = PaddingValues(horizontal = side, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        items(posts, key = { it.id }) { post ->
                            PostCard(post, onReact = { onReact(post, it) }, onComments = { onOpen(post) }, modifier = Modifier.clickable(role = Role.Button) { onOpen(post) })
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
) {
    val c = BumpTheme.colors
    var draft by rememberSaveable(post.id) { mutableStateOf("") }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val side = max(maxWidth * 0.05f, 16.dp)
        Scaffold(
            containerColor = c.indigo,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                BumpHeader(
                    title = stringResource(R.string.community_title),
                    start = HeaderAction(BumpIcons.Back, stringResource(R.string.cd_back), onBack),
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
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { send() }),
                        seed = 122,
                    )
                    Box(
                        Modifier.size(48.dp).clip(CircleShape).clickable(enabled = !sending, role = Role.Button) { send() },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (sending) CircularProgressIndicator(color = c.turmeric, modifier = Modifier.size(24.dp))
                        else Icon(painterResource(BumpIcons.Send), contentDescription = stringResource(R.string.cd_send_comment), tint = c.turmeric, modifier = Modifier.size(30.dp))
                    }
                }
            },
        ) { inner ->
            LazyColumn(
                Modifier.padding(inner).fillMaxSize(),
                contentPadding = PaddingValues(horizontal = side, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item { PostCard(post, onReact = onReact, onComments = {}) }
                errorRes?.let { item { Text(stringResource(it), style = BumpTheme.typography.label, color = c.paper) } }
                items(comments, key = { it.id }) { comment -> CommentBubble(comment) }
            }
        }
    }
}

@Composable
private fun PostCard(post: FeedPost, onReact: (Reaction) -> Unit, onComments: () -> Unit, modifier: Modifier = Modifier) {
    val c = BumpTheme.colors
    val shape = BumpTheme.shapes.card
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val w = maxWidth
        Column(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(c.paper)
                .handBorder(c.ink, shape, seed = post.id.hashCode())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Avatar(post.author, 40.dp, image = post.avatarUrl?.let { url -> { RemoteImage(url, null, Modifier.fillMaxSize()) } })
                Column {
                    Text(post.author, style = BumpTheme.typography.heading, color = c.ink)
                    Text(agoText(post.createdAtMillis), style = BumpTheme.typography.caption, color = c.ink.copy(alpha = 0.7f))
                }
            }
            StampFrame(c.turmeric, Modifier.fillMaxWidth().padding(horizontal = 6.dp), tilt = -1.5f) {
                Box(Modifier.fillMaxSize().background(c.moss), contentAlignment = Alignment.Center) {
                    if (post.imageUrl != null) RemoteImage(post.imageUrl, stringResource(R.string.cd_post_photo, post.author), Modifier.fillMaxSize())
                    else FoodSticker("", size = (w * 0.45f).coerceIn(120.dp, 220.dp))
                }
            }
            post.caption?.let {
                Text(it, style = BumpTheme.typography.body.copy(fontStyle = FontStyle.Italic), color = c.ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // tim: icon vẽ tay tô đỏ gạch; ớt: tranh nguyên liệu ing_ot; ngón cái: CHƯA có tài nguyên (icon hệ thống)
                ReactionButton(Reaction.Love, post, onReact) {
                    Icon(painterResource(BumpIcons.Heart), contentDescription = null, tint = c.brick, modifier = Modifier.fillMaxSize())
                }
                ReactionButton(Reaction.Chili, post, onReact) {
                    Image(painterResource(R.drawable.ing_ot), contentDescription = null, modifier = Modifier.fillMaxSize())
                }
                ReactionButton(Reaction.Like, post, onReact) {
                    Icon(Icons.Filled.ThumbUp, contentDescription = null, tint = c.turmeric, modifier = Modifier.fillMaxSize())
                }
                Box(Modifier.weight(1f))
                Row(
                    Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onComments).padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(painterResource(BumpIcons.Chat), contentDescription = null, tint = c.ink, modifier = Modifier.size(24.dp))
                    Text(" ${post.commentCount}", style = BumpTheme.typography.label, color = c.ink)
                }
            }
        }
    }
}

/**
 * Nút cảm xúc to như mockup (52dp), KHÔNG hiện số lượt (mockup không có; số vẫn đọc cho trình đọc màn hình).
 * Nút mình đã chọn có nền tròn vàng tươi.
 */
@Composable
private fun ReactionButton(reaction: Reaction, post: FeedPost, onReact: (Reaction) -> Unit, image: @Composable () -> Unit) {
    val c = BumpTheme.colors
    val mine = post.myReaction == reaction.api
    val count = post.reactions[reaction.api] ?: 0
    val description = stringResource(reaction.label)
    Box(
        Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(if (mine) c.sun.copy(alpha = 0.55f) else Color.Transparent)
            .clickable(role = Role.Button) { onReact(reaction) }
            .semantics(mergeDescendants = true) { contentDescription = "$description $count" }
            .padding(8.dp),
        contentAlignment = Alignment.Center,
    ) { image() }
}

/** Bình luận: ảnh đại diện + bong bóng kem chữ đen mực trên nền chàm. */
@Composable
private fun CommentBubble(comment: CommentItem) {
    val c = BumpTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Avatar(comment.author, 36.dp, image = comment.avatarUrl?.let { url -> { RemoteImage(url, null, Modifier.fillMaxSize()) } })
        Column(
            Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(c.paper)
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Text(comment.author, style = BumpTheme.typography.caption, color = c.moss)
            Text(comment.text, style = BumpTheme.typography.body, color = c.ink)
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
