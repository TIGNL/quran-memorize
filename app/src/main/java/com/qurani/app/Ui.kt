package com.qurani.app

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import java.util.Locale

private val Cream = Color(0xFFF7F3E8)
private val CardWhite = Color(0xFFFFFFFF)
private val GreenDark = Color(0xFF12401A)
private val GreenMain = Color(0xFF1B5E20)
private val GreenSpeed = Color(0xFF2E7D32)
private val Gold = Color(0xFFC9A227)
private val Orange = Color(0xFFF57C00)
private val Muted = Color(0xFF6B6B6B)
private val Ink = Color(0xFF1A1A1A)
private val WordHighlight = Color(0x66F5B942)

private val AmiriQuran = FontFamily(Font(R.font.amiri_quran))

@Composable
fun QuraniApp(vm: PlayerViewModel) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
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
                Screen.ReciterChoice -> ReciterChoiceScreen(vm)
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
private fun BigButton(text: String, subtitle: String?, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(112.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(GreenMain)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text, color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
            if (subtitle != null) {
                Spacer(Modifier.height(6.dp))
                Text(subtitle, color = Color(0xCCFFFFFF), fontSize = 18.sp)
            }
        }
    }
}

@Composable
private fun TopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    rightSlot: (@Composable () -> Unit)? = null,
    leftSlot: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(68.dp).background(GreenDark),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // RTL: the first box is on the right side of the bar.
        Box(Modifier.weight(0.2f).fillMaxHeight(), contentAlignment = Alignment.Center) {
            if (rightSlot != null) rightSlot()
        }
        Box(Modifier.weight(0.6f).fillMaxHeight(), contentAlignment = Alignment.Center) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(Modifier.weight(0.2f).fillMaxHeight(), contentAlignment = Alignment.Center) {
            if (leftSlot != null) leftSlot() else if (onBack != null) IconTapButton(R.drawable.ic_back, "رجوع", onBack)
        }
    }
}

@Composable
private fun IconTapButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    iconSize: Int = 34,
) {
    Box(
        modifier = Modifier
            .size(60.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(iconSize.dp).alpha(if (enabled) 1f else 0.28f),
        )
    }
}

@Composable
private fun SaveIconButton(saved: Boolean, onDark: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(54.dp)
            .clip(CircleShape)
            .background(if (onDark) Color(0x26FFFFFF) else Color(0x141B5E20))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(if (saved) R.drawable.ic_bookmark_remove else R.drawable.ic_bookmark),
            contentDescription = if (saved) "إزالة من المحفوظات" else "حفظ",
            tint = if (onDark) Color.White else GreenMain,
            modifier = Modifier.size(30.dp),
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
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            BigButton(text = "المحفوظات", subtitle = null, onClick = vm::openSaved)
            BigButton(text = "القرآن الكريم", subtitle = null, onClick = vm::openSections)
        }
    }
}

// ---------- Sections ----------

@Composable
private fun SectionsScreen(vm: PlayerViewModel) {
    Column(Modifier.fillMaxSize()) {
        TopBar(title = "القرآن الكريم", onBack = vm::navigateBack)
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            BigButton(text = "آيات", subtitle = "آية الكرسي", onClick = vm::openAyahList)
            Bucket.ALL.forEach { bucket ->
                BigButton(text = bucket.title, subtitle = null, onClick = { vm.openBucket(bucket) })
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
    Column(Modifier.fillMaxSize()) {
        TopBar(title = bucket.title, onBack = vm::navigateBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(vm.repo.surahsIn(bucket).filter { !vm.isDone("s:${it.surah}") }, key = { it.surah }) { surah ->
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
    Column(Modifier.fillMaxSize()) {
        TopBar(title = "آيات", onBack = vm::navigateBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(vm.repo.ayahItems.filter { !vm.isDone("a:${it.id}") }, key = { it.id }) { item ->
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
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(keys, key = { it }) { key ->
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
            .height(92.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(CardWhite)
            .clickable(onClick = onOpen)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
            Text(
                text = title,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(subtitle, fontSize = 16.sp, color = Muted)
        }
        // RTL: save sits to the right of the done button, next to it.
        SaveIconButton(saved = saved, onDark = false, onClick = onSave)
        Spacer(Modifier.width(4.dp))
        DoneIconButton(done = done, onDark = false, onClick = onDone)
        Spacer(Modifier.width(4.dp))
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(GreenMain)
                .clickable(onClick = onPreview),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(if (previewing) R.drawable.ic_pause else R.drawable.ic_play),
                contentDescription = "تعريف",
                tint = Color.White,
                modifier = Modifier.size(36.dp),
            )
        }
    }
}

@Composable
private fun DoneIconButton(done: Boolean, onDark: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(54.dp)
            .clip(CircleShape)
            .background(
                when {
                    done -> GreenMain
                    onDark -> Color(0x26FFFFFF)
                    else -> Color(0x141B5E20)
                }
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_check),
            contentDescription = if (done) "إعادة لقائمته" else "منجز",
            tint = if (done || onDark) Color.White else GreenMain,
            modifier = Modifier.size(30.dp),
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
                fontSize = 21.sp,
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
                    fontSize = 16.sp,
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
                background = Color(0xFFF1EFE8),
                tint = Color(0xFFB3261E),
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
            .clip(RoundedCornerShape(16.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(text, color = tint, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

// ---------- Settings ----------

@Composable
private fun SettingsScreen(vm: PlayerViewModel) {
    Column(Modifier.fillMaxSize()) {
        TopBar(title = "الإعدادات", onBack = vm::navigateBack)
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(GreenMain)
                    .clickable(onClick = vm::openReciterChoice)
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "القارئ",
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = vm.reciterName,
                    color = Color(0xCCFFFFFF),
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center,
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(GreenMain)
                    .clickable(onClick = vm::openGapChoice)
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "مدة التوقف بين الآيات",
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = vm.gapSummary,
                    color = Color(0xCCFFFFFF),
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center,
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(GreenMain)
                    .clickable(onClick = vm::openDownloads)
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "التنزيلات",
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (vm.totalDownloadedBytes > 0L) {
                        "المحمّل: ${formatBytes(vm.totalDownloadedBytes)}"
                    } else {
                        "تحميل السور للاستماع بدون إنترنت"
                    },
                    color = Color(0xCCFFFFFF),
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun GapChoiceScreen(vm: PlayerViewModel) {
    Column(Modifier.fillMaxSize()) {
        TopBar(
            title = "مدة التوقف بين الآيات",
            onBack = vm::navigateBack,
            rightSlot = {
                // The switch must point to the right when it is on.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Switch(
                        checked = vm.gapEnabled,
                        onCheckedChange = vm::updateGapEnabled,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = GreenMain,
                            checkedTrackColor = Color(0xFFA5D6A7),
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = Color(0x55FFFFFF),
                            uncheckedBorderColor = Color(0x99FFFFFF),
                        ),
                    )
                }
            },
        )
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            GapOption(
                title = "مدة الآية فقط",
                description = "نفس مدة الآية كفترة توقف بين الآيات للتكرار خلف القارئ",
                selected = vm.gapMode == 0,
                onClick = {
                    vm.updateGapMode(0)
                    vm.navigateBack()
                },
            )
            GapOption(
                title = "مدة الآية وربع مدتها",
                description = "مدة الآية + ربع مدتها كفترة توقف بين الآيات للتكرار خلف القارئ",
                selected = vm.gapMode == 1,
                onClick = {
                    vm.updateGapMode(1)
                    vm.navigateBack()
                },
            )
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

@Composable
private fun ReciterChoiceScreen(vm: PlayerViewModel) {
    Column(Modifier.fillMaxSize()) {
        TopBar(title = "القارئ", onBack = vm::navigateBack)
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            vm.repo.reciters.forEach { reciter ->
                GapOption(
                    title = reciter.name,
                    description = "",
                    selected = reciter.id == vm.reciterId,
                    onClick = {
                        vm.selectReciter(reciter.id)
                        vm.navigateBack()
                    },
                )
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
            .clip(RoundedCornerShape(20.dp))
            .background(CardWhite)
            .then(if (selected) Modifier.border(2.dp, Gold, RoundedCornerShape(20.dp)) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = Ink,
            )
            if (description.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(description, fontSize = 16.sp, color = Muted)
            }
        }
        if (selected) {
            Spacer(Modifier.width(8.dp))
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = "مختار",
                tint = GreenMain,
                modifier = Modifier.size(30.dp),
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
            .height(64.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (enabled) GreenMain else Color(0xFF9E9E9E))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun DownloadsScreen(vm: PlayerViewModel) {
    Column(Modifier.fillMaxSize()) {
        TopBar(title = "التنزيلات", onBack = vm::navigateBack)
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text(
                text = "القارئ: ${vm.reciterName}",
                fontSize = 17.sp,
                color = Muted,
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
                    fontSize = 17.sp,
                    color = Muted,
                )
            }
            Spacer(Modifier.height(10.dp))
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                items(vm.repo.surahs, key = { it.surah }) { surah ->
                    val state = vm.downloads[surah.surah] ?: DownloadState()
                    DownloadRow(
                        name = surah.name,
                        state = state,
                        onDownload = { vm.downloadSurah(surah.surah) },
                        onDelete = { vm.deleteSurah(surah.surah) },
                    )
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
            .height(88.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(CardWhite)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = name,
                fontSize = 26.sp,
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
            Text(status, fontSize = 16.sp, color = if (state.failed) Color(0xFFB3261E) else Muted)
        }
        Spacer(Modifier.width(8.dp))
        when {
            state.downloading -> {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(GreenMain),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = toArabic(state.progress.coerceIn(0, 100)),
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            state.downloaded -> {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFB3261E))
                        .clickable(onClick = onDelete),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_delete),
                        contentDescription = "حذف التنزيل",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
            else -> {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(GreenMain)
                        .clickable(onClick = onDownload),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_download),
                        contentDescription = "تنزيل السورة",
                        tint = Color.White,
                        modifier = Modifier.size(32.dp),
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
        // No title here: the bar holds the speed, read-along and save buttons,
        // with the back button on the other side.
        Row(
            modifier = Modifier.fillMaxWidth().height(68.dp).background(GreenDark),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // RTL: the first row sits on the right side of the bar.
            Row(
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SpeedButton(vm.speed, vm::toggleSpeed)
                ReadAlongButton(active = vm.readAlong, onClick = vm::toggleReadAlong)
                if (vm.currentKey() != null) {
                    SaveIconButton(saved = vm.currentSaved(), onDark = true, onClick = vm::toggleCurrentSaved)
                }
            }
            Box(Modifier.width(68.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
                IconTapButton(R.drawable.ic_back, "رجوع", vm::leavePlayer)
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

        Row(
            modifier = Modifier.fillMaxWidth().height(92.dp).background(GreenDark),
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
            .size(58.dp)
            .clip(CircleShape)
            .background(if (active) Gold else Color(0x33FFFFFF))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_repeat),
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(40.dp),
        )
        Text(
            text = letter,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

// One ayah of King Fahd words with the word being recited highlighted.
@Composable
private fun AyahText(vm: PlayerViewModel, ayah: Ayah, size: TextUnit, modifier: Modifier) {
    val active = vm.wordIndex
    val text = remember(ayah.text, ayah.words.size, active) {
        val parts = ayah.text.split(' ')
        val word = if (ayah.words.size == parts.size && active in parts.indices) active else -1
        buildAnnotatedString {
            for (i in parts.indices) {
                if (i > 0) append(' ')
                if (i == word) {
                    withStyle(SpanStyle(background = WordHighlight, color = Ink)) { append(parts[i]) }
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
            .padding(horizontal = 10.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (normal) "x1" else "x0.75",
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun PlayPauseButton(active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(66.dp)
            .clip(CircleShape)
            .background(Gold)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(if (active) R.drawable.ic_pause else R.drawable.ic_play),
            contentDescription = if (active) "إيقاف" else "تشغيل",
            tint = Color.White,
            modifier = Modifier.size(38.dp),
        )
    }
}

@Composable
private fun ReadAlongButton(active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(58.dp)
            .clip(CircleShape)
            .background(if (active) Gold else Color(0x33FFFFFF))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_book),
            contentDescription = "القراءة مع المقرئ",
            tint = Color.White,
            modifier = Modifier.size(32.dp).alpha(if (active) 1f else 0.5f),
        )
    }
}
