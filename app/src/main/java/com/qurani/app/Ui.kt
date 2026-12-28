package com.qurani.app

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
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
// One gap (8) inside a control (an icon and its text).
// One edge padding (16) for the screen and the cards, and one gap (12) between blocks.
// One divider (2) between rows and between a button and anything next to it.
private val Gap = 8.dp
private val Pad = 16.dp
private val BlockGap = 12.dp
private val Divider = 2.dp
private val Radius = 24.dp
private val IconSize = 24.dp
private val ButtonSize = 44.dp
private val SlotSize = 64.dp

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
            ErrorBanner(vm.errorMessage, vm::dismissError)
        }
        BackHandler(enabled = vm.screen != Screen.Home) { vm.navigateBack() }
    }
}

// ---------- Shared pieces ----------

// One row of a card on the page background. The card itself is drawn by the screen.
@Composable
private fun BigButton(
    text: String,
    subtitle: String?,
    @DrawableRes icon: Int,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(76.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = Pad),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Gap),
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
            Column(Modifier.weight(1f)) {
                Text(
                    text = text,
                    color = Ink,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        color = Muted,
                        fontSize = 14.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        color = PrimaryText,
        modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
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
                .height(56.dp)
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
                    fontSize = 20.sp,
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

// One round button for the whole app: same size, same icon size, same gap.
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

@Composable
private fun SaveIconButton(saved: Boolean, onClick: () -> Unit) {
    CircleButton(
        icon = if (saved) R.drawable.ic_bookmark_remove else R.drawable.ic_bookmark,
        contentDescription = if (saved) "إزالة من المحفوظات" else "حفظ",
        onClick = onClick,
        background = PrimarySoft,
        tint = PrimaryText,
    )
}

@Composable
private fun ErrorBanner(message: String?, onDismiss: () -> Unit) {
    if (message == null) return
    Box(
        modifier = Modifier.fillMaxSize().padding(top = 84.dp, start = 24.dp, end = 24.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Text(
            text = message,
            color = Color.White,
            fontSize = 18.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xE6B3261E))
                .clickable(onClick = onDismiss)
                .padding(horizontal = 20.dp, vertical = 14.dp),
        )
    }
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
                    subtitle = null,
                    icon = R.drawable.ic_bookmark,
                    onClick = vm::openSaved,
                )
                RowDivider()
                BigButton(
                    text = "القرآن الكريم",
                    subtitle = null,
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
                    subtitle = "آية الكرسي",
                    icon = R.drawable.ic_book,
                    onClick = vm::openAyahList,
                )
                Bucket.ALL.forEach { bucket ->
                    RowDivider()
                    BigButton(
                        text = bucket.title,
                        subtitle = null,
                        icon = R.drawable.ic_book,
                        onClick = { vm.openBucket(bucket) },
                    )
                }
            }
        }
    }
}

// ---------- Lists ----------

private fun ayahCountText(surah: Surah): String = "${toArabic(surah.ayahCount)} آية"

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
                                subtitle = ayahCountText(surah),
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
                                subtitle = entry.subtitle,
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
        Text(text, fontSize = 22.sp, color = Muted, textAlign = TextAlign.Center)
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
                            subtitle = ayahCountText(surah),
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
                            subtitle = entry.subtitle,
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
    subtitle: String,
    previewing: Boolean,
    saved: Boolean,
    done: Boolean,
    onOpen: () -> Unit,
    onPreview: () -> Unit,
    onSave: () -> Unit,
    onDone: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clickable(onClick = onOpen),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(Pad)) {
            Text(
                text = title,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(subtitle, fontSize = 14.sp, color = Muted)
        }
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
}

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
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardWhite,
        title = {
            Text(
                text = title,
                color = Ink,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        text = if (description != null) {
            {
                Text(
                    text = description,
                    color = Muted,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            null
        },
        confirmButton = {
            // One card with two equal halves: yes and no.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ButtonSize + BlockGap * 2)
                    .clip(RoundedCornerShape(Radius))
                    .background(CardWhite),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DialogButton(
                    text = "نعم",
                    icon = R.drawable.ic_check,
                    iconBackground = PrimarySoft,
                    tint = PrimaryText,
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f),
                )
                BarDivider()
                DialogButton(
                    text = "لا",
                    icon = R.drawable.ic_close,
                    iconBackground = PrimarySoft,
                    tint = Danger,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
            }
        },
    )
}

@Composable
private fun DialogButton(
    text: String,
    @DrawableRes icon: Int,
    iconBackground: Color,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxHeight()
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(Gap, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(ButtonSize)
                .clip(CircleShape)
                .background(iconBackground),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(IconSize),
            )
        }
        Text(text, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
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
                        subtitle = vm.themeSummary,
                        onClick = vm::openDisplayMode,
                    )
                    RowDivider()
                    SettingsRow(
                        title = "مدة التوقف بين الآيات",
                        subtitle = vm.gapSummary,
                        onClick = vm::openGapChoice,
                    )
                    RowDivider()
                    SettingsRow(
                        title = "التنزيلات",
                        subtitle = if (vm.totalDownloadedBytes > 0L) {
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
    subtitle: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = Pad, vertical = Pad),
    ) {
        Text(
            text = title,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = Ink,
        )
        Spacer(Modifier.height(4.dp))
        Text(subtitle, fontSize = 14.sp, color = Muted)
    }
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
            rightSlot = {
                // The thumb must move to the right when it is on.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    CompactToggle(checked = vm.gapEnabled, onToggle = { vm.updateGapEnabled(!vm.gapEnabled) })
                }
            },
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = Pad, vertical = Pad),
        horizontalArrangement = Arrangement.spacedBy(Gap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Ink,
            )
            if (!description.isNullOrEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(description, fontSize = 14.sp, color = Muted)
            }
        }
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
}

private fun formatBytes(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    val raw = if (mb >= 1.0) {
        String.format(Locale.US, "%.1f", mb) + " م.ب"
    } else {
        String.format(Locale.US, "%.0f", bytes / 1024.0) + " ك.ب"
    }
    return raw.map { c ->
        when {
            c in '0'..'9' -> '٠' + (c - '0')
            c == '.' -> '٫'
            else -> c
        }
    }.joinToString("")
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
        modifier = modifier
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (enabled) PrimaryText else Muted,
            fontSize = 20.sp,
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
            Text(
                text = "القارئ: ${vm.repo.active.name}",
                fontSize = 14.sp,
                color = Muted,
                modifier = Modifier.padding(start = 8.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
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
            if (vm.totalDownloadedBytes > 0L) {
                Text(
                    text = "المحمّل: ${formatBytes(vm.totalDownloadedBytes)}",
                    fontSize = 14.sp,
                    color = Muted,
                    modifier = Modifier.padding(start = 8.dp),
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(Pad)) {
            Text(
                text = name,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            val status = when {
                state.downloaded -> "محمّلة · ${formatBytes(state.sizeBytes)}"
                state.downloading -> "جارٍ التنزيل ${toArabic(state.progress.coerceIn(0, 100))}٪"
                state.failed -> "تعذر التنزيل، اضغط لإعادة المحاولة"
                else -> "غير محمّلة"
            }
            Text(status, fontSize = 14.sp, color = if (state.failed) Danger else Muted)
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
                            text = toArabic(state.progress.coerceIn(0, 100)),
                            color = PrimaryText,
                            fontSize = 15.sp,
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
}

// ---------- Player ----------

@Composable
private fun PlayerScreen(vm: PlayerViewModel) {
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    Column(Modifier.fillMaxSize().background(Cream)) {
        // No title here: the pill bar holds five equal segments: speed,
        // read-along, save, repeat-source and back.
        Box(Modifier.fillMaxWidth().padding(start = Pad, end = Pad, top = Pad)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(Radius))
                    .background(CardWhite),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // RTL: the first segment sits on the right side of the bar.
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    SpeedButton(vm.speed, vm::toggleSpeed)
                }
                BarDivider()
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    ReadAlongButton(active = vm.readAlong, onClick = vm::toggleReadAlong)
                }
                BarDivider()
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    if (vm.currentKey() != null) {
                        SaveIconButton(saved = vm.currentSaved(), onClick = vm::toggleCurrentSaved)
                    }
                }
                BarDivider()
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    RepeatLetterButton(
                        letter = "س",
                        contentDescription = "تكرار السورة باستمرار",
                        active = vm.repeatSurah,
                        onClick = vm::toggleRepeatSurah,
                    )
                }
                BarDivider()
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    IconTapButton(R.drawable.ic_back, "رجوع", vm::leavePlayer)
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(Pad)
                .clip(RoundedCornerShape(Radius))
                .background(CardWhite)
                .pointerInput(vm) {
                    val touchSlop = viewConfiguration.touchSlop
                    val threshold = 48.dp.toPx()
                    val longPressMs = 250L
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        // 0 = long press, 1 = tap, 2 = drag.
                        var outcome = 0
                        var endX = down.position.x
                        var endY = down.position.y
                        withTimeoutOrNull(longPressMs) {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || !change.pressed) {
                                    outcome = 1
                                    break
                                }
                                endX = change.position.x
                                endY = change.position.y
                                if (abs(endX - down.position.x) > touchSlop ||
                                    abs(endY - down.position.y) > touchSlop
                                ) {
                                    outcome = 2
                                    break
                                }
                            }
                        }
                        if (outcome == 0) {
                            // Long press: temporary 0.75 speed while the finger stays down.
                            vm.beginHoldSpeed()
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null || !change.pressed) break
                                    endX = change.position.x
                                    endY = change.position.y
                                }
                            } finally {
                                vm.endHoldSpeed()
                            }
                        } else if (outcome == 1) {
                            vm.togglePlay()
                        } else {
                            // Finish the drag, then use its direction at release.
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || !change.pressed) break
                                endX = change.position.x
                                endY = change.position.y
                            }
                            val dx = endX - down.position.x
                            val dy = endY - down.position.y
                            if (abs(dx) >= abs(dy)) {
                                // Right swipe shows the next piece, left swipe the previous one.
                                if (dx > threshold) vm.goNext()
                                else if (dx < -threshold) vm.goPrev()
                            } else {
                                // Up swipe opens the next surah/item, down swipe the previous one.
                                if (dy < -threshold) vm.goNextSource()
                                else if (dy > threshold) vm.goPrevSource()
                            }
                        }
                    }
                }
                .padding(Pad),
            contentAlignment = Alignment.Center,
        ) {
            val ayah = vm.currentAyah()
            if (ayah != null) {
                val measurer = rememberTextMeasurer()
                val width = constraints.maxWidth
                val height = constraints.maxHeight
                val size = remember(ayah.text, width, height) {
                    fitTextSize(measurer, ayah.text, width, height)
                }
                AyahText(vm, ayah, size, Modifier.fillMaxWidth())
            }
        }

        Box(Modifier.fillMaxWidth().padding(start = Pad, end = Pad, bottom = Pad)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ButtonSize + BlockGap * 2)
                    .clip(RoundedCornerShape(Radius))
                    .background(CardWhite),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // RTL order: far right first. Five equal segments.
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    RepeatLetterButton(
                        letter = "آ",
                        contentDescription = "تكرار الآية الحالية",
                        active = false,
                        onClick = vm::repeatCurrentAyah,
                    )
                }
                BarDivider()
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    IconTapButton(R.drawable.ic_prev, "الآية السابقة", vm::goPrev, enabled = vm.canGoPrev())
                }
                BarDivider()
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    PlayPauseButton(active = vm.isPlaying || vm.inGap, onClick = vm::togglePlay)
                }
                BarDivider()
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    IconTapButton(
                        R.drawable.ic_next,
                        "الآية التالية",
                        vm::goNext,
                        enabled = vm.canGoNext(),
                    )
                }
                BarDivider()
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    RepeatLetterButton(
                        letter = "س",
                        contentDescription = "تكرار السورة من أولها",
                        active = false,
                        onClick = vm::repeatSurahFromStart,
                    )
                }
            }
        }
    }
}

// Repeat button with a small letter inside the icon: "آ" repeats the current
// piece, "س" loops the whole source from its beginning.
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
            painter = painterResource(R.drawable.ic_repeat),
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(IconSize),
        )
        Text(
            text = letter,
            color = tint,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

// Largest font size (up to 34sp) that shows the whole text inside the box
// without clipping it.
private fun fitTextSize(
    measurer: TextMeasurer,
    text: String,
    maxWidth: Int,
    maxHeight: Int,
): TextUnit {
    if (maxWidth <= 0 || maxHeight <= 0) return 12.sp
    for (size in 34 downTo 12) {
        val result = measurer.measure(
            text = text,
            style = TextStyle(
                fontFamily = AmiriQuran,
                fontSize = size.sp,
                lineHeight = (size * 1.9f).sp,
                textAlign = TextAlign.Center,
            ),
            constraints = Constraints(maxWidth = maxWidth),
        )
        if (result.size.width <= maxWidth && result.size.height <= maxHeight) return size.sp
    }
    return 12.sp
}

// One ayah of King Fahd words with the word being recited highlighted.
@Composable
private fun AyahText(vm: PlayerViewModel, ayah: Ayah, size: TextUnit, modifier: Modifier) {
    val active = vm.wordIndex
    val highlight = WordHighlight
    val ink = Ink
    val text = remember(ayah.text, ayah.words.size, active, highlight, ink) {
        val parts = ayah.text.split(' ')
        val word = if (ayah.words.size == parts.size && active in parts.indices) active else -1
        buildAnnotatedString {
            for (i in parts.indices) {
                if (i > 0) append(' ')
                if (i == word) {
                    withStyle(SpanStyle(background = highlight, color = ink)) { append(parts[i]) }
                } else {
                    append(parts[i])
                }
            }
        }
    }
    Text(
        text = text,
        fontFamily = AmiriQuran,
        fontSize = size,
        lineHeight = size * 1.9f,
        color = Ink,
        textAlign = TextAlign.Center,
        modifier = modifier,
    )
}

@Composable
private fun SpeedButton(speed: Float, onClick: () -> Unit) {
    val normal = speed > 0.99f
    Box(
        modifier = Modifier
            .size(ButtonSize)
            .clip(CircleShape)
            .background(PrimarySoft)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (normal) "x1" else "x0.75",
            color = if (normal) PrimaryText else Orange,
            fontSize = if (normal) 18.sp else 12.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun PlayPauseButton(active: Boolean, onClick: () -> Unit) {
    CircleButton(
        icon = if (active) R.drawable.ic_pause else R.drawable.ic_play,
        contentDescription = if (active) "إيقاف" else "تشغيل",
        onClick = onClick,
        background = PrimarySoft,
        tint = PrimaryText,
    )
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
