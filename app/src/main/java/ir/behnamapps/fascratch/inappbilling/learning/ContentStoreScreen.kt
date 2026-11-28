package ir.behnamapps.fascratch.inappbilling.learning

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.*

// ───────────────────────── پالت رنگ فروشگاه ─────────────────────────
private object Ui {
    val Bg = Color(0xFFF6F4FD)
    val Card = Color.White
    val Primary = Color(0xFF6C4DD9)
    val PrimaryDeep = Color(0xFF3E2A8C)
    val PrimarySoft = Color(0xFFEAE6F8)
    val Line = Color(0xFFE9E4F7)
    val Ink = Color(0xFF22203A)
    val Sub = Color(0xFF6F6C8A)
    val Gold = Color(0xFFFFB020)
    val GoldSoft = Color(0xFFFFF1D6)
    val GoldInk = Color(0xFF8A5A0B)
    val Green = Color(0xFF1F9D74)
    val GreenSoft = Color(0xFFDDF5EA)
    val BlueSoft = Color(0xFFE3EBFF)
    val BlueInk = Color(0xFF3A55B5)
    val RedSoft = Color(0xFFFFE4DA)
    val RedInk = Color(0xFFB3401B)
    val CoverBrush = Brush.linearGradient(listOf(Color(0xFFFFE9CF), Color(0xFFEAE3FF)))
}

@Composable internal fun ContentStoreDialog(onClose: () -> Unit, purchasesInitially: Boolean = false, category: String? = null) {
    val context = LocalContext.current
    val bikan = rememberBikanFont()
    val repo = remember { ContentStoreRepository.get(context) }
    val ownedByAccount by repo.ownedByAccount.collectAsState()
    val owner by repo.owner.collectAsState()
    val wallet by repo.wallet.collectAsState()
    val transfers by repo.transfers.collectAsState()
    var tab by remember { mutableStateOf(if (purchasesInitially) "owned" else "all") }
    var kind by remember(category) { mutableStateOf(category.orEmpty()) }
    var query by remember { mutableStateOf("") }
    var items by remember { mutableStateOf<List<ContentPackage>>(emptyList()) }
    var catalog by remember { mutableStateOf<ContentCatalog?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var revision by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<ContentPackage?>(null) }
    var buy by remember { mutableStateOf<ContentPackage?>(null) }
    var remove by remember { mutableStateOf<Pair<String, String>?>(null) }
    var preview by remember { mutableStateOf<ContentPart?>(null) }
    var playingSound by remember(selected?.uuid) { mutableStateOf<String?>(null) }
    var searchOpen by remember { mutableStateOf(false) }
    val searchFocus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()

    suspend fun load(append: Boolean = false) {
        loading = true; error = null
        try {
            val next = repo.load(query, kind, tab == "owned", if (append) (catalog?.page ?: 0) + 1 else 1)
            catalog = next
            items = if (append) (items + next.items).distinctBy { it.uuid } else next.items
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { error = e.message ?: "به اینترنت وصل شو و دوباره تلاش کن." }
        finally { loading = false }
    }
    LaunchedEffect(tab, kind, query, owner, revision) { selected = null; if (tab != "installed") { delay(300); load() } }

    LaunchedEffect(searchOpen, selected == null) { if (searchOpen && selected == null) { delay(50); runCatching { searchFocus.requestFocus() } } }

    LearnerDialogTheme {
        Dialog(onDismissRequest = { if (selected != null) selected = null else onClose() }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = true)) {
            LearnerDialogWindowBounds()
            Box(Modifier.learnerSafeDialogBounds(), contentAlignment = Alignment.Center) {
                Surface(Modifier.learnerDialogPanelBounds(), shape = RoundedCornerShape(26.dp), color = Ui.Bg, shadowElevation = 8.dp) {
                    Column(Modifier.fillMaxSize()) {

                        // ───────── هدر (یک ردیف فشرده؛ جستجو داخل همین نوار باز می‌شود) ─────────
                        Surface(color = Ui.Card, shadowElevation = 2.dp) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val searching = searchOpen && selected == null && tab == "all"
                                when {
                                    selected != null -> Text("جزئیات بسته", fontWeight = FontWeight.Black, fontSize = 15.sp, color = Ui.Ink, modifier = Modifier.weight(1f))
                                    searching -> {
                                        Surface(Modifier.weight(1f).height(38.dp), shape = RoundedCornerShape(20.dp), color = Ui.Bg, border = BorderStroke(1.dp, Ui.Primary)) {
                                            Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text("🔍", fontSize = 14.sp)
                                                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                                    BasicTextField(
                                                        value = query, onValueChange = { query = it.take(120) }, singleLine = true,
                                                        textStyle = TextStyle(fontSize = 13.sp, color = Ui.Ink),
                                                        cursorBrush = SolidColor(Ui.Primary),
                                                        modifier = Modifier.fillMaxWidth().focusRequester(searchFocus)
                                                    )
                                                    if (query.isEmpty()) Text("چی لازم داری؟", fontSize = 13.sp, color = Ui.Sub)
                                                }
                                            }
                                        }
                                        HeaderButton("✕") { query = ""; searchOpen = false }
                                    }
                                    else -> {
                                        if (category != null) Text(kindLabel(category), fontWeight = FontWeight.Black, fontSize = 14.sp, color = Ui.Ink, maxLines = 1)
                                        Surface(Modifier.weight(1f), shape = RoundedCornerShape(24.dp), color = Ui.PrimarySoft) {
                                            Row(Modifier.fillMaxWidth().padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                listOf("all" to "فروشگاه", "owned" to "خریدهای من", "installed" to "روی دستگاه").forEach { (id, label) ->
                                                    StoreTab(label, tab == id, Modifier.weight(1f)) { tab = id }
                                                }
                                            }
                                        }
                                        if (tab == "all") {
                                            if (category == null) KindMenu(kind) { kind = it }
                                            HeaderButton("🔍") { searchOpen = true }
                                        }
                                    }
                                }
                                CoinPill(coinBalanceText(wallet))
                                HeaderButton(if (selected != null) "بازگشت ›" else if (category != null) "دسته‌ها ‹" else "✕") { if (selected != null) selected = null else onClose() }
                            }
                        }

                        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Ui.Primary, trackColor = Ui.PrimarySoft) else Spacer(Modifier.height(4.dp))

                        Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            error?.let { message ->
                                Row(
                                    Modifier.fillMaxWidth().background(Ui.RedSoft, RoundedCornerShape(14.dp)).padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("☁ $message", Modifier.weight(1f), fontSize = 12.sp, color = Ui.RedInk)
                                    TextButton(onClick = { revision++ }) { Text("تلاش دوباره", color = Ui.RedInk, fontWeight = FontWeight.Bold) }
                                }
                            }

                            val detail = selected?.let { if (it.uuid in (ownedByAccount[owner] ?: emptySet())) it.copy(owned = true) else it }
                            if (detail != null) {
                                // ───────── جزئیات بسته ─────────
                                val transfer = transfers[detail.uuid]
                                val busy = transfer?.status in setOf("preparing", "downloading")
                                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Surface(shape = RoundedCornerShape(22.dp), color = Ui.Card, shadowElevation = 1.dp) {
                                        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                            PackagePicture(repo, detail.cover, Modifier.width(210.dp).height(150.dp), RoundedCornerShape(18.dp))
                                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text(detail.title, fontWeight = FontWeight.Black, fontSize = 20.sp, color = Ui.Ink)
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                                    detail.types.forEach { MiniBadge(kindLabel(it), Ui.PrimarySoft, Ui.PrimaryDeep) }
                                                }
                                                Text(detail.description, fontSize = 13.sp, color = Ui.Sub, lineHeight = 20.sp)
                                                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                                    StatText("📦", "${detail.files.size} فایل")
                                                    StatText("💾", sizeText(detail.bytes))
                                                    StatText("⬇", "${detail.downloads} دانلود")
                                                }
                                                if (detail.owned) MiniBadge("◆ این بسته برای حساب توست؛ دریافت دوباره سکه نمی‌خواهد", Ui.GreenSoft, Ui.Green)
                                            }
                                        }
                                    }

                                    // وضعیت دریافت
                                    if (busy || transfer?.message != null) {
                                        Surface(shape = RoundedCornerShape(16.dp), color = Ui.PrimarySoft) {
                                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(transfer?.message ?: "در حال دریافت…", fontSize = 12.sp, color = Ui.PrimaryDeep, fontWeight = FontWeight.Medium)
                                                if (busy && transfer != null && transfer.total > 0) {
                                                    LinearProgressIndicator(
                                                        progress = { transfer.downloaded.toFloat() / transfer.total.toFloat() },
                                                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp)),
                                                        color = Ui.Primary, trackColor = Color.White
                                                    )
                                                    Text("${sizeText(transfer.downloaded)} از ${sizeText(transfer.total)}", fontSize = 11.sp, color = Ui.Sub)
                                                }
                                            }
                                        }
                                    }

                                    // دکمه‌های اقدام
                                    if (repo.installed(detail.uuid)) {
                                        Surface(shape = RoundedCornerShape(18.dp), color = Ui.GreenSoft) {
                                            Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    if ("projects" in detail.types) "✓ پروژه در «پروژه‌های من» آماده است" else "✓ در دستهٔ دانلودی‌ها آماده است",
                                                    Modifier.weight(1f), color = Ui.Green, fontWeight = FontWeight.Bold, fontSize = 13.sp
                                                )
                                                TextButton(onClick = { remove = detail.uuid to detail.title }) { Text("حذف از دستگاه", color = Ui.RedInk, fontWeight = FontWeight.Bold) }
                                            }
                                        }
                                    } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        when {
                                            detail.owned -> OwnedDownloadButton(enabled = !busy) { repo.acquire(detail, "coins", context) }
                                            detail.mode == "free" -> Button(
                                                enabled = !busy, onClick = { repo.acquire(detail, "free", context) },
                                                modifier = Modifier.height(48.dp), shape = RoundedCornerShape(16.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = Ui.Green)
                                            ) { Text("دانلود رایگان", fontWeight = FontWeight.Bold) }
                                            else -> {
                                                if (detail.mode in setOf("coins", "choice")) Button(
                                                    enabled = !busy,
                                                    onClick = { if (wallet < detail.coins) error = "سکهٔ کافی نداری؛ موجودی کیف و قیمت بسته را بررسی کن." else buy = detail },
                                                    modifier = Modifier.height(48.dp), shape = RoundedCornerShape(16.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = Ui.Primary)
                                                ) { Text("خرید دائمی · ${detail.coins} سکه", fontWeight = FontWeight.Bold) }
                                                if (detail.mode in setOf("ad", "choice")) OutlinedButton(
                                                    enabled = !busy, onClick = { repo.acquire(detail, "ad", context) },
                                                    modifier = Modifier.height(48.dp), shape = RoundedCornerShape(16.dp),
                                                    border = BorderStroke(1.5.dp, Ui.Primary)
                                                ) { Text(if (transfer?.status == "error") "تلاش مجدد با تبلیغ" else "دانلود با مشاهده تبلیغات", color = Ui.Primary, fontWeight = FontWeight.Bold) }
                                            }
                                        }
                                    }
                                    if (!detail.owned && detail.mode in setOf("ad", "choice")) {
                                        Text("دریافت با تبلیغ مالکیت دائمی ندارد؛ پس از حذف فایل‌ها یا نصب دوباره باید تبلیغ ببینی.", fontSize = 11.sp, color = Ui.Sub)
                                    }

                                    // محتویات بسته
                                    Text("داخل این بسته", fontWeight = FontWeight.Black, fontSize = 15.sp, color = Ui.Ink, modifier = Modifier.padding(top = 4.dp))
                                    detail.files.forEach { part ->
                                        Surface(shape = RoundedCornerShape(16.dp), color = Ui.Card, border = BorderStroke(1.dp, Ui.Line), modifier = Modifier.fillMaxWidth()) {
                                            Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                if (part.thumbnail != null) PackagePicture(repo, part.thumbnail, Modifier.size(54.dp), RoundedCornerShape(12.dp))
                                                else Box(Modifier.size(54.dp).background(Ui.PrimarySoft, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) { Text(kindIcon(part.kind), fontSize = 24.sp) }
                                                Column(Modifier.weight(1f)) {
                                                    Text(part.name, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Ui.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text(kindLabel(part.kind), fontSize = 11.sp, color = Ui.Sub)
                                                }
                                                if (detail.owned) {
                                                    val got = repo.installedPart(detail.uuid, part.uuid)
                                                    TextButton(
                                                        enabled = transfer?.status !in setOf("preparing", "downloading") && !got,
                                                        onClick = { repo.acquirePart(detail, part) }
                                                    ) { Text(if (got) "✓ دریافت شده" else "دانلود فایل", fontWeight = FontWeight.Bold, color = if (got) Ui.Green else Ui.Primary) }
                                                }
                                                if (part.kind == "sounds") InlineSoundPreview(part, playingSound == part.uuid) { playingSound = if (it) part.uuid else null }
                                                else TextButton(onClick = { preview = part }) { Text("پیش‌نمایش", color = Ui.PrimaryDeep) }
                                            }
                                        }
                                    }
                                    Text("با خرید دائمی، کل بسته یا هر فایل را جداگانه دانلود کن.", fontSize = 11.sp, color = Ui.Sub)
                                }
                            } else if (tab == "installed") {
                                val local = repo.installedPackages(kind)
                                LazyVerticalGrid(GridCells.Adaptive(170.dp), Modifier.weight(1f), contentPadding = PaddingValues(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (local.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { StoreEmpty("جای ایده‌های تازه اینجاست! هنوز بسته‌ای دانلود نکرده‌ای.") }
                                    items(local, key = { it.first }) { (uuid, title) ->
                                        Surface(shape = RoundedCornerShape(18.dp), color = Ui.Card, border = BorderStroke(1.dp, Ui.Line)) {
                                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                MiniBadge("✓ دانلودشده", Ui.GreenSoft, Ui.Green)
                                                Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Ui.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                TextButton(onClick = { remove = uuid to title }, contentPadding = PaddingValues(0.dp)) { Text("حذف از دستگاه", color = Ui.RedInk, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                                            }
                                        }
                                    }
                                }
                            } else {
                                // ───────── فروشگاه / خریدهای من ─────────
                                if (tab == "owned") Surface(shape = RoundedCornerShape(16.dp), color = Color.Transparent) {
                                    Box(Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(Ui.Primary, Ui.PrimaryDeep)), RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 12.dp)) {
                                        Text(
                                            "کلکسیون تو: ${catalog?.count ?: 0} بسته · ${catalog?.spent ?: 0} سکه خرج‌شده در همین فروشگاه",
                                            fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White
                                        )
                                    }
                                }
                                LazyVerticalGrid(GridCells.Adaptive(155.dp), Modifier.weight(1f), contentPadding = PaddingValues(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (!loading && items.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { StoreEmpty(if (tab == "owned") "کلکسیونت منتظر اولین خرید دائمی است ✦" else "فعلاً بسته‌ای اینجا نیست؛ کمی بعد سر بزن ✦") }
                                    items(items, key = { it.uuid }) { item ->
                                        val isOwned = item.owned || item.uuid in (ownedByAccount[owner] ?: emptySet())
                                        val (priceText, badgeBg, badgeFg) = when {
                                            repo.installed(item.uuid) -> Triple("✓ دانلودشده", Ui.GreenSoft, Ui.Green)
                                            isOwned -> Triple("◆ خریداری‌شده", Ui.PrimarySoft, Ui.PrimaryDeep)
                                            else -> when (item.mode) {
                                                "free" -> Triple("رایگان", Ui.GreenSoft, Ui.Green)
                                                "ad" -> Triple("با مشاهده تبلیغات", Ui.BlueSoft, Ui.BlueInk)
                                                "choice" -> Triple("${item.coins} سکه یا تبلیغ", Ui.GoldSoft, Ui.GoldInk)
                                                else -> Triple("${item.coins} سکه", Ui.GoldSoft, Ui.GoldInk)
                                            }
                                        }
                                        Surface(onClick = { selected = item }, shape = RoundedCornerShape(20.dp), color = Ui.Card, shadowElevation = 2.dp) {
                                            Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Box(Modifier.fillMaxWidth().aspectRatio(1.35f).clip(RoundedCornerShape(14.dp))) {
                                                    PackagePicture(repo, item.cover, Modifier.fillMaxSize(), RoundedCornerShape(14.dp))
                                                    // همیشه گوشهٔ چپ-پایین (مستقل از جهت RTL)
                                                    Text(
                                                        "⬇ ${item.downloads}", Modifier.align(AbsoluteAlignment.BottomLeft).absolutePadding(left = 8.dp, bottom = 3.dp),
                                                        fontSize = 12.sp, fontFamily = bikan, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1,
                                                        style = TextStyle(shadow = Shadow(color = Color.Black.copy(alpha = 0.85f), offset = Offset(0f, 2f), blurRadius = 8f))
                                                    )
                                                }
                                                Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Ui.Ink)
                                                    MiniBadge(priceText, badgeBg, badgeFg)
                                                }
                                            }
                                        }
                                    }
                                    if (catalog?.more == true) item(span = { GridItemSpan(maxLineSpan) }) {
                                        OutlinedButton(
                                            enabled = !loading, onClick = { scope.launch { load(true) } },
                                            shape = RoundedCornerShape(16.dp), border = BorderStroke(1.5.dp, Ui.Primary), modifier = Modifier.fillMaxWidth().height(46.dp)
                                        ) { Text("بسته‌های بیشتر", color = Ui.Primary, fontWeight = FontWeight.Bold) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        buy?.let { item ->
            AlertDialog(
                onDismissRequest = { buy = null }, shape = RoundedCornerShape(24.dp), containerColor = Ui.Card,
                title = { Text("خرید دائمی این بسته؟", fontWeight = FontWeight.Black, color = Ui.Ink) },
                text = {
                    Text(
                        "${item.title}\n${item.coins} سکه از کیف تو کم می‌شود و دانلود خودکار شروع می‌شود.\n" +
                                if (LearningIdentity.get(context).profile()?.registered != true) "برای بازیابی پس از نصب دوباره، حسابت را با گوگل یا نام کاربری ثبت کن."
                                else "با ورود دوباره به همین حساب، خریدت قابل بازیابی است.",
                        color = Ui.Sub, fontSize = 13.sp, lineHeight = 21.sp
                    )
                },
                confirmButton = {
                    Button(onClick = { buy = null; repo.acquire(item, "coins", context, purchaseOnly = true) }, shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = Ui.Primary)) { Text("تأیید خرید", fontWeight = FontWeight.Bold) }
                },
                dismissButton = { TextButton(onClick = { buy = null }) { Text("انصراف", color = Ui.Sub) } }
            )
        }
        remove?.let { (uuid, title) ->
            val projectNotice = if (repo.installedPackages("projects").any { it.first == uuid }) "\nنسخهٔ قابل‌ویرایش در «پروژه‌های من» حذف نمی‌شود." else ""
            AlertDialog(
                onDismissRequest = { remove = null }, shape = RoundedCornerShape(24.dp), containerColor = Ui.Card,
                title = { Text("حذف از حافظهٔ دستگاه؟", fontWeight = FontWeight.Black, color = Ui.Ink) },
                text = { Text("$title\nخرید دائمی حفظ می‌شود؛ دریافت تبلیغاتی پس از حذف دوباره تبلیغ می‌خواهد.$projectNotice", color = Ui.Sub, fontSize = 13.sp, lineHeight = 21.sp) },
                confirmButton = { TextButton(onClick = { scope.launch { repo.remove(uuid); remove = null; revision++ } }) { Text("حذف فایل‌های همین بسته", color = Ui.RedInk, fontWeight = FontWeight.Bold) } },
                dismissButton = { TextButton(onClick = { remove = null }) { Text("انصراف", color = Ui.Sub) } }
            )
        }
        preview?.let { part -> StoreImagePreview(part, repo) { preview = null } }
    }
}

// ───────────────────────── اجزای کوچک ─────────────────────────

/** فونت بیکان: فایل را با نام bikan.ttf در res/font بگذار. اگر نبود، فونت پیش‌فرض استفاده می‌شود. */
@Composable private fun rememberBikanFont(): FontFamily? {
    val ctx = LocalContext.current
    return remember {
        val id = ctx.resources.getIdentifier("bikan", "font", ctx.packageName)
        if (id != 0) FontFamily(Font(id)) else null
    }
}

@Composable private fun StoreTab(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(22.dp), color = if (selected) Ui.Primary else Color.Transparent) {
        Text(
            label, Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp), fontSize = 12.sp, textAlign = TextAlign.Center,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = if (selected) Color.White else Ui.Sub,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable private fun HeaderButton(text: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(20.dp), color = Ui.PrimarySoft) {
        Text(text, Modifier.padding(horizontal = 12.dp, vertical = 8.dp), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Ui.PrimaryDeep, maxLines = 1)
    }
}

private val KindOptions = listOf("" to "همه", "sprites" to "اسپرایت‌ها", "backdrops" to "پس‌زمینه‌ها", "sounds" to "صداها", "projects" to "پروژه‌ها")

@Composable private fun KindMenu(kind: String, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Surface(
            onClick = { open = true }, shape = RoundedCornerShape(20.dp),
            color = if (kind.isEmpty()) Ui.Bg else Ui.PrimarySoft,
            border = BorderStroke(1.dp, if (kind.isEmpty()) Ui.Line else Ui.Primary)
        ) {
            Text(
                "${if (kind.isEmpty()) "دسته‌بندی" else KindOptions.firstOrNull { it.first == kind }?.second ?: kind} ▾",
                Modifier.padding(horizontal = 12.dp, vertical = 8.dp), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Ui.PrimaryDeep, maxLines = 1
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            KindOptions.forEach { (id, label) ->
                DropdownMenuItem(text = { Text(label, fontSize = 13.sp) }, onClick = { onPick(id); open = false })
            }
        }
    }
}

@Composable private fun CoinPill(balance: String) {
    Surface(shape = RoundedCornerShape(30.dp), color = Ui.GoldSoft, border = BorderStroke(1.dp, Ui.Gold.copy(alpha = 0.5f))) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(16.dp).background(Ui.Gold, CircleShape))
            Text("$balance سکه", fontWeight = FontWeight.Black, fontSize = 12.sp, color = Ui.GoldInk, maxLines = 1)
        }
    }
}

@Composable private fun MiniBadge(text: String, bg: Color, fg: Color) {
    Surface(shape = RoundedCornerShape(10.dp), color = bg) {
        Text(text, Modifier.padding(horizontal = 8.dp, vertical = 3.dp), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = fg, maxLines = 1)
    }
}

@Composable private fun StatText(icon: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(icon, fontSize = 11.sp)
        Text(text, fontSize = 11.sp, color = Ui.Sub, fontWeight = FontWeight.Medium)
    }
}

@Composable private fun PackagePicture(repo: ContentStoreRepository, url: String?, modifier: Modifier, shape: RoundedCornerShape = RoundedCornerShape(12.dp)) {
    var picture by remember(url) { mutableStateOf<StorePicture?>(null) }
    LaunchedEffect(url) { picture = repo.picture(url) }
    Box(modifier.clip(shape).background(Ui.CoverBrush, shape), contentAlignment = Alignment.Center) {
        picture?.gif?.let { AnimatedStorePicture(it, Modifier.fillMaxSize()) }
            ?: picture?.bitmap?.let { Image(it.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
            ?: Text("✦", fontSize = 36.sp, color = Color(0xFF9166C9))
    }
}

@Composable private fun StoreEmpty(text: String) {
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(84.dp).background(Ui.PrimarySoft, CircleShape), contentAlignment = Alignment.Center) { Text("✧", fontSize = 40.sp, color = Ui.Primary) }
        Text(text, fontSize = 14.sp, color = Ui.Sub, fontWeight = FontWeight.Medium)
    }
}

internal fun kindLabel(kind: String) = when (kind) { "sprites" -> "اسپرایت"; "backdrops" -> "پس‌زمینه"; "sounds" -> "آهنگ و صدا"; "projects" -> "پروژهٔ کامل"; else -> kind }
private fun kindIcon(kind: String) = when (kind) { "sprites" -> "🐱"; "backdrops" -> "🌄"; "projects" -> "🧩"; else -> "♫" }
private fun sizeText(bytes: Long) = "%.1f MB".format(java.util.Locale.US, bytes / 1048576.0)