package com.pbl4.food.v2.ui.seller

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withRotation
import androidx.core.graphics.withTranslation
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.pbl4.food.v2.R

/*
 * S7 Poster QR (mockup bump-chu-quan-3.png màn 3): tấm poster dọc khổ A6 ghép từ tài nguyên có sẵn, KHÔNG vẽ hình bằng code
 * (spec 1.16). Ảnh: khung tem frame_stamp_v, logo bump_logo, sticker food_<mã>. Code chỉ vẽ mảng màu phẳng (dải 1:2:1, nền
 * giấy), chữ và ô của mã QR (zxing). Cùng 1 bitmap cho bản xem trước, "Lưu ảnh" và "Chia sẻ".
 */

/** A6 (105 × 148 mm) ở 300 dpi: đủ in A6. */
internal const val POSTER_W = 1240
internal const val POSTER_H = 1748

/** Tỉ lệ ngang / dọc của poster (A6 = 105 / 148). */
internal fun posterAspect(): Float = POSTER_W.toFloat() / POSTER_H

/*
 * Khung tem dọc 590×713 (gần vuông) kéo cao thành A6: chép thêm 1 dải 2 răng cưa (hàng 277 → 385 của ảnh gốc, 2 tâm răng
 * cách 54 px) vào giữa, nên răng 2 cạnh bên không bị kéo méo. Ảnh ghép cao 821 px, co về 1748 px lệch dọc 1,3%.
 * Lòng khung (StampFrame.VerticalFrame): trái / phải 0,108 bề ngang, trên 0,084, dưới 0,086 chiều cao ảnh gốc.
 */
private const val FRAME_SRC_W = 590
private const val FRAME_SRC_H = 713
private const val BAND_TOP = 277
private const val BAND_BOTTOM = 385
private const val FRAME_TALL_H = FRAME_SRC_H + (BAND_BOTTOM - BAND_TOP)

/** Chữ trên poster: 3 dòng cố định VI / EN / JA (không theo ngôn ngữ app) và tên app. */
internal class PosterText(val appName: String, val scanLines: List<String>)

/**
 * Vẽ poster. [stickers] = tối đa 2 ảnh food_<mã> (2 món đầu menu); [paperBackground] = true khi lưu / chia sẻ (nền giấy
 * kín, in không thủng răng cưa), false cho bản xem trước (ngoài răng cưa trong suốt để bóng đổ theo dáng tem).
 */
internal fun buildPoster(
    context: Context,
    qrContent: String,
    storeName: String,
    stickers: List<Int>,
    text: PosterText,
    paperBackground: Boolean,
): Bitmap {
    val res = context.resources
    val paper = 0xFFF3EEE0.toInt()
    val ink = 0xFF141A1B.toInt()
    val out = createBitmap(POSTER_W, POSTER_H)
    val canvas = Canvas(out)
    if (paperBackground) canvas.drawColor(paper)

    val sy = POSTER_H.toFloat() / FRAME_TALL_H
    val inner = RectF(POSTER_W * 0.108f, FRAME_SRC_H * 0.084f * sy, POSTER_W * (1 - 0.108f), POSTER_H - FRAME_SRC_H * 0.086f * sy)
    val fill = Paint(Paint.ANTI_ALIAS_FLAG)

    // lòng poster: giấy kem (lấn 8 px dưới khung để không hở mép)
    fill.color = paper
    canvas.drawRect(RectF(inner.left - 8, inner.top - 8, inner.right + 8, inner.bottom + 8), fill)

    // khung tem ghép 2 phần, giữ răng 2 cạnh bên đúng nhịp
    val frame = BitmapFactory.decodeResource(res, R.drawable.frame_stamp_v, BitmapFactory.Options().apply { inScaled = false })
    val bmp = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val scaleX = POSTER_W.toFloat() / frame.width
    val srcScale = frame.height.toFloat() / FRAME_SRC_H // phòng khi ảnh giải mã khác cỡ gốc
    // phần dưới vẽ trước, phần trên vẽ đè thêm 1 hàng (hàng 385 = hàng 277 cùng nhịp răng) để đường nối không lộ vệt sáng
    canvas.drawBitmap(frame, Rect(0, (BAND_TOP * srcScale).toInt(), frame.width, frame.height), RectF(0f, BAND_BOTTOM * sy, frame.width * scaleX, POSTER_H.toFloat()), bmp)
    canvas.drawBitmap(frame, Rect(0, 0, frame.width, ((BAND_BOTTOM + 1) * srcScale).toInt()), RectF(0f, 0f, frame.width * scaleX, (BAND_BOTTOM + 1) * sy), bmp)
    frame.recycle()

    val iw = inner.width()
    val cx = inner.centerX()
    var y = inner.top

    // dải 3 khối 1:2:1 ở mép trên lòng poster (đỏ gạch, vàng nghệ, xanh rêu)
    val band = iw * 0.07f
    val colors = intArrayOf(0xFFA03B31.toInt(), 0xFFDC9C2B.toInt(), 0xFF3F6150.toInt())
    val widths = floatArrayOf(iw / 4, iw / 2, iw / 4)
    var x = inner.left
    for (i in 0..2) {
        fill.color = colors[i]
        canvas.drawRect(x, y, x + widths[i], y + band, fill)
        x += widths[i]
    }
    y += band + iw * 0.05f

    // logo chữ S + "SAN"
    val logoSize = iw * 0.19f
    val logo = BitmapFactory.decodeResource(res, R.drawable.bump_logo)
    canvas.drawBitmap(logo, null, RectF(cx - logoSize / 2, y, cx + logoSize / 2, y + logoSize), bmp)
    logo.recycle()
    y += logoSize + iw * 0.01f

    val condensed = ResourcesCompat.getFont(context, R.font.roboto_condensed) ?: Typeface.DEFAULT
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; textAlign = Paint.Align.CENTER }
    paint.weight(condensed, 700)
    paint.textSize = iw * 0.055f
    y = drawLine(canvas, text.appName, cx, y, paint)
    y += iw * 0.02f

    // tên quán: to nhất có thể trong 2 dòng
    val name = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; weight(condensed, 700) }
    val nameLayout = fitName(storeName, name, (iw * 0.92f).toInt(), iw * 0.135f, iw * 0.065f)
    canvas.withTranslation(cx - nameLayout.width / 2f, y) { nameLayout.draw(this) }
    y += nameLayout.height + iw * 0.03f

    // 3 dòng chữ đo trước để biết chỗ còn lại cho mã QR
    val lineSizes = floatArrayOf(iw * 0.062f, iw * 0.054f, iw * 0.05f)
    val linesHeight = lineSizes.sum() * 1.25f
    val stickerBand = if (stickers.isEmpty()) 0f else iw * 0.12f // sticker dán đè mép dưới, chừa chỗ để chữ không bị che
    val qrSize = minOf(iw * 0.64f, inner.bottom - stickerBand - linesHeight - iw * 0.06f - y)
    drawQr(canvas, qrContent, RectF(cx - qrSize / 2, y, cx + qrSize / 2, y + qrSize), ink)
    y += qrSize + iw * 0.03f

    text.scanLines.forEachIndexed { i, line ->
        paint.weight(condensed, if (i == 0) 700 else 400)
        paint.textSize = lineSizes.getOrElse(i) { lineSizes.last() }
        y = drawLine(canvas, line, cx, y, paint)
    }

    // 2 sticker món dán nghiêng ở 2 góc dưới, đè lên khung như mockup
    val s = iw * 0.27f
    stickers.take(2).forEachIndexed { i, id ->
        val img = BitmapFactory.decodeResource(res, id) ?: return@forEachIndexed
        val centerX = if (i == 0) inner.left + s * 0.28f else inner.right - s * 0.28f
        val centerY = POSTER_H - s * 0.62f
        canvas.withRotation(if (i == 0) -12f else 10f, centerX, centerY) {
            drawBitmap(img, null, RectF(centerX - s / 2, centerY - s / 2, centerX + s / 2, centerY + s / 2), bmp)
        }
        img.recycle()
    }
    return out
}

/**
 * Độ đậm chữ: roboto_condensed là phông biến thiên (trục wght 100–900) nên Android 8+ đặt thẳng trục wght; máy cũ hơn
 * dùng nét đậm giả.
 */
private fun Paint.weight(base: Typeface, weight: Int) {
    if (android.os.Build.VERSION.SDK_INT >= 26) {
        // xoá cài đặt cũ trước: Android bỏ qua khi chuỗi giống lần trước, dù typeface vừa bị đặt lại
        fontVariationSettings = null
        typeface = base
        fontVariationSettings = "'wght' $weight"
    } else {
        typeface = base
        isFakeBoldText = weight >= 600
    }
}

/** Vẽ 1 dòng căn giữa, trả về y dưới dòng. */
private fun drawLine(canvas: Canvas, text: String, cx: Float, top: Float, paint: Paint): Float {
    val fm = paint.fontMetrics
    canvas.drawText(text, cx, top - fm.ascent, paint)
    return top + (fm.descent - fm.ascent) * 1.08f
}

/** Tên quán căn giữa: giảm cỡ từ [max] tới [min] để vừa 1 dòng; tên dài quá thì 2 dòng ở cỡ [min], dài nữa thì "…". */
private fun fitName(text: String, paint: TextPaint, width: Int, max: Float, min: Float): StaticLayout {
    fun layout(size: Float): StaticLayout {
        paint.textSize = size
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER).setMaxLines(2).setEllipsize(android.text.TextUtils.TruncateAt.END)
            .build()
    }
    var size = max
    while (size > min) {
        val l = layout(size)
        if (l.lineCount == 1) return l
        size -= max * 0.05f
    }
    return layout(min)
}

/** Mã QR thật (zxing): ô màu mực trên nền giấy, lề 2 ô. */
private fun drawQr(canvas: Canvas, content: String, box: RectF, ink: Int) {
    val m = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 2))
    val cell = box.width() / m.width
    val p = Paint().apply { color = ink; isAntiAlias = false }
    for (j in 0 until m.height) for (i in 0 until m.width) {
        if (m[i, j]) canvas.drawRect(box.left + i * cell, box.top + j * cell, box.left + (i + 1) * cell + 0.5f, box.top + (j + 1) * cell + 0.5f, p)
    }
}
