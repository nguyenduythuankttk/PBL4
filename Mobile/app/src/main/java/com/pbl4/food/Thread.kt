@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.pbl4.food

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

// ================= React + trả lời 1 lớp kiểu Facebook: bình luận bài đăng và đánh giá quán/món =================

/** Các loại react server nhận (PUT .../reaction), theo thứ tự hiện trên app */
internal class Reaction(val type: String, val emoji: String, val label: String)

internal val reactions = listOf(
    Reaction("like", "👍", "Thích"), Reaction("love", "❤️", "Yêu thích"), Reaction("haha", "😆", "Haha"),
    Reaction("wow", "😮", "Wow"), Reaction("sad", "😢", "Buồn"), Reaction("angry", "😡", "Phẫn nộ"),
)

/** "2026-10-29T10:41:30.234+07:00" -> "5 phút trước"; quá 1 tuần thì hiện ngày */
internal fun timeAgo(iso: String): String = runCatching {
    val at = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).parse(iso.replace(Regex("""\.\d+"""), ""))!!
    val minutes = (System.currentTimeMillis() - at.time) / 60_000
    when {
        minutes < 1 -> "Vừa xong"
        minutes < 60 -> "$minutes phút trước"
        minutes < 24 * 60 -> "${minutes / 60} giờ trước"
        minutes < 7 * 24 * 60 -> "${minutes / (24 * 60)} ngày trước"
        else -> SimpleDateFormat("dd/MM/yyyy", Locale.US).format(at)
    }
}.getOrDefault(iso.take(16).replace('T', ' '))

/** "❤️😆 12": tối đa 3 loại nhiều nhất + tổng số lượt; chưa ai thả thì null */
internal fun reactionSummary(counts: Map<String, Int>, total: Int): String? =
    if (total == 0) null else counts.entries.sortedByDescending { it.value }.take(3)
        .joinToString("", postfix = " $total") { e -> reactions.firstOrNull { it.type == e.key }?.emoji.orEmpty() }

internal fun loginFirst(nav: Nav, why: String): Boolean {
    if (Local.session != null) return true
    nav.go("login")
    Local.notify("Đăng nhập để $why nhé.")
    return false
}

@Composable
internal fun AuthorLine(name: String?, avatar: String?, createdAt: String, color: Color = Color.Unspecified) =
    Row(verticalAlignment = Alignment.CenterVertically) {
        Avatar(avatar, name ?: "?", Modifier.size(36.dp))
        Column(Modifier.padding(start = 10.dp)) {
            Text(name ?: "Tài khoản đã xoá", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = color)
            Text(
                timeAgo(createdAt),
                style = MaterialTheme.typography.bodySmall,
                color = if (color == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else color.copy(alpha = 0.8f),
            )
        }
    }

/**
 * Thao tác trên 1 màn có bình luận hoặc đánh giá: react, trả lời, sửa, xoá.
 * path là đường dẫn API của mục: bình luận "/posts/1/comments/2", đánh giá "/stores/1/reviews/3",
 * trả lời "<mục cha>/replies/4". changed tải lại danh sách sau khi ghi; nó chạy trong scope của màn
 * vì scope của sheet/hộp thoại vừa đóng đã bị huỷ.
 */
@Stable
internal class Thread(private val nav: Nav, private val scope: CoroutineScope, val changed: () -> Unit) {
    /** Sheet viết: mới thì POST vào path, sửa (editing khác null) thì PUT path */
    class Draft(val title: String, val path: String, val editing: Comment?, val prefill: String)
    class Deleting(val path: String, val title: String, val text: String)

    var draft by mutableStateOf<Draft?>(null)
    var deleting by mutableStateOf<Deleting?>(null)
    var reacting by mutableStateOf<String?>(null) // path đang gửi react
        private set

    fun react(path: String, type: String?) {
        if (reacting != null || !loginFirst(nav, "thả react")) return
        reacting = path
        scope.launch {
            try {
                Api.reactAt(path, type)
                changed()
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) { Local.notify(errorText(e))
            } finally { reacting = null }
        }
    }

    /** Viết vào list (bình luận mới hoặc trả lời); trả lời một trả lời thì chèn sẵn @tên như Facebook, vẫn cùng 1 lớp */
    fun write(title: String, list: String, mention: String? = null) {
        if (loginFirst(nav, "bình luận")) draft = Draft(title, list, null, mention?.let { "@$it " }.orEmpty())
    }

    fun edit(title: String, path: String, c: Comment) {
        draft = Draft(title, path, c, "")
    }

    fun delete(path: String, title: String, text: String) {
        deleting = Deleting(path, title, text)
    }
}

@Composable
internal fun rememberThread(nav: Nav, changed: () -> Unit): Thread {
    val scope = rememberCoroutineScope()
    val latest by rememberUpdatedState(changed)
    return remember { Thread(nav, scope) { latest() } }
}

/** Sheet viết + hộp xác nhận xoá của thread, đặt 1 lần trong màn */
@Composable
internal fun ThreadDialogs(thread: Thread) {
    thread.draft?.let { d ->
        key(d) {
            CommentSheet(d.title, d.editing, d.prefill, onDismiss = { thread.draft = null }) { content, images ->
                Api.saveText(d.path, content, images, edit = d.editing != null)
                thread.draft = null
                Local.notify(if (d.editing != null) "Đã lưu." else "Đã gửi.")
                thread.changed()
            }
        }
    }
    thread.deleting?.let { d ->
        ConfirmDelete(d.title, d.text, onDismiss = { thread.deleting = null }) {
            Api.delete(d.path)
            thread.deleting = null
            Local.notify("Đã xoá.")
            thread.changed()
        }
    }
}

/** Số react + nút Thích, Trả lời (+ nút riêng của chủ mục), dùng cho bình luận, trả lời và đánh giá */
@Composable
internal fun ReactionBar(
    counts: Map<String, Int>, total: Int, mine: String?, reacting: Boolean,
    onReact: (String?) -> Unit, onReply: () -> Unit, more: @Composable () -> Unit = {},
) {
    reactionSummary(counts, total)?.let {
        Text(it, Modifier.semantics { contentDescription = "$total lượt react" }, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
        ReactButton(mine, enabled = !reacting, onReact)
        TextButton(onClick = onReply) { Text("Trả lời") }
        more()
    }
}

/** 1 bình luận hoặc 1 trả lời (reply = true: thụt vào dưới mục cha, chỉ 1 lớp) */
@Composable
internal fun CommentRow(
    c: Comment, reply: Boolean, own: Boolean, canDelete: Boolean, reacting: Boolean, modifier: Modifier = Modifier,
    onReact: (String?) -> Unit, onReply: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit,
) = AppCard(modifier.fillMaxWidth().padding(start = if (reply) 28.dp else 0.dp)) {
    Column(Modifier.padding(14.dp)) {
        AuthorLine(c.author, c.avatar, c.createdAt)
        Column(Modifier.padding(start = 46.dp, top = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            c.content?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            if (c.images.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                c.images.forEachIndexed { i, url -> NetImage(url, Modifier.size(96.dp.scaled).clip(RoundedCornerShape(12.dp)), "Ảnh ${i + 1}") }
            }
            ReactionBar(c.reactions, c.reactionCount, c.myReaction, reacting, onReact, onReply) {
                if (own) TextButton(onClick = onEdit) { Text("Sửa") }
                if (canDelete) TextButton(onClick = onDelete) { Text("Xoá", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

/** Chạm để mở 6 loại react; chọn lại đúng loại đang thả là bỏ react */
@Composable
internal fun ReactButton(mine: String?, enabled: Boolean, onReact: (String?) -> Unit) = Box {
    var open by remember { mutableStateOf(false) }
    val current = reactions.firstOrNull { it.type == mine }
    TextButton(enabled = enabled, onClick = { open = true }) {
        Text(
            current?.let { "${it.emoji} ${it.label}" } ?: "Thích",
            color = if (current != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
        Row(Modifier.padding(horizontal = 4.dp)) {
            reactions.forEach { r ->
                IconButton(
                    onClick = { open = false; onReact(if (r.type == mine) null else r.type) },
                    modifier = Modifier.semantics { contentDescription = r.label + if (r.type == mine) ", đang chọn, chạm để bỏ" else "" },
                ) { Text(r.emoji, fontSize = 24.sp) }
            }
        }
    }
}

/** Viết / sửa bình luận hoặc trả lời: chữ hoặc ảnh (tối đa 5), như đánh giá quán nhưng không chấm sao */
@Composable
internal fun CommentSheet(title: String, existing: Comment?, prefill: String, onDismiss: () -> Unit, onSave: suspend (String, List<String>) -> Unit) {
    var text by rememberSaveable(existing?.id) { mutableStateOf(existing?.content ?: prefill) }
    var images by rememberSaveable(existing?.id) { mutableStateOf(existing?.images.orEmpty()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val c = MaterialTheme.colorScheme
    ModalBottomSheet(onDismissRequest = { if (!busy) onDismiss() }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        // cuộn được như sheet đánh giá (Detail.kt): bàn phím mở thì không đủ chỗ cho cả nút Gửi
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = gutter).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = text,
                onValueChange = { if (it.length <= 1000) text = it },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Nội dung") },
                supportingText = { Text("${text.length}/1000") },
                minLines = 3,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = c.surfaceContainerLowest,
                    unfocusedContainerColor = c.surfaceContainerLow,
                ),
            )
            Text("Ảnh (không bắt buộc)", style = MaterialTheme.typography.labelLarge)
            val uploading = ImagePicker(images, { images = it }, max = 5, enabled = !busy)
            error?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = c.error) }
            GradientButton(
                text = if (existing == null) "Gửi" else "Lưu",
                enabled = (text.isNotBlank() || images.isNotEmpty()) && !uploading,
                busy = busy,
                onClick = {
                    busy = true; error = null
                    scope.launch {
                        try { onSave(text, images) }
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

/** Hộp xác nhận xoá: khoá nút trong lúc gửi, lỗi thì hiện ngay trong hộp */
@Composable
internal fun ConfirmDelete(title: String, text: String, onDismiss: () -> Unit, onConfirm: suspend () -> Unit) {
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(title) },
        text = { Text(error ?: text) },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                busy = true; error = null
                scope.launch {
                    try { onConfirm() }
                    catch (e: CancellationException) { throw e }
                    catch (e: Exception) { error = errorText(e) }
                    finally { busy = false }
                }
            }) { Text(if (busy) "Đang xoá…" else "Xoá", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("Huỷ") } },
    )
}
