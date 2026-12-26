package com.qurani.app

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Cream = Color(0xFFF7F3E8)
private val CardWhite = Color(0xFFFFFFFF)
private val GreenDark = Color(0xFF12401A)
private val GreenMain = Color(0xFF1B5E20)
private val GreenSpeed = Color(0xFF2E7D32)
private val Gold = Color(0xFFC9A227)
private val Orange = Color(0xFFE65100)
private val Muted = Color(0xFF6B6B6B)
private val Ink = Color(0xFF1A1A1A)

private val AmiriQuran = FontFamily(Font(R.font.amiri_quran))

@Composable
fun QuraniApp(vm: PlayerViewModel) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(Modifier.fillMaxSize().background(Cream)) {
            when (vm.screen) {
                Screen.Home -> HomeScreen(onQuran = vm::openSections)
                Screen.Sections -> SectionsScreen(vm)
                Screen.AyahList -> ListScreen(vm, isAmma = false)
                Screen.AmmaList -> ListScreen(vm, isAmma = true)
                Screen.Player -> PlayerScreen(vm)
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
private fun TopBar(title: String, onBack: () -> Unit, rightSlot: (@Composable () -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().height(68.dp).background(GreenDark),
        verticalAlignment = Alignment.CenterVertically,
    ) {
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
            IconTapButton(R.drawable.ic_back, "رجوع", onBack)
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
private fun HomeScreen(onQuran: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Spacer(Modifier.height(40.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("قرآنِي", fontFamily = AmiriQuran, fontSize = 60.sp, color = GreenMain)
            Spacer(Modifier.height(10.dp))
            Text("للحفظ والاستماع", fontSize = 20.sp, color = Muted)
        }
        Column {
            BigButton(text = "القرآن الكريم", subtitle = null, onClick = onQuran)
            Spacer(Modifier.height(28.dp))
        }
    }
}

// ---------- Sections ----------

@Composable
private fun SectionsScreen(vm: PlayerViewModel) {
    Column(Modifier.fillMaxSize()) {
        TopBar(title = "القرآن الكريم", onBack = vm::navigateBack)
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Spacer(Modifier.height(12.dp))
            BigButton(text = "آيات", subtitle = "آية الكرسي", onClick = vm::openAyahList)
            BigButton(text = "جزء عم", subtitle = "٣٧ سورة", onClick = vm::openAmmaList)
        }
    }
}

// ---------- Lists ----------

@Composable
private fun ListScreen(vm: PlayerViewModel, isAmma: Boolean) {
    Column(Modifier.fillMaxSize()) {
        TopBar(title = if (isAmma) "جزء عم" else "آيات", onBack = vm::navigateBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (isAmma) {
                items(vm.repo.amma, key = { it.surah }) { surah ->
                    ListRow(
                        title = surah.name,
                        subtitle = "${toArabic(surah.ayahs.size)} آية",
                        previewing = vm.previewingKey == "s:${surah.surah}",
                        onOpen = { vm.openSurah(surah) },
                        onPreview = { vm.togglePreviewSurah(surah) },
                    )
                }
            } else {
                items(vm.repo.ayahItems, key = { it.id }) { item ->
                    ListRow(
                        title = item.title,
                        subtitle = "سورة البقرة • الآية ٢٥٥",
                        previewing = vm.previewingKey == "a:${item.id}",
                        onOpen = { vm.openAyahItem(item) },
                        onPreview = { vm.togglePreviewAyahItem(item) },
                    )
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
    onOpen: () -> Unit,
    onPreview: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(CardWhite)
            .clickable(onClick = onOpen)
            .padding(horizontal = 12.dp),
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

// ---------- Player ----------

@Composable
private fun PlayerScreen(vm: PlayerViewModel) {
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    Column(Modifier.fillMaxSize().background(Cream)) {
        TopBar(
            title = vm.title,
            onBack = vm::leavePlayer,
            rightSlot = { Box(Modifier.size(60.dp)) },
        )

        Box(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            val ayah = vm.ayahs.getOrNull(vm.index)
            val scroll = rememberScrollState()
            LaunchedEffect(vm.index, vm.ayahs) { scroll.scrollTo(0) }
            if (ayah != null) {
                val size = when {
                    ayah.text.length <= 60 -> 34.sp
                    ayah.text.length <= 160 -> 29.sp
                    ayah.text.length <= 420 -> 24.sp
                    else -> 19.sp
                }
                Text(
                    text = ayah.text,
                    fontFamily = AmiriQuran,
                    fontSize = size,
                    lineHeight = size * 1.9f,
                    color = Ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().verticalScroll(scroll),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().height(92.dp).background(GreenDark),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // RTL order: far right first.
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                SpeedButton(vm.speed, vm::toggleSpeed)
            }
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                IconTapButton(R.drawable.ic_prev, "الآية السابقة", vm::goPrev, enabled = vm.index > 0)
            }
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                PlayPauseButton(active = vm.isPlaying || vm.inGap, onClick = vm::togglePlay)
            }
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                IconTapButton(
                    R.drawable.ic_next,
                    "الآية التالية",
                    vm::goNext,
                    enabled = vm.index < vm.ayahs.lastIndex,
                )
            }
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                ReadAlongButton(active = vm.readAlong, onClick = vm::toggleReadAlong)
            }
        }
    }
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
