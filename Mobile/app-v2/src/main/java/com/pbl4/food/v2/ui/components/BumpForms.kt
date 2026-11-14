package com.pbl4.food.v2.ui.components

import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.pbl4.food.v2.ui.theme.BumpTheme
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ô nhập (Trang 12, 14, 16, 18, 19): nền kem, viền mực trơn, icon trái tùy chọn, cao 52dp. [placeholder] chỉ là nhãn
 * ngắn ("Email", "Mật khẩu"), không câu gợi ý dài (spec 1.6); ô bình luận Trang 12 để trống (spec 1.11).
 */
@Composable
fun BumpTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    icon: Int? = null,
    iconTint: Color? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    seed: Int = 61,
    enabled: Boolean = true,
    trailingIcon: Int? = null,
    /** Màu lòng icon (SUA-LAN-2 mục 3: phong bì kem, ổ khóa / người vàng nghệ); null = chỉ nét */
    iconFill: androidx.compose.ui.graphics.Color? = null,
    height: Dp? = null,
    textStyle: TextStyle? = null,
    iconSize: Dp? = null,
    shape: androidx.compose.ui.graphics.Shape? = null,
    trailingDescription: String? = null,
    onTrailing: () -> Unit = {},
) {
    val c = BumpTheme.colors
    val shape = shape ?: BumpTheme.shapes.small
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = true,
        textStyle = (textStyle ?: fieldText()).copy(color = c.ink),
        cursorBrush = SolidColor(c.ink),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        modifier = modifier,
        decorationBox = { inner ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(height ?: BumpScale.fieldHeight())
                    .clip(shape)
                    .background(c.paper)
                    .handBorder(c.ink, shape, seed = seed, width = 2.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (icon != null) ColorIcon(icon, iconSize ?: BumpScale.fieldIcon(), fill = iconFill, stroke = if (iconFill != null) c.ink else iconTint ?: c.ink)
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty() && placeholder != null) {
                        Text(placeholder, style = textStyle ?: fieldText(), color = BumpScale.PlaceholderColor, maxLines = 1)
                    }
                    inner()
                }
                if (trailingIcon != null) {
                    Box(
                        Modifier.size(44.dp).clickable(role = Role.Button, onClick = onTrailing),
                        contentAlignment = Alignment.Center,
                    ) { Icon(painterResource(trailingIcon), contentDescription = trailingDescription, tint = c.ink, modifier = Modifier.size(26.dp)) }
                }
            }
        },
    )
}

/** Chữ trong ô nhập: chữ hẹp SemiBold 0,068W (SUA-LAN-2 mục 2). */
@Composable
private fun fieldText(): TextStyle = scaled(BumpScale.field(), androidx.compose.ui.text.font.FontWeight.SemiBold)

/** Nút phụ chữ (Google, Đăng xuất…): nền kem viền mực, cao 52dp, bo 14dp. [color] = màu viền và chữ. */
@Composable
fun BumpOutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = BumpTheme.colors.ink,
    seed: Int = 71,
    weight: androidx.compose.ui.text.font.FontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
) {
    val c = BumpTheme.colors
    val shape = BumpTheme.shapes.button
    Box(
        modifier
            .height(buttonHeight())
            .clip(shape)
            .background(c.paper)
            .clickable(role = Role.Button, onClick = onClick)
            .handBorder(color, shape, seed = seed)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = buttonText().copy(fontWeight = weight), color = color, maxLines = 1)
    }
}

/** Liên kết chữ gạch chân (Đăng ký / Đăng nhập), vùng chạm 48dp. */
@Composable
fun BumpTextLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .height(48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = scaled(BumpScale.row(), androidx.compose.ui.text.font.FontWeight.Bold).copy(textDecoration = TextDecoration.Underline),
            color = BumpTheme.colors.ink,
        )
    }
}

/** Logo chữ S (bump-logo.png cắt tròn, spec 1.9 + quy tắc 0A). Dùng ở Màn chào, Đăng nhập, Đăng ký, góc thẻ tem. */
@Composable
fun BumpLogo(size: Dp, modifier: Modifier = Modifier) {
    androidx.compose.foundation.Image(
        androidx.compose.ui.res.painterResource(com.pbl4.food.v2.R.drawable.bump_logo),
        contentDescription = null,
        modifier = modifier.size(size),
    )
}

/** Chữ có viền (cách của tiêu đề header, spec 1.15-B): vẽ nét viền trước, thân chữ đè lên. */
@Composable
fun OutlinedText(
    text: String,
    style: TextStyle,
    fontSize: TextUnit,
    fill: Color,
    outline: Color,
    modifier: Modifier = Modifier,
    outlineWidth: Dp = 3.dp,
) {
    val sized = style.copy(fontSize = fontSize, lineHeight = fontSize * 1.1f)
    val px = with(androidx.compose.ui.platform.LocalDensity.current) { outlineWidth.toPx() }
    Box(modifier, contentAlignment = Alignment.Center) {
        Text(text, style = sized.copy(drawStyle = Stroke(width = px * 2, join = StrokeJoin.Round)), color = outline, textAlign = TextAlign.Center)
        Text(text, style = sized, color = fill, textAlign = TextAlign.Center)
    }
}

/**
 * Hộp thoại (đăng xuất, tạo lại khóa, chọn ngôn ngữ…): thẻ kem viền mực, tiêu đề, nội dung, 1–2 nút.
 * [destructive] = nút xác nhận viền đỏ gạch (việc khó hoàn tác).
 */
@Composable
fun BumpDialog(
    title: String,
    onDismiss: () -> Unit,
    confirmText: String? = null,
    onConfirm: () -> Unit = {},
    dismissText: String? = null,
    destructive: Boolean = false,
    content: @Composable () -> Unit = {},
) {
    val c = BumpTheme.colors
    val shape = BumpTheme.shapes.card
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(c.paper)
                .handBorder(c.ink, shape, seed = 81)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(title, style = BumpTheme.typography.title, color = c.ink)
            content()
            if (confirmText != null || dismissText != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (dismissText != null) BumpOutlineButton(dismissText, onDismiss, Modifier.weight(1f))
                    if (confirmText != null) {
                        if (destructive) BumpOutlineButton(confirmText, onConfirm, Modifier.weight(1f), color = c.brick)
                        else BumpButton(confirmText, onConfirm, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** Ảnh đại diện tròn viền mực; chưa có ảnh thì tranh mặc định illus_avatar_default (không dùng chữ cái, SUA-TRANG-10-17). */
@Composable
fun Avatar(name: String, size: Dp, modifier: Modifier = Modifier, image: (@Composable () -> Unit)? = null) {
    val c = BumpTheme.colors
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(c.paper)
            .handBorder(c.ink, CircleShape, seed = 91, width = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (image != null) image()
        else androidx.compose.foundation.Image(
            androidx.compose.ui.res.painterResource(com.pbl4.food.v2.R.drawable.illus_avatar_default),
            contentDescription = name,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF3EEE0, widthDp = 360)
@Composable
private fun FormsPreview() {
    BumpTheme {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BumpLogo(120.dp, Modifier.rotate(0f))
            BumpTextField("", {}, placeholder = "Email", icon = BumpIcons.Mail)
            BumpOutlineButton("Google", {}, Modifier.fillMaxWidth())
            BumpTextLink("Đăng ký", {})
            Avatar("Minh Anh", 64.dp)
        }
    }
}
