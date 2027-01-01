@file:OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)

package com.qurani.app

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.foundation.LocalOverscrollConfiguration
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.input.pointer.PointerEventPass
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.key
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.gestures.animateScrollBy
import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.math.abs

// ---------- Palette (light and dark, green and gold identity) ----------

private data class QColors(
    val bg: Color,
    val card: Color,
    val primary: Color,
    val primaryText: Color,
    val primarySoft: Color,
    val primaryMid: Color,
    val accent: Color,
    val orange: Color,
    val speed: Color,
    val muted: Color,
    val ink: Color,
    val highlight: Color,
    val danger: Color,
)

private val LightColors = QColors(
    bg = Color(0xFFF7F3E8),
    card = Color(0xFFFFFFFF),
    primary = Color(0xFF1B5E20),
    primaryText = Color(0xFF1B5E20),
    primarySoft = Color(0x141B5E20),
    primaryMid = Color(0x331B5E20),
    accent = Color(0xFFC9A227),
    orange = Color(0xFFF57C00),
    speed = Color(0xFF2E7D32),
    muted = Color(0xFF6B6B6B),
    ink = Color(0xFF1A1A1A),
    highlight = Color(0x66F5B942),
    danger = Color(0xFFB3261E),
)

private val DarkColors = QColors(
    bg = Color(0xFF0E130F),
    card = Color(0xFF1C241E),
    primary = Color(0xFF2E7D32),
    primaryText = Color(0xFF8FD49A),
    primarySoft = Color(0x338FD49A),
    primaryMid = Color(0x558FD49A),
    accent = Color(0xFFD4B24A),
    orange = Color(0xFFEF8A2E),
    speed = Color(0xFF388E3C),
    muted = Color(0xFF9AA39B),
    ink = Color(0xFFE8ECE6),
    highlight = Color(0x66C9A227),
    danger = Color(0xFFF2B8B5),
)

private val LocalQColors = staticCompositionLocalOf { LightColors }

private val Cream: Color @Composable get() = LocalQColors.current.bg
private val CardWhite: Color @Composable get() = LocalQColors.current.card
private val GreenMain: Color @Composable get() = LocalQColors.current.primary
private val PrimaryText: Color @Composable get() = LocalQColors.current.primaryText
private val PrimarySoft: Color @Composable get() = LocalQColors.current.primarySoft
private val PrimaryMid: Color @Composable get() = LocalQColors.current.primaryMid
private val Orange: Color @Composable get() = LocalQColors.current.orange
private val Muted: Color @Composable get() = LocalQColors.current.muted
private val Ink: Color @Composable get() = LocalQColors.current.ink
private val WordHighlight: Color @Composable get() = LocalQColors.current.highlight
private val Danger: Color @Composable get() = LocalQColors.current.danger

private val AmiriQuran = FontFamily(Font(R.font.amiri_quran))

// ---------- Unified spacing and sizes ----------
// 16 around the page content and the cards, 16 between separate cards.
// 8 inside a row that starts with an icon; 16 between the icon and its text.
// 16 from the right and the left in a row that has no icon on its right.
// 2 between rows, slots and bar segments.
// Every bar and every row is 64 high; the round button is 48 with a 32 icon.
// Row text is 20sp, title text is 24sp.
private val Gap = 8.dp
private val Pad = 16.dp
private val IconGap = 16.dp
private val Divider = 2.dp
private val Radius = 24.dp
private val IconSize = 32.dp
private val ButtonSize = 48.dp
private val SlotSize = 64.dp
private val RowHeight = 64.dp
private val BarHeight = 64.dp
private val RowFontSize = 20.sp
private val TitleFontSize = 24.sp
private val AyahFontSize = 32.sp

// The ayah text style: fixed size for every ayah.
private val AyahTextStyle = TextStyle(
    fontFamily = AmiriQuran,
    fontSize = AyahFontSize,
    lineHeight = AyahFontSize * 1.9f,
    textAlign = TextAlign.Center,
)

@Composable
fun QuraniApp(vm: PlayerViewModel) {
    val dark = when (vm.themeMode) {
        PlayerViewModel.THEME_LIGHT -> false
        PlayerViewModel.THEME_DARK -> true
        else -> isSystemInDarkTheme()
    }
    val colors = if (dark) DarkColors else LightColors
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window
        if (window != null) {
            window.statusBarColor = colors.bg.toArgb()
            window.navigationBarColor = colors.bg.toArgb()
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }
    CompositionLocalProvider(
        LocalQColors provides colors,
        LocalLayoutDirection provides LayoutDirection.Rtl,
    ) {
        Box(Modifier.fillMaxSize().background(Cream)) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f)) {
                    when (val s = vm.screen) {
                        Screen.Home -> HomeScreen(vm)
                        Screen.Saved -> SavedScreen(vm)
                        Screen.Sections -> SectionsScreen(vm)
                        Screen.AyahList -> AyahListScreen(vm)
                        is Screen.BucketList -> BucketScreen(vm, s.bucket)
                        Screen.Player -> PlayerScreen(vm)
                        Screen.Settings -> SettingsScreen(vm)
                        Screen.GapChoice -> GapChoiceScreen(vm)
                        Screen.DisplayMode -> DisplayModeScreen(vm)
                        Screen.Downloads -> DownloadsScreen(vm)
                        Screen.Done -> DoneScreen(vm)
                    }
                }
                if (vm.screen != Screen.Player && vm.ayahs.isNotEmpty()) MiniPlayerBar(vm)
            }
            val error = vm.errorMessage
            if (error != null) {
                ErrorSheet(error, vm::dismissError)
            }
        }
        BackHandler(enabled = vm.screen != Screen.Home) { vm.navigateBack() }
        // While something is loaded, back on the home screen keeps the app alive.
        val activity = LocalView.current.context as? android.app.Activity
        BackHandler(enabled = vm.screen == Screen.Home && vm.ayahs.isNotEmpty()) {
            activity?.moveTaskToBack(true)
        }
    }
}

// ---------- Bottom sheet pieces ----------

// One bottom sheet for the whole app: the page colour behind a card.
@Composable
private fun QSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Cream,
        shape = RoundedCornerShape(topStart = Radius, topEnd = Radius),
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(Pad),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius)).background(CardWhite),
            ) {
                SheetHandleRow()
                RowDivider()
                content()
            }
        }
    }
}

// Handle row of every sheet card: a 32 high row with a decorative 64 x 8 pill in the middle.
@Composable
private fun SheetHandleRow() {
    Box(
        modifier = Modifier.fillMaxWidth().height(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = 64.dp, height = 8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(PrimaryMid),
        )
    }
}

// Row of a sheet: icon in the round button, then the row text.
// Active rows use the darker active background.
@Composable
private fun SheetActionRow(
    text: String,
    @DrawableRes icon: Int,
    tint: Color,
    onClick: () -> Unit,
    active: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(RowHeight)
            .clickable(onClick = onClick)
            .padding(start = Gap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(IconGap),
    ) {
        Box(
            modifier = Modifier
                .size(ButtonSize)
                .clip(CircleShape)
                .background(if (active) PrimaryMid else PrimarySoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(IconSize),
            )
        }
        Text(
            text = text,
            color = Ink,
            fontSize = RowFontSize,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = Pad),
        )
    }
}

// Title row of the confirm sheet: same look as the top-bar title.
@Composable
private fun TitleRow(text: String) {
    Box(
        modifier = Modifier.fillMaxWidth().heightIn(min = RowHeight).padding(horizontal = Pad),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = Ink,
            fontSize = TitleFontSize,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// Description row: row text size, 16 on the sides and 8 above and below, no 64 height cap,
// 8 between lines.
@Composable
private fun DescriptionRow(text: String) {
    Text(
        text = text,
        color = Muted,
        fontSize = RowFontSize,
        lineHeight = 28.sp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Pad, vertical = Gap),
    )
}

// Error row: red description text.
@Composable
private fun ErrorRow(text: String) {
    Text(
        text = text,
        color = Danger,
        fontSize = 12.sp,
        lineHeight = 20.sp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Pad, vertical = Gap),
    )
}

@Composable
private fun DescriptionSheet(text: String, onDismiss: () -> Unit) {
    QSheet(onDismiss) {
        DescriptionRow(text)
    }
}

@Composable
private fun ErrorSheet(message: String, onDismiss: () -> Unit) {
    LaunchedEffect(message) {
        delay(3000)
        onDismiss()
    }
    QSheet(onDismiss) {
        ErrorRow(message)
    }
}

// ---------- Shared pieces ----------

// One row of a card on the page background. The card itself is drawn by the screen.
@Composable
private fun BigButton(
    text: String,
    description: String?,
    @DrawableRes icon: Int,
    onClick: () -> Unit,
) {
    var sheet by remember { mutableStateOf<String?>(null) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(RowHeight)
            .combinedClickable(
                onClick = onClick,
                onLongClick = description?.let { d -> { sheet = d } },
            )
            .padding(start = Gap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(IconGap),
    ) {
        Box(
            modifier = Modifier
                .size(ButtonSize)
                .clip(CircleShape)
                .background(PrimarySoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = PrimaryText,
                modifier = Modifier.size(IconSize),
            )
        }
        Text(
            text = text,
            color = Ink,
            fontSize = RowFontSize,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = Pad),
        )
    }
    sheet?.let { DescriptionSheet(it) { sheet = null } }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = PrimaryText,
        modifier = Modifier.padding(bottom = Gap),
    )
}

// Gap between segments of a bar; shows the page background and reaches the bar edges.
@Composable
private fun BarDivider() {
    Box(Modifier.width(Divider).fillMaxHeight().background(Cream))
}

// Gap between a button and anything next to it in a row; shows the page background
// and reaches the top and bottom edges of the slot.
@Composable
private fun ButtonDivider() {
    Box(Modifier.width(Divider).fillMaxHeight().background(Cream))
}

// Gap between rows inside a card; shows the page background.
@Composable
private fun RowDivider() {
    Box(Modifier.fillMaxWidth().height(Divider).background(Cream))
}

// A rounded pill bar with separate segments for the slots and the title.
@Composable
private fun TopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    rightSlot: (@Composable () -> Unit)? = null,
    leftSlot: (@Composable () -> Unit)? = null,
) {
    Box(Modifier.fillMaxWidth().padding(start = Pad, end = Pad, top = Pad)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(BarHeight)
                .clip(RoundedCornerShape(Radius))
                .background(CardWhite),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // RTL: the first box is on the right side of the bar.
            if (rightSlot != null) {
                Box(Modifier.width(SlotSize).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    rightSlot()
                }
                BarDivider()
            }
            Box(
                modifier = Modifier.weight(1f).padding(horizontal = Pad),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = title,
                    color = Ink,
                    fontSize = TitleFontSize,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
            if (leftSlot != null || onBack != null) {
                BarDivider()
                Box(Modifier.width(SlotSize).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    if (leftSlot != null) leftSlot() else if (onBack != null) {
                        IconTapButton(R.drawable.ic_back, "رجوع", onBack)
                    }
                }
            }
        }
    }
}

// Same design as the notification, in the app's row sizes.
@Composable
private fun MiniPlayerBar(vm: PlayerViewModel) {
    Box(Modifier.fillMaxWidth().padding(start = Pad, end = Pad, bottom = Pad)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(BarHeight)
                .clip(RoundedCornerShape(Radius))
                .background(CardWhite),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // RTL: the title is on the right and the close button on the far left.
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(onClick = vm::showPlayer)
                    .padding(horizontal = Pad),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = vm.sourceTitle,
                    color = Ink,
                    fontSize = TitleFontSize,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BarDivider()
            Box(Modifier.width(SlotSize).fillMaxHeight(), contentAlignment = Alignment.Center) {
                IconTapButton(
                    icon = if (vm.isPlaying) R.drawable.ic_pause else R.drawable.ic_play,
                    contentDescription = if (vm.isPlaying) "إيقاف مؤقت" else "تشغيل",
                    onClick = vm::togglePlay,
                )
            }
            BarDivider()
            Box(Modifier.width(SlotSize).fillMaxHeight(), contentAlignment = Alignment.Center) {
                IconTapButton(R.drawable.ic_close, "إغلاق", vm::closeFromNotification, tint = Danger)
            }
        }
    }
}

// One round button for the whole app: same size, same icon size.
@Composable
private fun CircleButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    background: Color,
    tint: Color,
    enabled: Boolean = true,
) {
    Box(
        modifier = Modifier
            .size(ButtonSize)
            .clip(CircleShape)
            .background(background)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = contentDescription,
            tint = tint.copy(alpha = if (enabled) 1f else 0.28f),
            modifier = Modifier.size(IconSize),
        )
    }
}

@Composable
private fun IconTapButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    tint: Color = PrimaryText,
) {
    CircleButton(
        icon = icon,
        contentDescription = contentDescription,
        onClick = onClick,
        background = PrimarySoft,
        tint = tint,
        enabled = enabled,
    )
}

// One bookmark icon for both states: dark background when the item is saved
// (the tap removes it), light background when it is not saved.
@Composable
private fun SaveIconButton(saved: Boolean, onClick: () -> Unit) {
    CircleButton(
        icon = R.drawable.ic_bookmark,
        contentDescription = if (saved) "إزالة من المحفوظات" else "حفظ",
        onClick = onClick,
        background = if (saved) PrimaryMid else PrimarySoft,
        tint = PrimaryText,
    )
}

// ---------- Home ----------

@Composable
private fun HomeScreen(vm: PlayerViewModel) {
    Column(Modifier.fillMaxSize()) {
        TopBar(
            title = "الرئيسية",
            rightSlot = { IconTapButton(R.drawable.ic_settings, "الإعدادات", vm::openSettings) },
            leftSlot = { IconTapButton(R.drawable.ic_check, "المنجز", vm::openDone) },
        )
        Column(Modifier.fillMaxSize().padding(Pad)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Radius))
                    .background(CardWhite),
            ) {
                BigButton(
                    text = "المحفوظات",
                    description = null,
                    icon = R.drawable.ic_bookmark,
                    onClick = vm::openSaved,
                )
                RowDivider()
                BigButton(
                    text = "القرآن الكريم",
                    description = null,
                    icon = R.drawable.ic_book,
                    onClick = vm::openSections,
                )
            }
        }
    }
}

// ---------- Sections ----------

@Composable
private fun SectionsScreen(vm: PlayerViewModel) {
    Column(Modifier.fillMaxSize()) {
        TopBar(
            title = "القرآن الكريم",
            onBack = vm::navigateBack,
            rightSlot = { IconTapButton(R.drawable.ic_home, "الرئيسية", vm::goHome) },
        )
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Pad),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Radius))
                    .background(CardWhite),
            ) {
                BigButton(
                    text = "آيات",
                    description = "آية الكرسي",
                    icon = R.drawable.ic_book,
                    onClick = vm::openAyahList,
                )
                Bucket.ALL.forEach { bucket ->
                    RowDivider()
                    BigButton(
                        text = bucket.title,
                        description = null,
                        icon = R.drawable.ic_book,
                        onClick = { vm.openBucket(bucket) },
                    )
                }
            }
        }
    }
}

// ---------- Lists ----------

private fun ayahCountText(surah: Surah): String = "${surah.ayahCount} آية"

private fun doneConfirmTitle(key: String): String =
    if (key.startsWith("s:")) "هل أتممت حفظ هذه السورة؟" else "هل أتممت حفظ هذه الآية؟"

private fun doneConfirmDescription(key: String): String {
    val word = if (key.startsWith("s:")) "السورة" else "الآية"
    return "الضغط على نعم يزيل $word من هذه القائمة ولإعادتها توجه لصفحة المنجزات بالقائمة الرئيسية من أقصى أعلى يسار الشاشة"
}

@Composable
private fun BucketScreen(vm: PlayerViewModel, bucket: Bucket) {
    var pendingDone by remember { mutableStateOf<String?>(null) }
    val items = vm.repo.surahsIn(bucket).filter { !vm.isDone("s:${it.surah}") }
    Column(Modifier.fillMaxSize()) {
        TopBar(
            title = bucket.title,
            onBack = vm::navigateBack,
            rightSlot = { IconTapButton(R.drawable.ic_home, "الرئيسية", vm::goHome) },
        )
        if (items.isEmpty()) {
            EmptyListText("لا توجد عناصر")
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(Pad),
                verticalArrangement = Arrangement.spacedBy(Pad),
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(Radius))
                            .background(CardWhite),
                    ) {
                        items.forEachIndexed { index, surah ->
                            val key = "s:${surah.surah}"
                            ListRow(
                                title = surah.name,
                                description = ayahCountText(surah),
                                previewing = vm.previewingKey == key,
                                saved = vm.isSaved(key),
                                done = false,
                                onOpen = { vm.openSurah(surah) },
                                onPreview = { vm.togglePreviewSurah(surah) },
                                onSave = { vm.toggleSaved(key) },
                                onDone = { pendingDone = key },
                            )
                            if (index < items.lastIndex) RowDivider()
                        }
                    }
                }
            }
        }
    }
    pendingDone?.let { key ->
        ConfirmDialog(
            title = doneConfirmTitle(key),
            description = doneConfirmDescription(key),
            onConfirm = {
                vm.addDone(key)
                pendingDone = null
            },
            onDismiss = { pendingDone = null },
        )
    }
}

@Composable
private fun AyahListScreen(vm: PlayerViewModel) {
    var pendingDone by remember { mutableStateOf<String?>(null) }
    val items = vm.repo.ayahItems.filter { !vm.isDone("a:${it.id}") }
    Column(Modifier.fillMaxSize()) {
        TopBar(
            title = "آيات",
            onBack = vm::navigateBack,
            rightSlot = { IconTapButton(R.drawable.ic_home, "الرئيسية", vm::goHome) },
        )
        if (items.isEmpty()) {
            EmptyListText("لا توجد عناصر")
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(Pad),
                verticalArrangement = Arrangement.spacedBy(Pad),
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(Radius))
                            .background(CardWhite),
                    ) {
                        items.forEachIndexed { index, entry ->
                            val key = "a:${entry.id}"
                            ListRow(
                                title = entry.title,
                                description = entry.subtitle,
                                previewing = vm.previewingKey == key,
                                saved = vm.isSaved(key),
                                done = false,
                                onOpen = { vm.openAyahItem(entry) },
                                onPreview = { vm.togglePreviewAyahItem(entry) },
                                onSave = { vm.toggleSaved(key) },
                                onDone = { pendingDone = key },
                            )
                            if (index < items.lastIndex) RowDivider()
                        }
                    }
                }
            }
        }
    }
    pendingDone?.let { key ->
        ConfirmDialog(
            title = doneConfirmTitle(key),
            description = doneConfirmDescription(key),
            onConfirm = {
                vm.addDone(key)
                pendingDone = null
            },
            onDismiss = { pendingDone = null },
        )
    }
}

@Composable
private fun SavedScreen(vm: PlayerViewModel) {
    var pendingAdd by remember { mutableStateOf<String?>(null) }
    var pendingRestore by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize()) {
        TopBar(
            title = "المحفوظات",
            onBack = vm::navigateBack,
            rightSlot = { IconTapButton(R.drawable.ic_home, "الرئيسية", vm::goHome) },
        )
        if (vm.savedKeys.isEmpty()) {
            EmptyListText("لا يوجد محفوظات بعد")
        } else {
            KeyList(vm, vm.savedKeys, pendingAdd = { pendingAdd = it }, pendingRestore = { pendingRestore = it })
        }
    }
    pendingAdd?.let { key ->
        ConfirmDialog(
            title = doneConfirmTitle(key),
            description = doneConfirmDescription(key),
            onConfirm = {
                vm.addDone(key)
                pendingAdd = null
            },
            onDismiss = { pendingAdd = null },
        )
    }
    pendingRestore?.let { key ->
        ConfirmDialog(
            title = "هل تريد إعادة العنصر لقائمته",
            description = null,
            onConfirm = {
                vm.removeDone(key)
                pendingRestore = null
            },
            onDismiss = { pendingRestore = null },
        )
    }
}

@Composable
private fun DoneScreen(vm: PlayerViewModel) {
    var pendingRestore by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize()) {
        TopBar(
            title = "المنجز",
            onBack = vm::navigateBack,
            rightSlot = { IconTapButton(R.drawable.ic_home, "الرئيسية", vm::goHome) },
        )
        if (vm.doneKeys.isEmpty()) {
            EmptyListText("لا توجد عناصر منجزة بعد")
        } else {
            KeyList(vm, vm.doneKeys, pendingAdd = null, pendingRestore = { pendingRestore = it })
        }
    }
    pendingRestore?.let { key ->
        ConfirmDialog(
            title = "هل تريد إعادة العنصر لقائمته",
            description = null,
            onConfirm = {
                vm.removeDone(key)
                pendingRestore = null
            },
            onDismiss = { pendingRestore = null },
        )
    }
}

@Composable
private fun EmptyListText(text: String) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 16.sp, color = Muted, textAlign = TextAlign.Center)
    }
}

@Composable
private fun KeyList(
    vm: PlayerViewModel,
    keys: List<String>,
    pendingAdd: ((String) -> Unit)?,
    pendingRestore: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(Pad),
        verticalArrangement = Arrangement.spacedBy(Pad),
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Radius))
                    .background(CardWhite),
            ) {
                keys.forEachIndexed { index, key ->
                    val surah = vm.repo.surahForKey(key)
                    val entry = vm.repo.itemForKey(key)
                    val done = vm.isDone(key)
                    if (surah != null) {
                        ListRow(
                            title = surah.name,
                            description = ayahCountText(surah),
                            previewing = vm.previewingKey == key,
                            saved = vm.isSaved(key),
                            done = done,
                            onOpen = { vm.openSurah(surah) },
                            onPreview = { vm.togglePreviewSurah(surah) },
                            onSave = { vm.toggleSaved(key) },
                            onDone = { if (done) pendingRestore(key) else pendingAdd?.invoke(key) },
                        )
                    } else if (entry != null) {
                        ListRow(
                            title = entry.title,
                            description = entry.subtitle,
                            previewing = vm.previewingKey == key,
                            saved = vm.isSaved(key),
                            done = done,
                            onOpen = { vm.openAyahItem(entry) },
                            onPreview = { vm.togglePreviewAyahItem(entry) },
                            onSave = { vm.toggleSaved(key) },
                            onDone = { if (done) pendingRestore(key) else pendingAdd?.invoke(key) },
                        )
                    }
                    if (index < keys.lastIndex) RowDivider()
                }
            }
        }
    }
}

@Composable
private fun ListRow(
    title: String,
    description: String?,
    previewing: Boolean,
    saved: Boolean,
    done: Boolean,
    onOpen: () -> Unit,
    onPreview: () -> Unit,
    onSave: () -> Unit,
    onDone: () -> Unit,
) {
    var sheet by remember { mutableStateOf<String?>(null) }
    val desc = description?.takeIf { it.isNotBlank() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(RowHeight)
            .combinedClickable(
                onClick = onOpen,
                onLongClick = desc?.let { d -> { sheet = d } },
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            fontSize = RowFontSize,
            fontWeight = FontWeight.Bold,
            color = Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = Pad),
        )
        ButtonDivider()
        // RTL: save sits to the right of the done button, next to it.
        Box(Modifier.width(SlotSize).fillMaxHeight(), contentAlignment = Alignment.Center) {
            SaveIconButton(saved = saved, onClick = onSave)
        }
        ButtonDivider()
        Box(Modifier.width(SlotSize).fillMaxHeight(), contentAlignment = Alignment.Center) {
            DoneIconButton(done = done, onClick = onDone)
        }
        ButtonDivider()
        Box(Modifier.width(SlotSize).fillMaxHeight(), contentAlignment = Alignment.Center) {
            CircleButton(
                icon = if (previewing) R.drawable.ic_pause else R.drawable.ic_play,
                contentDescription = "تعريف",
                onClick = onPreview,
                background = PrimarySoft,
                tint = PrimaryText,
            )
        }
    }
    sheet?.let { DescriptionSheet(it) { sheet = null } }
}

// One check icon for both states: dark background when the item is done
// (the tap removes it from Done), light background when it is not done.
@Composable
private fun DoneIconButton(done: Boolean, onClick: () -> Unit) {
    CircleButton(
        icon = R.drawable.ic_check,
        contentDescription = if (done) "إعادة لقائمته" else "منجز",
        onClick = onClick,
        background = if (done) PrimaryMid else PrimarySoft,
        tint = PrimaryText,
    )
}

@Composable
private fun ConfirmDialog(
    title: String,
    description: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    QSheet(onDismiss) {
        TitleRow(title)
        if (description != null) {
            RowDivider()
            DescriptionRow(description)
        }
        RowDivider()
        SheetActionRow(
            text = "نعم",
            icon = R.drawable.ic_check,
            tint = PrimaryText,
            onClick = onConfirm,
        )
        RowDivider()
        SheetActionRow(
            text = "لا",
            icon = R.drawable.ic_close,
            tint = Danger,
            onClick = onDismiss,
        )
    }
}

// ---------- Settings ----------

@Composable
private fun SettingsScreen(vm: PlayerViewModel) {
    Column(Modifier.fillMaxSize()) {
        TopBar(
            title = "الإعدادات",
            onBack = vm::navigateBack,
            rightSlot = { IconTapButton(R.drawable.ic_home, "الرئيسية", vm::goHome) },
        )
        Column(Modifier.fillMaxSize().padding(Pad)) {
            SectionLabel("التطبيق")
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Radius))
                    .background(CardWhite),
            ) {
                Column {
                    SettingsRow(
                        title = "وضع العرض",
                        description = vm.themeSummary,
                        onClick = vm::openDisplayMode,
                    )
                    RowDivider()
                    SettingsRow(
                        title = "مدة التوقف بين الآيات",
                        description = vm.gapSummary,
                        onClick = vm::openGapChoice,
                    )
                    RowDivider()
                    SettingsRow(
                        title = "التنزيلات",
                        description = if (vm.totalDownloadedBytes > 0L) {
                            "المحمّل: ${formatBytes(vm.totalDownloadedBytes)}"
                        } else {
                            "تحميل السور للاستماع بدون إنترنت"
                        },
                        onClick = vm::openDownloads,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsRow(
    title: String,
    description: String,
    onClick: () -> Unit,
) {
    var sheet by remember { mutableStateOf<String?>(null) }
    val desc = description.takeIf { it.isNotBlank() }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(RowHeight)
            .combinedClickable(
                onClick = onClick,
                onLongClick = desc?.let { d -> { sheet = d } },
            )
            .padding(horizontal = Pad),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = title,
            fontSize = RowFontSize,
            fontWeight = FontWeight.Bold,
            color = Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    sheet?.let { DescriptionSheet(it) { sheet = null } }
}

// Small Material 3 style toggle: 32 x 20 with a 14 dp thumb.
@Composable
private fun CompactToggle(checked: Boolean, onToggle: () -> Unit) {
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 16.dp else 2.dp,
        label = "thumbOffset",
    )
    Box(
        modifier = Modifier
            .size(width = 32.dp, height = 20.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (checked) GreenMain else PrimarySoft)
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(14.dp)
                .clip(CircleShape)
                .background(if (checked) Color.White else Muted),
        )
    }
}

@Composable
private fun GapChoiceScreen(vm: PlayerViewModel) {
    Column(Modifier.fillMaxSize()) {
        TopBar(
            title = "مدة التوقف بين الآيات",
            onBack = vm::navigateBack,
            rightSlot = { IconTapButton(R.drawable.ic_home, "الرئيسية", vm::goHome) },
        )
        Column(
            modifier = Modifier.fillMaxSize().padding(Pad),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Radius))
                    .background(CardWhite),
            ) {
                Column {
                    ChoiceRow(
                        title = "مدة الآية فقط",
                        description = "نفس مدة الآية كفترة توقف بين الآيات للتكرار خلف القارئ",
                        selected = vm.gapMode == 0,
                        onClick = {
                            vm.updateGapMode(0)
                            vm.navigateBack()
                        },
                    )
                    RowDivider()
                    ChoiceRow(
                        title = "مدة الآية وربع مدتها",
                        description = "مدة الآية + ربع مدتها كفترة توقف بين الآيات للتكرار خلف القارئ",
                        selected = vm.gapMode == 1,
                        onClick = {
                            vm.updateGapMode(1)
                            vm.navigateBack()
                        },
                    )
                    RowDivider()
                    ChoiceRow(
                        title = "مدة الآية ونصف مدتها",
                        description = "مدة الآية + نصف مدتها كفترة توقف بين الآيات للتكرار خلف القارئ",
                        selected = vm.gapMode == 2,
                        onClick = {
                            vm.updateGapMode(2)
                            vm.navigateBack()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun DisplayModeScreen(vm: PlayerViewModel) {
    Column(Modifier.fillMaxSize()) {
        TopBar(
            title = "وضع العرض",
            onBack = vm::navigateBack,
            rightSlot = { IconTapButton(R.drawable.ic_home, "الرئيسية", vm::goHome) },
        )
        Column(
            modifier = Modifier.fillMaxSize().padding(Pad),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Radius))
                    .background(CardWhite),
            ) {
                Column {
                    ChoiceRow(
                        title = "حسب النظام",
                        description = "يتبع وضع الجهاز",
                        selected = vm.themeMode == PlayerViewModel.THEME_SYSTEM,
                        onClick = {
                            vm.updateThemeMode(PlayerViewModel.THEME_SYSTEM)
                            vm.navigateBack()
                        },
                    )
                    RowDivider()
                    ChoiceRow(
                        title = "أبيض",
                        description = "وضع فاتح",
                        selected = vm.themeMode == PlayerViewModel.THEME_LIGHT,
                        onClick = {
                            vm.updateThemeMode(PlayerViewModel.THEME_LIGHT)
                            vm.navigateBack()
                        },
                    )
                    RowDivider()
                    ChoiceRow(
                        title = "داكن",
                        description = "وضع داكن",
                        selected = vm.themeMode == PlayerViewModel.THEME_DARK,
                        onClick = {
                            vm.updateThemeMode(PlayerViewModel.THEME_DARK)
                            vm.navigateBack()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ChoiceRow(
    title: String,
    description: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    var sheet by remember { mutableStateOf<String?>(null) }
    val desc = description?.takeIf { it.isNotBlank() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(RowHeight)
            .combinedClickable(
                onClick = onClick,
                onLongClick = desc?.let { d -> { sheet = d } },
            )
            .padding(horizontal = Pad),
        horizontalArrangement = Arrangement.spacedBy(IconGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            fontSize = RowFontSize,
            fontWeight = FontWeight.Bold,
            color = Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Box(
                modifier = Modifier
                    .size(ButtonSize)
                    .clip(CircleShape)
                    .background(PrimarySoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = "مختار",
                    tint = PrimaryText,
                    modifier = Modifier.size(IconSize),
                )
            }
        }
    }
    sheet?.let { DescriptionSheet(it) { sheet = null } }
}

private fun formatBytes(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) {
        String.format(Locale.US, "%.1f", mb) + " م.ب"
    } else {
        String.format(Locale.US, "%.0f", bytes / 1024.0) + " ك.ب"
    }
}

// ---------- Downloads ----------

@Composable
private fun DownloadsActionButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (enabled) PrimaryText else Muted,
            fontSize = RowFontSize,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun DownloadsScreen(vm: PlayerViewModel) {
    Column(Modifier.fillMaxSize()) {
        TopBar(
            title = "التنزيلات",
            onBack = vm::navigateBack,
            rightSlot = { IconTapButton(R.drawable.ic_home, "الرئيسية", vm::goHome) },
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(Pad),
            verticalArrangement = Arrangement.spacedBy(Pad),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(RowHeight)
                    .clip(RoundedCornerShape(Radius))
                    .background(CardWhite),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val allDownloaded = vm.repo.surahs.all { vm.downloads[it.surah]?.downloaded == true }
                val anyFile = vm.downloads.values.any { it.downloaded || it.downloading }
                DownloadsActionButton(
                    text = "تحميل الكل",
                    enabled = !allDownloaded,
                    onClick = vm::downloadAll,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                BarDivider()
                DownloadsActionButton(
                    text = "حذف الكل",
                    enabled = anyFile,
                    onClick = vm::deleteAll,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Radius))
                    .background(CardWhite),
            ) {
                vm.repo.surahs.forEachIndexed { index, surah ->
                    val state = vm.downloads[surah.surah] ?: DownloadState()
                    DownloadRow(
                        name = surah.name,
                        state = state,
                        onDownload = { vm.downloadSurah(surah.surah) },
                        onDelete = { vm.deleteSurah(surah.surah) },
                    )
                    if (index < vm.repo.surahs.lastIndex) RowDivider()
                }
            }
        }
    }
}

@Composable
private fun DownloadRow(
    name: String,
    state: DownloadState,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
) {
    var sheet by remember { mutableStateOf<String?>(null) }
    val desc = if (state.downloaded) formatBytes(state.sizeBytes) else null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(RowHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .pointerInput(desc) {
                    detectTapGestures(onLongPress = { desc?.let { sheet = it } })
                }
                .padding(horizontal = Pad),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = name,
                fontSize = RowFontSize,
                fontWeight = FontWeight.Bold,
                color = Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        ButtonDivider()
        Box(Modifier.width(SlotSize).fillMaxHeight(), contentAlignment = Alignment.Center) {
            when {
                state.downloading -> {
                    Box(
                        modifier = Modifier
                            .size(ButtonSize)
                            .clip(CircleShape)
                            .background(PrimarySoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${state.progress.coerceIn(0, 100)}",
                            color = PrimaryText,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                state.downloaded -> {
                    CircleButton(
                        icon = R.drawable.ic_delete,
                        contentDescription = "حذف التنزيل",
                        onClick = onDelete,
                        background = PrimarySoft,
                        tint = Danger,
                    )
                }
                else -> {
                    CircleButton(
                        icon = R.drawable.ic_download,
                        contentDescription = "تنزيل السورة",
                        onClick = onDownload,
                        background = PrimarySoft,
                        tint = PrimaryText,
                    )
                }
            }
        }
    }
    sheet?.let { DescriptionSheet(it) { sheet = null } }
}

// ---------- Player ----------

@Composable
private fun PlayerScreen(vm: PlayerViewModel) {
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    var moreOpen by remember { mutableStateOf(false) }
    var pendingPlayerDone by remember { mutableStateOf<String?>(null) }
    val slowed = vm.speed < 0.99f

    Column(Modifier.fillMaxSize().background(Cream)) {
        // The title is the row text of the opened item only.
        TopBar(
            title = vm.sourceTitle,
            onBack = vm::leavePlayer,
            rightSlot = { IconTapButton(R.drawable.ic_home, "الرئيسية", vm::homeFromPlayer) },
        )
        Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(Pad)) {
            BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
                val density = LocalDensity.current
                val ayahStyle = remember(density) {
                    AyahTextStyle.copy(
                        fontSize = with(density) { 24.dp.toSp() },
                        lineHeight = with(density) { 45.6f.dp.toSp() },
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        // A swipe toward a side with no card is dropped before the pagers see it.
                        .pointerInput(vm) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                var blocked: Boolean? = null
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) break
                                    val moved = change.position - down.position
                                    val touchSlop = viewConfiguration.touchSlop
                                    if (blocked == null && (abs(moved.x) > touchSlop || abs(moved.y) > touchSlop)) {
                                        // Right goes to the next ayah, up to the next source.
                                        blocked = if (abs(moved.x) >= abs(moved.y)) {
                                            !vm.hasAyahCard(if (moved.x > 0) 1 else -1)
                                        } else {
                                            !vm.hasSourceCard(if (moved.y < 0) 1 else -1)
                                        }
                                    }
                                    if (blocked == true) change.consume()
                                }
                            }
                        }
                        .pointerInput(vm) {
                            val touchSlop = viewConfiguration.touchSlop
                            val tapDelayMs = 256L
                            val bandPx = 128.dp.toPx()
                            val dividerPx = 2.dp.toPx()
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val topZone = (size.height - bandPx - dividerPx * 2) / 2f
                                val bandTop = topZone + dividerPx
                                val bandBottom = bandTop + bandPx
                                val onText = down.position.y in bandTop..bandBottom
                                var swiped = down.isConsumed
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null) break
                                    // The pagers consume swipes; only clean taps are handled here.
                                    if (change.isConsumed ||
                                        (change.position - down.position).getDistance() > touchSlop
                                    ) swiped = true
                                    if (!change.pressed) break
                                }
                                if (swiped) return@awaitEachGesture
                                if (onText) {
                                    // On the ayah band: one tap repeats the ayah,
                                    // two taps in a row restart the source.
                                    val second = withTimeoutOrNull(tapDelayMs) {
                                        awaitFirstDown(requireUnconsumed = false)
                                    }
                                    if (second != null) {
                                        var swipe = second.isConsumed
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == second.id } ?: break
                                            if (change.isConsumed ||
                                                (change.position - second.position).getDistance() > touchSlop
                                            ) swipe = true
                                            if (!change.pressed) break
                                        }
                                        // A swipe right after a tap is only a swipe.
                                        if (!swipe) vm.restartSource()
                                    } else {
                                        vm.repeatCurrentAyah()
                                    }
                                } else {
                                    // Outside the band: one tap toggles play/pause.
                                    vm.togglePlay()
                                }
                            }
                        },
                ) {
                    // No glow at the ends of the card pagers.
                    CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
                        AyahPagers(vm, ayahStyle)
                    }
                }
            }
        }

        Box(Modifier.fillMaxWidth().padding(start = Pad, end = Pad, bottom = Pad)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(BarHeight)
                    .clip(RoundedCornerShape(Radius))
                    .background(CardWhite),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // RTL order from the right: more, speed, read-along, repeat ayah, sequential.
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    CircleButton(
                        icon = R.drawable.ic_more,
                        contentDescription = "المزيد",
                        onClick = { moreOpen = true },
                        background = PrimarySoft,
                        tint = PrimaryText,
                    )
                }
                BarDivider()
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    SpeedButton(slow = slowed, onClick = vm::toggleSpeed)
                }
                BarDivider()
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    ReadAlongButton(active = vm.readAlong, onClick = vm::toggleReadAlong)
                }
                BarDivider()
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    RepeatLetterButton(
                        letter = "آ",
                        contentDescription = "تكرار الآية باستمرار",
                        active = vm.repeatAyah,
                        onClick = vm::toggleRepeatAyah,
                    )
                }
                BarDivider()
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    CircleButton(
                        icon = R.drawable.ic_sequential,
                        contentDescription = "تشغيل القائمة متسلسلة",
                        onClick = vm::toggleSequential,
                        background = if (vm.sequential) PrimaryMid else PrimarySoft,
                        tint = PrimaryText,
                    )
                }
            }
        }
    }

    if (moreOpen) {
        QSheet(onDismiss = { moreOpen = false }) {
            if (vm.currentKey() != null) {
                val done = vm.currentDone()
                SheetActionRow(
                    text = if (done) "إزالة من المنجز" else "المنجز",
                    icon = R.drawable.ic_check,
                    tint = PrimaryText,
                    onClick = {
                        pendingPlayerDone = vm.currentKey()
                        moreOpen = false
                    },
                    active = done,
                )
                RowDivider()
                val saved = vm.currentSaved()
                SheetActionRow(
                    text = if (saved) "إزالة من المحفوظات" else "الحفظ",
                    icon = R.drawable.ic_bookmark,
                    tint = PrimaryText,
                    onClick = {
                        vm.toggleCurrentSaved()
                        moreOpen = false
                    },
                    active = saved,
                )
            }
        }
    }

    pendingPlayerDone?.let { key ->
        val done = vm.isDone(key)
        ConfirmDialog(
            title = if (done) "هل تريد إعادة العنصر لقائمته" else doneConfirmTitle(key),
            description = if (done) null else doneConfirmDescription(key),
            onConfirm = {
                if (done) vm.removeDone(key) else vm.addDone(key)
                pendingPlayerDone = null
            },
            onDismiss = { pendingPlayerDone = null },
        )
    }
}

// Speed button: one background for both speeds.
@Composable
private fun SpeedButton(slow: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(ButtonSize)
            .clip(CircleShape)
            .background(PrimarySoft)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (slow) "x0.75" else "x1",
            color = if (slow) Orange else PrimaryText,
            fontSize = if (slow) 12.sp else 20.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

// Repeat button with the repeat symbol and the letter "آ" in the middle:
// loops the current ayah.
@Composable
private fun RepeatLetterButton(
    letter: String,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val tint = PrimaryText
    Box(
        modifier = Modifier
            .size(ButtonSize)
            .clip(CircleShape)
            .background(if (active) PrimaryMid else PrimarySoft)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_cycle),
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(IconSize),
        )
        Text(
            text = letter,
            color = tint,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

// Split the ayah text into parts at whole words; every part fits two lines.
private fun splitAyahParts(measurer: TextMeasurer, text: String, maxWidth: Int, style: TextStyle): List<IntRange> {
    val words = text.split(' ')
    if (words.isEmpty()) return emptyList()
    val parts = mutableListOf<IntRange>()
    var start = 0
    while (start < words.size) {
        var lo = start
        var hi = words.size - 1
        var best = start
        while (lo <= hi) {
            val mid = (lo + hi) / 2
            val candidate = words.subList(start, mid + 1).joinToString(" ")
            val lines = measurer.measure(
                text = AnnotatedString(candidate),
                style = style,
                constraints = Constraints(maxWidth = maxWidth.coerceAtLeast(1)),
            ).lineCount
            if (lines <= 2) {
                best = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        parts.add(start..best)
        start = best + 1
    }
    return parts
}

// Sources scroll up and down; the ayahs of the open source scroll sideways.
@Composable
private fun AyahPagers(vm: PlayerViewModel, style: TextStyle) {
    key(vm.isSurahSource()) {
        val count = vm.sourceCount()
        val position = vm.sourcePosition()
        val state = remember { PagerState(currentPage = position) { count } }
        val rewinding = SyncPager(state, position, vm::holdForSwipe, vm::openSourceAt)
        // The card being left keeps the ayah it was showing until it is off screen.
        val last = remember { arrayOfNulls<Pair<Int, Ayah?>>(1) }
        val ayah = vm.currentAyah()
        SideEffect {
            if (state.currentPage == position && !state.isScrollInProgress) last[0] = position to ayah
        }
        VerticalPager(
            state = state,
            modifier = Modifier.fillMaxSize().nestedScroll(rememberHardEnds(state, true)),
            pageSpacing = Pad,
        ) { page ->
            if (page == position) {
                SourcePager(vm, position, style)
            } else {
                val left = last[0]
                AyahCardBody(
                    ayah = if (left != null && left.first == page) left.second else vm.sourceFirstAyah(page),
                    activeWord = -1,
                    style = style,
                    showPaused = false,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        if (rewinding) TouchBlocker()
    }
}

// Covers a moving card so that touches do not reach it.
@Composable
private fun TouchBlocker() {
    Box(
        Modifier.fillMaxSize().pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) awaitPointerEvent().changes.forEach { it.consume() }
            }
        },
    )
}

@Composable
private fun SourcePager(vm: PlayerViewModel, source: Int, style: TextStyle) {
    val first = vm.firstIndex()
    val count = vm.ayahs.size - first
    val target = (vm.index - first).coerceIn(0, (count - 1).coerceAtLeast(0))
    // Not saveable: a source opened again starts from its current ayah.
    val state = remember(source) { PagerState(currentPage = target) { count } }
    val rewinding = SyncPager(state, target, vm::holdForSwipe) { page -> vm.goToAyah(page + first) }
    Box(Modifier.fillMaxSize()) {
        HorizontalPager(
            state = state,
            modifier = Modifier.fillMaxSize().nestedScroll(rememberHardEnds(state, false)),
            pageSpacing = Pad,
        ) { page ->
            val current = page == target
            AyahCardBody(
                ayah = if (current) vm.currentAyah() else vm.ayahAt(page + first),
                activeWord = if (current) vm.wordIndex else -1,
                style = style,
                showPaused = current && vm.currentAyah() != null && !vm.isPlaying && !vm.inGap && !vm.swiping,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (rewinding) TouchBlocker()
    }
}

// Keeps a pager and the player on the same page, in both directions.
@Composable
private fun SyncPager(state: PagerState, target: Int, onDrag: () -> Unit, onSettled: (Int) -> Unit): Boolean {
    var rewinding by remember(state) { mutableStateOf(false) }
    val latestDrag by rememberUpdatedState(onDrag)
    val latestSettled by rememberUpdatedState(onSettled)
    // Page where the finger started dragging, or -1.
    val dragFrom = remember(state) { intArrayOf(-1) }

    LaunchedEffect(state) {
        state.interactionSource.interactions.collectLatest {
            if (it is DragInteraction.Start) {
                if (dragFrom[0] < 0) {
                    dragFrom[0] = state.currentPage
                    latestDrag()
                }
            } else if (it is DragInteraction.Stop || it is DragInteraction.Cancel) {
                withFrameNanos { }
                snapshotFlow { state.isScrollInProgress }.first { moving -> !moving }
                dragFrom[0] = -1
                val page = state.currentPage
                // Rest exactly on the card, leaving no scroll distance behind.
                state.scrollToPage(page)
                latestSettled(page)
            }
        }
    }
    LaunchedEffect(state, target) {
        if (dragFrom[0] < 0) glideTo(state, target) { rewinding = it }
    }
    return rewinding
}

// Stops a finger from moving the first or last card further out.
@Composable
private fun rememberHardEnds(state: PagerState, vertical: Boolean): NestedScrollConnection =
    remember(state, vertical) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                // Positive means toward the next card: right, or up.
                val forward = if (vertical) -available.y else available.x
                val position = state.currentPage + state.currentPageOffsetFraction
                val outward = (forward > 0f && position > state.pageCount - 1.5f) ||
                    (forward < 0f && position < 0.5f)
                return when {
                    !outward -> Offset.Zero
                    vertical -> Offset(0f, available.y)
                    else -> Offset(available.x, 0f)
                }
            }
        }
    }

// Scrolls through every card up to the page, in a short fixed time.
private suspend fun glideTo(state: PagerState, page: Int, onRewind: (Boolean) -> Unit) {
    val pages = page - state.currentPage - state.currentPageOffsetFraction
    if (pages == 0f) return
    val stride = state.layoutInfo.pageSize + state.layoutInfo.pageSpacing
    val rewind = abs(pages) > 1.5f
    try {
        if (rewind) onRewind(true)
        if (stride > 0) state.animateScrollBy(pages * stride, tween(if (rewind) 512 else 256))
        state.scrollToPage(page)
    } catch (e: CancellationException) {
        // A finger took over the scroll; keep the caller running.
        currentCoroutineContext().ensureActive()
    } finally {
        onRewind(false)
    }
}

// One full ayah card: top empty zone, fixed two-line text band and bottom empty
// zone, separated by real background-coloured gaps.
@Composable
private fun AyahCardBody(
    ayah: Ayah?,
    activeWord: Int,
    style: TextStyle,
    showPaused: Boolean,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val highlight = WordHighlight
    val ink = Ink
    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(Radius))
            .background(CardWhite),
    ) {
        val padPx = with(density) { Pad.toPx() }
        val availW = constraints.maxWidth - (padPx * 2).toInt()
        val measurer = rememberTextMeasurer()
        val words = remember(ayah?.text) { ayah?.text?.split(' ') ?: emptyList() }
        val parts = remember(ayah?.text, availW, style) {
            if (ayah == null || availW <= 0) emptyList() else splitAyahParts(measurer, ayah.text, availW, style)
        }
        val active = if (ayah != null && ayah.words.size == words.size && activeWord in words.indices) activeWord else -1
        val partIndex = if (active >= 0) parts.indexOfFirst { active in it }.coerceAtLeast(0) else 0
        val part = parts.getOrNull(partIndex)
        val partText = if (part != null) words.subList(part.first, part.last + 1).joinToString(" ") else ""
        val activeLocal = if (part != null && active >= 0) active - part.first else -1
        val annotated = remember(partText, activeLocal, highlight, ink) {
            buildAnnotatedString {
                val partsWords = partText.split(' ')
                for (i in partsWords.indices) {
                    if (i > 0) append(' ')
                    if (i == activeLocal) {
                        withStyle(SpanStyle(background = highlight, color = ink)) { append(partsWords[i]) }
                    } else {
                        append(partsWords[i])
                    }
                }
            }
        }
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth())
                Box(Modifier.fillMaxWidth().height(Divider).background(Cream))
                Box(
                    modifier = Modifier.fillMaxWidth().height(128.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (ayah != null) {
                        Text(
                            text = annotated,
                            style = style.copy(color = ink),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = Pad),
                        )
                    }
                }
                Box(Modifier.fillMaxWidth().height(Divider).background(Cream))
                Box(Modifier.weight(1f).fillMaxWidth())
            }
            if (showPaused) {
                Box(
                    modifier = Modifier.align(Alignment.Center).size(192.dp).clip(CircleShape).background(PrimarySoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_play),
                        contentDescription = "تشغيل",
                        tint = PrimaryText,
                        modifier = Modifier.size(128.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ReadAlongButton(active: Boolean, onClick: () -> Unit) {
    CircleButton(
        icon = R.drawable.ic_book,
        contentDescription = "القراءة مع المقرئ",
        onClick = onClick,
        background = if (active) PrimaryMid else PrimarySoft,
        tint = PrimaryText,
    )
}
