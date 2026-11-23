package com.pbl4.food.v2.ui.seller

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.pbl4.food.v2.BuildConfig
import com.pbl4.food.v2.R
import com.pbl4.food.v2.data.FoodOption
import com.pbl4.food.v2.data.LatLng
import com.pbl4.food.v2.data.LocationReader
import com.pbl4.food.v2.data.OwnMenuItem
import com.pbl4.food.v2.data.Store
import com.pbl4.food.v2.ui.app.readJpeg
import com.pbl4.food.v2.ui.app.toast
import com.pbl4.food.v2.ui.common.RemoteImage
import com.pbl4.food.v2.ui.common.StatusScreen
import com.pbl4.food.v2.ui.components.BumpButton
import com.pbl4.food.v2.ui.components.BumpDialog
import com.pbl4.food.v2.ui.components.BumpHeader
import com.pbl4.food.v2.ui.components.BumpIcons
import com.pbl4.food.v2.ui.components.BumpOutlineButton
import com.pbl4.food.v2.ui.components.BumpScale
import com.pbl4.food.v2.ui.components.BumpTextField
import com.pbl4.food.v2.ui.components.BumpTextLink
import com.pbl4.food.v2.ui.components.ColorIcon
import com.pbl4.food.v2.ui.components.HeaderAction
import com.pbl4.food.v2.ui.components.StallPicture
import com.pbl4.food.v2.ui.components.handBorder
import com.pbl4.food.v2.ui.components.paperGrain
import com.pbl4.food.v2.ui.components.scaled
import com.pbl4.food.v2.ui.home.STYLE_URL
import com.pbl4.food.v2.ui.home.hasVietmapKey
import com.pbl4.food.v2.ui.i18n.stringResource
import com.pbl4.food.v2.ui.theme.BumpTheme
import kotlinx.coroutines.launch
import vn.vietmap.vietmapsdk.Vietmap
import vn.vietmap.vietmapsdk.camera.CameraUpdateFactory
import vn.vietmap.vietmapsdk.maps.MapView
import vn.vietmap.vietmapsdk.maps.Style
import vn.vietmap.vietmapsdk.maps.VietMapGL
import vn.vietmap.vietmapsdk.maps.VietMapGLOptions
import vn.vietmap.vietmapsdk.geometry.LatLng as VmLatLng

// Chủ quán (chưa có mockup, dựng bằng thành phần SAN sẵn có như màn Gợi ý món). Server: internal/store/owner.go, claim.go.

// ======================= Quán của tôi =======================

/**
 * Quán của tôi (Menu ☰, Sửa hồ sơ): chưa là chủ quán -> nút "Trở thành chủ quán"; chưa có quán -> "Thêm quán mới" hoặc
 * hướng dẫn nhận quán có sẵn; đang chờ duyệt nhận quán -> thẻ chờ; có quán -> thẻ quán (nhãn bị ẩn nếu điểm thấp),
 * Sửa quán, Mã QR, menu (thêm món từ danh mục, còn bán / hết, xoá), Bỏ quán.
 */
@Composable
fun MyStoreRoute(onBack: () -> Unit, onCreate: () -> Unit, onEdit: () -> Unit, onOpenCard: (Long) -> Unit, onSuggestFood: () -> Unit) {
    val vm: MyStoreViewModel = viewModel()
    LaunchedEffect(Unit) { vm.load() }
    val s by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(s.messageRes) { s.messageRes?.let { toast(context, it); vm.consumeMessage() } }
    var adding by rememberSaveable { mutableStateOf(false) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(R.string.mystore_title)
    when {
        s.loading -> return StatusScreen(title, null, loading = true, onBack = onBack)
        s.errorRes != null && s.mine == null -> return StatusScreen(title, stringResource(s.errorRes!!), onBack = onBack, onRetry = vm::load)
    }
    SellerScaffold(title, onBack) { w ->
        val store = s.mine?.store
        val claim = s.mine?.claim
        when {
            !s.isSeller -> {
                Note(stringResource(R.string.mystore_not_seller))
                BumpButton(stringResource(R.string.seller_become), vm::becomeSeller, Modifier.fillMaxWidth(), loading = s.busy)
            }
            store != null -> {
                StoreSummary(store, w)
                Row(horizontalArrangement = Arrangement.spacedBy(w * 0.03f)) {
                    BumpOutlineButton(stringResource(R.string.mystore_edit), onEdit, Modifier.weight(1f), textSize = BumpScale.button(), horizontalPadding = 8.dp)
                    BumpOutlineButton(stringResource(R.string.mystore_qr), vm::showQr, Modifier.weight(1f), textSize = BumpScale.button(), horizontalPadding = 8.dp)
                }
                BumpTextLink(stringResource(R.string.mystore_view_card), { onOpenCard(store.id) }, Modifier.align(Alignment.CenterHorizontally))
                SectionTitle(stringResource(R.string.mystore_menu))
                if (s.menu.isEmpty()) Note(stringResource(R.string.mystore_menu_empty))
                s.menu.forEachIndexed { i, item -> MenuRow(item, s.sizeNames, i, w, s.busy, vm::setAvailable, vm::remove) }
                BumpButton(stringResource(R.string.mystore_add_dish), { adding = true; vm.searchFoods("") }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(w * 0.08f))
                BumpOutlineButton(stringResource(R.string.mystore_leave), { leaving = true }, Modifier.fillMaxWidth(), color = BumpTheme.colors.brick)
            }
            claim != null -> Note(stringResource(R.string.mystore_claim_pending, claim.storeName))
            else -> {
                Note(stringResource(R.string.mystore_empty))
                BumpButton(stringResource(R.string.mystore_create), onCreate, Modifier.fillMaxWidth())
                Note(stringResource(R.string.mystore_claim_hint))
            }
        }
    }
    if (adding) {
        AddDishDialog(s.foods, s.sizeNames, s.busy, vm::searchFoods, onAdd = { food, size, price -> vm.addDish(food, size, price) { adding = false } },
            onSuggest = { adding = false; onSuggestFood() }, onDismiss = { adding = false })
    }
    s.qr?.let { QrDialog(it, s.mine?.store?.name.orEmpty(), onDismiss = vm::hideQr) }
    if (leaving) {
        BumpDialog(
            title = stringResource(R.string.mystore_leave_title),
            onDismiss = { leaving = false },
            confirmText = stringResource(R.string.mystore_leave),
            onConfirm = { vm.leave { leaving = false } },
            dismissText = stringResource(R.string.common_cancel),
            destructive = true,
        ) {
            Text(
                stringResource(if (s.mine?.ownerCreated == true) R.string.mystore_leave_delete else R.string.mystore_leave_release),
                style = scaled(BumpScale.row(), FontWeight.Normal), color = BumpTheme.colors.ink, textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun StoreSummary(store: Store, w: Dp) {
    val c = BumpTheme.colors
    val shape = BumpTheme.shapes.card
    Column(
        Modifier.fillMaxWidth().clip(shape).background(c.paper).handBorder(c.ink, shape, seed = 501, width = 2.dp).padding(w * 0.04f),
        verticalArrangement = Arrangement.spacedBy(w * 0.02f),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(w * 0.04f), verticalAlignment = Alignment.CenterVertically) {
            val thumb = Modifier.size(w * 0.24f).clip(BumpTheme.shapes.small)
            store.imageUrls.firstOrNull()?.let { RemoteImage(it, null, thumb) } ?: StallPicture(thumb)
            Column(Modifier.weight(1f)) {
                Text(store.name, style = scaled(BumpScale.section(), FontWeight.Bold), color = c.ink, maxLines = 2)
                Text(store.address, style = scaled(BumpScale.small(), FontWeight.Normal), color = c.ink, maxLines = 2)
                Text(
                    stringResource(R.string.mystore_rating, store.rating, store.ratingCount) + " · " + store.openTime + "–" + store.closeTime,
                    style = scaled(BumpScale.small(), FontWeight.SemiBold), color = c.ink,
                )
            }
        }
        if (store.hidden) {
            Text(
                stringResource(R.string.mystore_hidden),
                style = scaled(BumpScale.small(), FontWeight.Bold), color = c.paper,
                modifier = Modifier.fillMaxWidth().clip(BumpTheme.shapes.small).background(c.brick).padding(w * 0.03f),
            )
        }
    }
}

@Composable
private fun MenuRow(
    item: OwnMenuItem,
    sizeNames: Map<String, String>,
    index: Int,
    w: Dp,
    busy: Boolean,
    onAvailable: (OwnMenuItem, Boolean) -> Unit,
    onRemove: (OwnMenuItem) -> Unit,
) {
    val c = BumpTheme.colors
    val shape = BumpTheme.shapes.small
    Row(
        Modifier.fillMaxWidth().clip(shape).background(c.paper).handBorder(c.ink, shape, seed = 510 + index % 7, width = 1.5.dp)
            .padding(horizontal = w * 0.03f, vertical = w * 0.02f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(w * 0.02f),
    ) {
        Column(Modifier.weight(1f)) {
            Text(item.foodName, style = scaled(BumpScale.row(), FontWeight.Bold), color = if (item.available) c.ink else c.ink.copy(alpha = 0.5f), maxLines = 2)
            Text("${sizeNames[item.size] ?: item.size} · ${formatPrice(item.price)}", style = scaled(BumpScale.small(), FontWeight.Normal), color = c.ink)
        }
        BumpOutlineButton(
            stringResource(if (item.available) R.string.mystore_available else R.string.mystore_sold_out),
            { if (!busy) onAvailable(item, !item.available) },
            color = if (item.available) c.moss else c.brick, textSize = BumpScale.small(), horizontalPadding = 8.dp, seed = 520 + index % 7,
        )
        BumpTextLink(stringResource(R.string.mystore_remove), { if (!busy) onRemove(item) }, color = c.brick, textSize = BumpScale.small())
    }
}

/** "25000" / "25000.00" -> "25.000 đ" */
internal fun formatPrice(price: String): String {
    val n = price.toBigDecimalOrNull()?.toLong() ?: return price
    return "%,d".format(n).replace(',', '.') + " đ"
}

/**
 * Thêm món: ô tìm + tối đa 6 món của danh mục; chọn món -> chọn cỡ (cỡ món đó có) + giá -> "Thêm".
 * Không thấy món -> sang Gợi ý món (admin thêm vào danh mục rồi chủ quán chọn).
 */
@Composable
private fun AddDishDialog(
    foods: List<FoodOption>,
    sizeNames: Map<String, String>,
    busy: Boolean,
    onSearch: (String) -> Unit,
    onAdd: (FoodOption, String, String) -> Unit,
    onSuggest: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = BumpTheme.colors
    var q by rememberSaveable { mutableStateOf("") }
    var picked by remember { mutableStateOf<FoodOption?>(null) }
    var size by rememberSaveable { mutableStateOf("") }
    var price by rememberSaveable { mutableStateOf("") }
    val food = picked
    BumpDialog(
        title = stringResource(R.string.mystore_add_dish),
        onDismiss = onDismiss,
        buttons = {
            if (food != null) {
                BumpButton(stringResource(R.string.mystore_add), { onAdd(food, size, price) }, Modifier.fillMaxWidth(), loading = busy)
                BumpOutlineButton(stringResource(R.string.mystore_pick_other), { picked = null }, Modifier.fillMaxWidth())
            } else {
                BumpOutlineButton(stringResource(R.string.common_cancel), onDismiss, Modifier.fillMaxWidth())
            }
        },
    ) {
        if (food == null) {
            BumpTextField(
                q, { q = it; onSearch(it) }, Modifier.fillMaxWidth(),
                placeholder = stringResource(R.string.mystore_search_food), icon = BumpIcons.Search,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), seed = 531,
            )
            Column(Modifier.fillMaxWidth()) {
                foods.take(6).forEach { f ->
                    Text(
                        f.name, style = scaled(BumpScale.row(), FontWeight.SemiBold), color = c.ink, maxLines = 1,
                        modifier = Modifier.fillMaxWidth().clickable(role = Role.Button) {
                            picked = f
                            size = f.sizes.firstOrNull().orEmpty()
                            price = ""
                        }.padding(vertical = 8.dp),
                    )
                }
            }
            BumpTextLink(stringResource(R.string.mystore_food_missing), onSuggest, textSize = BumpScale.small())
        } else {
            Text(food.name, style = scaled(BumpScale.section(), FontWeight.Bold), color = c.ink, textAlign = TextAlign.Center)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                food.sizes.forEach { code ->
                    val label = sizeNames[code] ?: code
                    if (code == size) BumpButton(label, {}, textSize = BumpScale.small(), horizontalPadding = 12.dp)
                    else BumpOutlineButton(label, { size = code }, textSize = BumpScale.small(), horizontalPadding = 12.dp)
                }
            }
            BumpTextField(
                price, { price = it.filter(Char::isDigit).take(9) }, Modifier.fillMaxWidth(),
                placeholder = stringResource(R.string.mystore_price),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done), seed = 532,
            )
        }
    }
}

/** Mã QR check-in dán tại quán (cùng nội dung web admin in), lưu vào thư viện ảnh để tự in. */
@Composable
private fun QrDialog(content: String, storeName: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val bitmap = remember(content) { qrBitmap(content) }
    BumpDialog(
        title = stringResource(R.string.mystore_qr_title),
        onDismiss = onDismiss,
        confirmText = stringResource(R.string.mystore_qr_save),
        onConfirm = { toast(context, if (saveToGallery(context, bitmap, "SAN-QR-$storeName")) R.string.mystore_qr_saved else R.string.common_not_supported) },
        dismissText = stringResource(R.string.common_close),
    ) {
        Image(bitmap.asImageBitmap(), contentDescription = storeName, modifier = Modifier.size(BumpScale.w().dp * 0.6f))
        Text(stringResource(R.string.mystore_qr_hint), style = scaled(BumpScale.small(), FontWeight.Normal), color = BumpTheme.colors.ink, textAlign = TextAlign.Center)
    }
}

internal fun qrBitmap(content: String, size: Int = 720): Bitmap {
    val m = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, mapOf(EncodeHintType.MARGIN to 2))
    val px = IntArray(size * size) { if (m[it % size, it / size]) android.graphics.Color.BLACK else android.graphics.Color.WHITE }
    return Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888)
}

/**
 * Lưu PNG vào Ảnh/SAN. ponytail: chỉ Android 10+ (MediaStore không cần quyền); máy cũ hơn trả false (chụp màn hình),
 * thêm quyền WRITE_EXTERNAL_STORAGE nếu cần.
 */
private fun saveToGallery(context: Context, bitmap: Bitmap, name: String): Boolean {
    if (Build.VERSION.SDK_INT < 29) return false
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "${name.replace(Regex("[^\\p{L}\\p{N}-]+"), "-")}.png")
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/SAN")
    }
    val resolver = context.contentResolver
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
    return runCatching { resolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } == true }.getOrDefault(false)
}

// ======================= Thêm / sửa quán =======================

/**
 * Thêm quán ([edit] = false: hiện ngay trên bản đồ) / Sửa quán của tôi. Vị trí: kéo bản đồ cho ghim giữa nằm đúng quán,
 * hoặc "Vị trí của tôi". Ảnh: thêm quán thì gửi kèm lúc tạo; sửa quán thì thêm / xoá có hiệu lực ngay.
 */
@Composable
fun StoreFormRoute(edit: Boolean, onBack: () -> Unit, onSaved: () -> Unit) {
    val vm: StoreFormViewModel = viewModel(key = "store-form-$edit")
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s by vm.state.collectAsStateWithLifecycle()
    val locate = { scope.launch { LocationReader.current(context)?.let(vm::jumpTo) } }
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.any { it }) locate()
    }
    val myLocation = {
        if (LocationReader.hasPermission(context)) locate()
        else askLocation.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }
    LaunchedEffect(Unit) {
        vm.start(edit)
        if (!edit && LocationReader.hasPermission(context)) locate() // quán mới: mở ở chỗ đang đứng
    }
    LaunchedEffect(s.done) { if (s.done) { toast(context, if (edit) R.string.storeform_saved else R.string.storeform_created); onSaved() } }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { readJpeg(context, uri)?.let(vm::addPhoto) }
    }
    val title = stringResource(if (edit) R.string.storeform_edit_title else R.string.storeform_create_title)
    if (s.loading) return StatusScreen(title, null, loading = true, onBack = onBack)
    SellerScaffold(title, onBack) { w ->
        Field(s.name, { v -> vm.update { it.copy(name = v.take(255)) } }, R.string.storeform_name, BumpIcons.Storefront, 541)
        Field(s.address, { v -> vm.update { it.copy(address = v.take(255)) } }, R.string.storeform_address, BumpIcons.Pin, 542)
        Field(s.phone, { v -> vm.update { it.copy(phone = v.take(20)) } }, R.string.storeform_phone, BumpIcons.HandPhone, 543, KeyboardType.Phone)
        Row(horizontalArrangement = Arrangement.spacedBy(w * 0.03f)) {
            Field(s.openTime, { v -> vm.update { it.copy(openTime = v.take(5)) } }, R.string.storeform_open, BumpIcons.Clock, 544, KeyboardType.Number, Modifier.weight(1f))
            Field(s.closeTime, { v -> vm.update { it.copy(closeTime = v.take(5)) } }, R.string.storeform_close, BumpIcons.Clock, 545, KeyboardType.Number, Modifier.weight(1f))
        }
        Note(stringResource(R.string.storeform_hours_hint))
        SectionTitle(stringResource(R.string.storeform_location))
        Note(stringResource(if (hasVietmapKey) R.string.storeform_location_hint else R.string.storeform_location_no_map))
        StoreLocationPicker(s.location, s.jump, vm::moveTo, Modifier.fillMaxWidth().height(w * 0.8f))
        BumpTextLink(stringResource(R.string.storeform_my_location), { myLocation() }, Modifier.align(Alignment.CenterHorizontally))
        SectionTitle(stringResource(R.string.storeform_photos))
        val urls = if (edit) s.images.map { it.url } else s.newImageUrls
        PhotoStrip(urls, s.uploading, MAX_STORE_PHOTOS, w, onAdd = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, onRemove = vm::removePhoto)
        s.errorRes?.let { Text(stringResource(it), style = scaled(BumpScale.small(), FontWeight.SemiBold), color = BumpTheme.colors.brick) }
        BumpButton(stringResource(if (edit) R.string.settings_save else R.string.storeform_create), vm::save, Modifier.fillMaxWidth(), loading = s.saving)
    }
}

/**
 * Bản đồ Vietmap (style gốc: có tên đường, địa điểm để dễ nhận chỗ) với ghim cố định ở giữa; kéo bản đồ xong thì tâm là
 * vị trí quán ([onMove]). [jump] đổi = dời camera tới [location]. Bản build không có key Vietmap: chỉ hiện toạ độ.
 */
@Composable
private fun StoreLocationPicker(location: LatLng, jump: Int, onMove: (LatLng) -> Unit, modifier: Modifier) {
    val c = BumpTheme.colors
    val shape = BumpTheme.shapes.card
    Box(modifier.clip(shape).background(c.indigo).handBorder(c.ink, shape, seed = 546, width = 2.dp), contentAlignment = Alignment.Center) {
        if (hasVietmapKey) PickerMap(location, jump, onMove, Modifier.fillMaxSize())
        // đầu nhọn của ghim ở đúng tâm khung
        ColorIcon(BumpIcons.Pin, 44.dp, Modifier.offset(y = (-20).dp), fill = c.brick)
        Text(
            "%.5f, %.5f".format(location.latitude, location.longitude),
            style = scaled(BumpScale.small(), FontWeight.SemiBold), color = c.ink,
            modifier = Modifier.align(Alignment.BottomStart).padding(8.dp).clip(BumpTheme.shapes.small).background(c.paper).padding(horizontal = 6.dp),
        )
    }
}

@Composable
private fun PickerMap(location: LatLng, jump: Int, onMove: (LatLng) -> Unit, modifier: Modifier) {
    val c = BumpTheme.colors
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var map by remember { mutableStateOf<VietMapGL?>(null) }
    val view = remember {
        Vietmap.getInstance(context)
        val options = VietMapGLOptions.createFromAttributes(context).textureMode(true).foregroundLoadColor(c.indigo.toArgb())
        MapView(context, options).apply {
            onCreate(null)
            getMapAsync { m ->
                m.uiSettings.isRotateGesturesEnabled = false
                m.uiSettings.isTiltGesturesEnabled = false
                m.uiSettings.isCompassEnabled = false
                m.moveCamera(CameraUpdateFactory.newLatLngZoom(VmLatLng(location.latitude, location.longitude), 16.5))
                m.setStyle(Style.Builder().fromUri(STYLE_URL + BuildConfig.VIETMAP_API_KEY))
                m.addOnCameraIdleListener { m.cameraPosition.target?.let { t -> onMove(LatLng(t.latitude, t.longitude)) } }
                map = m
            }
        }
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> view.onStart()
                Lifecycle.Event.ON_RESUME -> view.onResume()
                Lifecycle.Event.ON_PAUSE -> view.onPause()
                Lifecycle.Event.ON_STOP -> view.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) view.onPause()
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) view.onStop()
            view.onDestroy()
        }
    }
    LaunchedEffect(map, jump) {
        map?.animateCamera(CameraUpdateFactory.newLatLngZoom(VmLatLng(location.latitude, location.longitude), 16.5))
    }
    val description = stringResource(R.string.storeform_location_hint)
    AndroidView({ view }, modifier.semantics { contentDescription = description })
}

// ======================= Nhận quán có sẵn =======================

/** Nhận quán có sẵn (Thẻ quán, nút "Đây là quán của tôi"): SĐT, ghi chú, 1–3 ảnh giấy tờ / biển hiệu -> admin duyệt. */
@Composable
fun ClaimStoreRoute(storeId: Long, storeName: String, onBack: () -> Unit, onSent: () -> Unit) {
    val vm: ClaimStoreViewModel = viewModel()
    LaunchedEffect(storeId) { vm.reset() }
    val s by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(s.done) { if (s.done) { toast(context, R.string.claim_sent); onSent() } }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { readJpeg(context, uri)?.let(vm::addPhoto) }
    }
    SellerScaffold(stringResource(R.string.claim_title), onBack) { w ->
        s.blockedRes?.let {
            Note(stringResource(it))
            return@SellerScaffold
        }
        Note(stringResource(R.string.claim_intro, storeName))
        Field(s.phone, { v -> vm.update { it.copy(phone = v.take(20)) } }, R.string.claim_phone, BumpIcons.HandPhone, 551, KeyboardType.Phone)
        Field(s.note, { v -> vm.update { it.copy(note = v.take(1000)) } }, R.string.claim_note, BumpIcons.Pencil, 552)
        SectionTitle(stringResource(R.string.claim_photos))
        Note(stringResource(R.string.claim_photos_hint))
        PhotoStrip(s.imageUrls, s.uploading, ClaimStoreViewModel.MAX_CLAIM_PHOTOS, w, onAdd = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, onRemove = vm::removePhoto)
        s.errorRes?.let { Text(stringResource(it), style = scaled(BumpScale.small(), FontWeight.SemiBold), color = BumpTheme.colors.brick) }
        BumpButton(stringResource(R.string.claim_send), { vm.send(storeId) }, Modifier.fillMaxWidth(), loading = s.sending)
    }
}

// ======================= dùng chung =======================

/** Khung giấy kem + header ←, nội dung cuộn, đẩy lên khi có bàn phím. */
@Composable
private fun SellerScaffold(title: String, onBack: () -> Unit, content: @Composable ColumnScope.(Dp) -> Unit) {
    val c = BumpTheme.colors
    BackHandler(onBack = onBack)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth
        val side = max(w * 0.05f, 16.dp)
        Scaffold(
            containerColor = c.paper,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = { BumpHeader(title = title, start = HeaderAction(BumpIcons.Back, stringResource(R.string.cd_back), onBack)) },
        ) { inner ->
            Column(
                Modifier.padding(inner).fillMaxSize().paperGrain(c.ink, seed = 500).imePadding().navigationBarsPadding()
                    .verticalScroll(rememberScrollState()).padding(start = side, end = side, top = w * 0.05f, bottom = w * 0.08f),
                verticalArrangement = Arrangement.spacedBy(w * 0.035f),
            ) { content(w) }
        }
    }
}

@Composable
private fun Field(
    value: String,
    onChange: (String) -> Unit,
    placeholder: Int,
    icon: Int,
    seed: Int,
    keyboard: KeyboardType = KeyboardType.Text,
    modifier: Modifier = Modifier.fillMaxWidth(),
) = BumpTextField(
    value, onChange, modifier,
    placeholder = stringResource(placeholder), icon = icon,
    keyboardOptions = KeyboardOptions(keyboardType = keyboard, capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
    seed = seed,
)

@Composable
private fun SectionTitle(text: String) =
    Text(text, style = scaled(BumpScale.section(), FontWeight.Bold), color = BumpTheme.colors.ink, modifier = Modifier.padding(top = 8.dp))

@Composable
private fun Note(text: String) = Text(text, style = scaled(BumpScale.small(), FontWeight.Normal), color = BumpTheme.colors.ink)

/** Hàng ảnh vuông 0,24W, mỗi ảnh có nút ✕ đỏ; ô "+" thêm ảnh khi chưa đủ [max]. */
@Composable
private fun PhotoStrip(urls: List<String>, uploading: Boolean, max: Int, w: Dp, onAdd: () -> Unit, onRemove: (Int) -> Unit) {
    val c = BumpTheme.colors
    val shape = BumpTheme.shapes.small
    val tile = w * 0.24f
    val removeLabel = stringResource(R.string.mystore_remove)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(w * 0.03f)) {
        urls.forEachIndexed { i, url ->
            Box(Modifier.size(tile).clip(shape).handBorder(c.ink, shape, seed = 560 + i, width = 1.5.dp)) {
                RemoteImage(url, null, Modifier.fillMaxSize())
                Text(
                    "✕", style = scaled(BumpScale.small(), FontWeight.Bold), color = c.paper,
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).clip(shape).background(c.brick)
                        .clickable(role = Role.Button) { onRemove(i) }.semantics { contentDescription = removeLabel }.padding(horizontal = 6.dp),
                )
            }
        }
        if (uploading) Box(Modifier.size(tile), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = c.turmeric) }
        else if (urls.size < max) {
            Box(
                Modifier.size(tile).clip(shape).background(c.paper).clickable(role = Role.Button, onClick = onAdd).handBorder(c.ink, shape, seed = 569, width = 1.5.dp),
                contentAlignment = Alignment.Center,
            ) { ColorIcon(BumpIcons.Camera, tile * 0.45f, fill = c.turmeric, contentDescription = stringResource(R.string.storeform_add_photo)) }
        }
    }
}
