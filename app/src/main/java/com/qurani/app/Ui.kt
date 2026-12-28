package com.qurani.app

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import java.util.Locale

// ---------- Palette (light and dark, green and gold identity) ----------

private data class QColors(
    val bg: Color,
    val card: Color,
    val primary: Color,
    val primaryText: Color,
    val primarySoft: Color,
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
private val Gold: Color @Composable get() = LocalQColors.current.accent
private val Orange: Color @Composable get() = LocalQColors.current.orange
private val GreenSpeed: Color @Composable get() = LocalQColors.current.speed
private val Muted: Color @Composable get() = LocalQColors.current.muted
private val Ink: Color @Composable get() = LocalQColors.current.ink
private val WordHighlight: Color @Composable get() = LocalQColors.current.highlight
private val Danger: Color @Composable get() = LocalQColors.current.danger

private val AmiriQuran = FontFamily(Font(R.font.amiri_quran))

@Composable
fun QuraniApp(vm: PlayerViewModel) {
    val dark = isSystemInDarkTheme()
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
                Screen.Downloads -> DownloadsScreen(vm)
                Screen.Done -> DoneScreen(vm)
            }
            ErrorBanner(vm.errorMessage, vm::dismissError)
        }
        BackHandler(enabled = vm.screen != Screen.Home) { vm.navigateBack() }
    }
}

// ---------- Shared pieces ----------

@Composable
private fun BigButton(
    text: String,
    subtitle: String?,
    @DrawableRes icon: Int,
    primary: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(76.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(if (primary) GreenMain else CardWhite)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (primary) Color(0x33FFFFFF) else PrimarySoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    tint = if (primary) Color.White else PrimaryText,
                    modifier = Modifier.size(24.dp),
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = text,
                    color = if (primary) Color.White else Ink,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        color = if (primary) Color(0xCCFFFFFF) else Muted,
                        fontSize = 15.sp,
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

// Thin gap between segments of the top bar; shows the page background.
@Composable
private fun BarDivider() {
    Box(Modifier.width(2.dp).fillMaxHeight().background(Cream))
}

// Thin gap between rows inside a grouped card; shows the page background.
@Composable
private fun RowDivider() {
    Box(Modifier.fillMaxWidth().height(2.dp).background(Cream))
}

// A rounded pill bar with separate segments for the slots and the title.
@Composable
private fun TopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    rightSlot: (@Composable () -> Unit)? = null,
    leftSlot: (@Composable () -> Unit)? = null,
) {
    Box(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(CardWhite),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // RTL: the first box is on the right side of the bar.
            if (rightSlot != null) {
                Box(Modifier.width(64.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    rightSlot()
                }
                BarDivider()
            }
            Box(
                modifier = Modifier.weight(1f).padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = title,
                    color = Ink,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (leftSlot != null || onBack != null) {
                BarDivider()
                Box(Modifier.width(64.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    if (leftSlot != null) leftSlot() else if (onBack != null) {
                        IconTapButton(R.drawable.ic_back, "رجوع", onBack)
                    }
                }
            }
        }
    }
}

@Composable
private fun IconTapButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    iconSize: Int = 24,
    tint: Color = Ink,
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = contentDescription,
            tint = tint.copy(alpha = if (enabled) 1f else 0.28f),
            modifier = Modifier.size(iconSize.dp),
        )
    }
}

@Composable
private fun SaveIconButton(saved: Boolean, onDark: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(if (onDark) Color(0x26FFFFFF) else PrimarySoft)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(if (saved) R.drawable.ic_bookmark_remove else R.drawable.ic_bookmark),
            contentDescription = if (saved) "إزالة من المحفوظات" else "حفظ",
            tint = if (onDark) Color.White else PrimaryText,
            modifier = Modifier.size(24.dp),
        )
    }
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
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "قرآنِي",
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                color = Ink,
                modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 4.dp),
            )
            BigButton(
                text = "المحفوظات",
                subtitle = null,
                icon = R.drawable.ic_bookmark,
                primary = false,
                onClick = vm::openSaved,
            )
            BigButton(
                text = "القرآن الكريم",
                subtitle = null,
                icon = R.drawable.ic_book,
                primary = true,
                onClick = vm::openSections,
            )
        }
    }
}

// ---------- Sections ----------

@Composable
private fun SectionsScreen(vm: PlayerViewModel) {
    Column(Modifier.fillMaxSize()) {
        TopBar(title = "القرآن الكريم", onBack = vm::navigateBack)
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BigButton(
                text = "آيات",
                subtitle = "آية الكرسي",
                icon = R.drawable.ic_book,
                primary = false,
                onClick = vm::openAyahList,
            )
            Bucket.ALL.forEach { bucket ->
                BigButton(
                    text = bucket.title,
                    subtitle = null,
                    icon = R.drawable.ic_book,
                    primary = false,
                    onClick = { vm.openBucket(bucket) },
                )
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
        TopBar(title = bucket.title, onBack = vm::navigateBack)
        if (items.isEmpty()) {
            EmptyListText("لا توجد عناصر")
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(CardWhite),
            ) {
                LazyColumn(Modifier.fillMaxSize()) {
                    itemsIndexed(items, key = { _, surah -> surah.surah }) { index, surah ->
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
        TopBar(title = "آيات", onBack = vm::navigateBack)
        if (items.isEmpty()) {
            EmptyListText("لا توجد عناصر")
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(CardWhite),
            ) {
                LazyColumn(Modifier.fillMaxSize()) {
                    itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
                        val key = "a:${item.id}"
                        ListRow(
                            title = item.title,
                            subtitle = item.subtitle,
                            previewing = vm.previewingKey == key,
                            saved = vm.isSaved(key),
                            done = false,
                            onOpen = { vm.openAyahItem(item) },
                            onPreview = { vm.togglePreviewAyahItem(item) },
                            onSave = { vm.toggleSaved(key) },
                            onDone = { pendingDone = key },
                        )
                        if (index < items.lastIndex) RowDivider()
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
        TopBar(title = "المحفوظات", onBack = vm::navigateBack)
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
        TopBar(title = "المنجز", onBack = vm::navigateBack)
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
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(CardWhite),
    ) {
        LazyColumn(Modifier.fillMaxSize()) {
            itemsIndexed(keys, key = { _, key -> key }) { index, key ->
                val surah = vm.repo.surahForKey(key)
                val item = vm.repo.itemForKey(key)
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
                } else if (item != null) {
                    ListRow(
                        title = item.title,
                        subtitle = item.subtitle,
                        previewing = vm.previewingKey == key,
                        saved = vm.isSaved(key),
                        done = done,
                        onOpen = { vm.openAyahItem(item) },
                        onPreview = { vm.togglePreviewAyahItem(item) },
                        onSave = { vm.toggleSaved(key) },
                        onDone = { if (done) pendingRestore(key) else pendingAdd?.invoke(key) },
                    )
                }
                if (index < keys.lastIndex) RowDivider()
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
            .height(78.dp)
            .clickable(onClick = onOpen)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
            Text(
                text = title,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(subtitle, fontSize = 14.sp, color = Muted)
        }
        // RTL: save sits to the right of the done button, next to it.
        SaveIconButton(saved = saved, onDark = false, onClick = onSave)
        Spacer(Modifier.width(4.dp))
        DoneIconButton(done = done, onDark = false, onClick = onDone)
        Spacer(Modifier.width(6.dp))
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(GreenMain)
                .clickable(onClick = onPreview),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(if (previewing) R.drawable.ic_pause else R.drawable.ic_play),
                contentDescription = "تعريف",
                tint = Color.White,
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

@Composable
private fun DoneIconButton(done: Boolean, onDark: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(
                when {
                    done -> GreenMain
                    onDark -> Color(0x26FFFFFF)
                    else -> PrimarySoft
                }
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_check),
            contentDescription = if (done) "إعادة لقائمته" else "منجز",
            tint = if (done || onDark) Color.White else PrimaryText,
            modifier = Modifier.size(24.dp),
        )
    }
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
            DialogButton(
                text = "نعم",
                icon = R.drawable.ic_check,
                background = GreenMain,
                tint = Color.White,
                onClick = onConfirm,
            )
        },
        dismissButton = {
            DialogButton(
                text = "لا",
                icon = R.drawable.ic_close,
                background = PrimarySoft,
                tint = Danger,
                onClick = onDismiss,
            )
        },
    )
}

@Composable
private fun DialogButton(
    text: String,
    @DrawableRes icon: Int,
    background: Color,
    tint: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(text, color = tint, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}

// ---------- Settings ----------

@Composable
private fun SettingsScreen(vm: PlayerViewModel) {
    Column(Modifier.fillMaxSize()) {
        TopBar(title = "الإعدادات", onBack = vm::navigateBack)
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            SectionLabel("التطبيق")
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(CardWhite),
            ) {
                Column {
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
            .padding(horizontal = 16.dp, vertical = 16.dp),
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
            modifier = Modifier.fillMaxSize().padding(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(CardWhite),
            ) {
                Column {
                    GapOption(
                        title = "مدة الآية فقط",
                        description = "نفس مدة الآية كفترة توقف بين الآيات للتكرار خلف القارئ",
                        selected = vm.gapMode == 0,
                        onClick = {
                            vm.updateGapMode(0)
                            vm.navigateBack()
                        },
                    )
                    RowDivider()
                    GapOption(
                        title = "مدة الآية وربع مدتها",
                        description = "مدة الآية + ربع مدتها كفترة توقف بين الآيات للتكرار خلف القارئ",
                        selected = vm.gapMode == 1,
                        onClick = {
                            vm.updateGapMode(1)
                            vm.navigateBack()
                        },
                    )
                    RowDivider()
                    GapOption(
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
private fun GapOption(
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Ink,
            )
            if (description.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(description, fontSize = 14.sp, color = Muted)
            }
        }
        if (selected) {
            Spacer(Modifier.width(8.dp))
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = "مختار",
                tint = PrimaryText,
                modifier = Modifier.size(24.dp),
            )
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
            .height(56.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(if (enabled) GreenMain else PrimarySoft)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (enabled) Color.White else Muted,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun DownloadsScreen(vm: PlayerViewModel) {
    Column(Modifier.fillMaxSize()) {
        TopBar(title = "التنزيلات", onBack = vm::navigateBack)
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text(
                text = "القارئ: ${vm.repo.active.name}",
                fontSize = 14.sp,
                color = Muted,
                modifier = Modifier.padding(start = 8.dp),
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val allDownloaded = vm.repo.surahs.all { vm.downloads[it.surah]?.downloaded == true }
                val anyFile = vm.downloads.values.any { it.downloaded || it.downloading }
                DownloadsActionButton(
                    text = "تحميل الكل",
                    enabled = !allDownloaded,
                    onClick = vm::downloadAll,
                    modifier = Modifier.weight(1f),
                )
                DownloadsActionButton(
                    text = "حذف الكل",
                    enabled = anyFile,
                    onClick = vm::deleteAll,
                    modifier = Modifier.weight(1f),
                )
            }
            if (vm.totalDownloadedBytes > 0L) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "المحمّل: ${formatBytes(vm.totalDownloadedBytes)}",
                    fontSize = 14.sp,
                    color = Muted,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(24.dp))
                    .background(CardWhite),
            ) {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 4.dp)) {
                    itemsIndexed(vm.repo.surahs, key = { _, surah -> surah.surah }) { index, surah ->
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
            .height(78.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = name,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            val status = when {
                state.downloaded -> "محمّلة · ${formatBytes(state.sizeBytes)}"
                state.downloading -> "جارٍ التنزيل ${toArabic(state.progress.coerceIn(0, 100))}٪"
                state.failed -> "تعذر التنزيل، اضغط لإعادة المحاولة"
                else -> "غير محمّلة"
            }
            Text(status, fontSize = 14.sp, color = if (state.failed) Danger else Muted)
        }
        Spacer(Modifier.width(8.dp))
        when {
            state.downloading -> {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(GreenMain),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = toArabic(state.progress.coerceIn(0, 100)),
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            state.downloaded -> {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(PrimarySoft)
                        .clickable(onClick = onDelete),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_delete),
                        contentDescription = "حذف التنزيل",
                        tint = Danger,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            else -> {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(GreenMain)
                        .clickable(onClick = onDownload),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_download),
                        contentDescription = "تنزيل السورة",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp),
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
        // No title here: the pill bar holds the speed, read-along and save
        // buttons, with the back button in its own segment.
        Box(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(CardWhite),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // RTL: the first row sits on the right side of the bar.
                Row(
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SpeedButton(vm.speed, vm::toggleSpeed)
                    ReadAlongButton(active = vm.readAlong, onClick = vm::toggleReadAlong)
                    if (vm.currentKey() != null) {
                        SaveIconButton(saved = vm.currentSaved(), onDark = false, onClick = vm::toggleCurrentSaved)
                    }
                }
                BarDivider()
                Box(Modifier.width(60.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    IconTapButton(R.drawable.ic_back, "رجوع", vm::leavePlayer)
                }
            }
        }

        Box(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            val ayah = vm.currentAyah()
            val scroll = rememberScrollState()
            LaunchedEffect(vm.index, vm.ayahs) { scroll.scrollTo(0) }
            if (ayah != null) {
                val size = when {
                    ayah.text.length <= 60 -> 34.sp
                    ayah.text.length <= 160 -> 29.sp
                    ayah.text.length <= 420 -> 24.sp
                    else -> 19.sp
                }
                AyahText(vm, ayah, size, Modifier.fillMaxWidth().verticalScroll(scroll))
            }
        }

        Box(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp)
                    .clip(RoundedCornerShape(32.dp))
                    .background(CardWhite),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // RTL order: far right first.
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    RepeatLetterButton(
                        letter = "آ",
                        contentDescription = "تكرار الآية الحالية",
                        active = false,
                        onClick = vm::repeatCurrentAyah,
                    )
                }
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    IconTapButton(R.drawable.ic_prev, "الآية السابقة", vm::goPrev, enabled = vm.canGoPrev())
                }
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    PlayPauseButton(active = vm.isPlaying || vm.inGap, onClick = vm::togglePlay)
                }
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    IconTapButton(
                        R.drawable.ic_next,
                        "الآية التالية",
                        vm::goNext,
                        enabled = vm.canGoNext(),
                    )
                }
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    RepeatLetterButton(
                        letter = "س",
                        contentDescription = "تكرار المقطع",
                        active = vm.repeatSurah,
                        onClick = vm::toggleRepeatSurah,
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
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (active) Gold else PrimarySoft)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_repeat),
            contentDescription = contentDescription,
            tint = if (active) Color.White else Ink,
            modifier = Modifier.size(32.dp),
        )
        Text(
            text = letter,
            color = if (active) Color.White else Ink,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
        )
    }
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
            .clip(RoundedCornerShape(14.dp))
            .background(if (normal) GreenSpeed else Orange)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (normal) "x1" else "x0.75",
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun PlayPauseButton(active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(60.dp)
            .clip(CircleShape)
            .background(Gold)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(if (active) R.drawable.ic_pause else R.drawable.ic_play),
            contentDescription = if (active) "إيقاف" else "تشغيل",
            tint = Color.White,
            modifier = Modifier.size(32.dp),
        )
    }
}

@Composable
private fun ReadAlongButton(active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(if (active) Gold else PrimarySoft)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_book),
            contentDescription = "القراءة مع المقرئ",
            tint = if (active) Color.White else Ink,
            modifier = Modifier.size(24.dp),
        )
    }
}
