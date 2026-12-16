package com.ss2.cyrus

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import coil.compose.AsyncImage
import kotlin.math.*
import kotlin.random.Random

private val Ink = Color(0xFF080B10)
private val Panel = Color(0xCC111820)
private val Gold = Color(0xFFC9A66B)
private val Muted = Color(0xFFB7B0A3)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(8, 11, 16)
        window.navigationBarColor = android.graphics.Color.rgb(8, 11, 16)
        setContent { CyrusApp() }
    }
}

private data class Feature(val titleFa: String, val titleEn: String, val subtitle: String, val image: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val features = listOf(
    Feature("زندگی کوروش", "Life of Cyrus", "روایت زندگی و فرمانروایی", "https://upload.wikimedia.org/wikipedia/commons/f/f4/Cyrus_the_Great_Tomb%2C_Pasargadae.jpg", Icons.Default.AutoStories),
    Feature("تخت جمشید", "Persepolis", "معماری و یادگارهای هخامنشی", "https://upload.wikimedia.org/wikipedia/commons/e/e4/Persepolis%2C_Iran%281%29.jpg", Icons.Default.AccountBalance),
    Feature("نقشه فرمانروایی", "Empire Map", "گستره سرزمین‌ها در گذر زمان", "https://upload.wikimedia.org/wikipedia/commons/e/e4/Persepolis%2C_Iran%281%29.jpg", Icons.Default.Public),
    Feature("گنجینه آثار", "Artifacts", "آثار و یادمان‌های باستانی", "https://upload.wikimedia.org/wikipedia/commons/f/f4/Cyrus_the_Great_Tomb%2C_Pasargadae.jpg", Icons.Default.Museum)
)

@Composable
private fun CyrusApp() {
    var english by remember { mutableStateOf(false) }
    var selected by remember { mutableIntStateOf(0) }
    var musicOn by remember { mutableStateOf(false) }
    var volume by remember { mutableFloatStateOf(.55f) }
    val direction = if (english) androidx.compose.ui.unit.LayoutDirection.Ltr else androidx.compose.ui.unit.LayoutDirection.Rtl
    CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides direction) {
        Box(Modifier.fillMaxSize().background(Ink)) {
            AsyncImage(
                model = "https://upload.wikimedia.org/wikipedia/commons/f/f4/Cyrus_the_Great_Tomb%2C_Pasargadae.jpg",
                contentDescription = if (english) "Tomb of Cyrus the Great" else "آرامگاه کوروش بزرگ",
                modifier = Modifier.fillMaxWidth().fillMaxHeight(.78f).align(Alignment.TopCenter),
                contentScale = ContentScale.Crop
            )
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x33070A0E), .34f to Color(0x55070A0E), .62f to Ink, 1f to Ink)))
            DustField(Modifier.fillMaxSize())
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Header(english, onLanguage = { english = !english })
                Spacer(Modifier.height(38.dp))
                Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (english) "CYRUS THE GREAT" else "کوروش بزرگ", color = Color(0xFFF0E5D2), fontSize = if (english) 34.sp else 38.sp, fontWeight = FontWeight.Light, letterSpacing = if (english) 3.sp else 0.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                    Text(if (english) "A JOURNEY THROUGH ANCIENT PERSIA" else "روایتی از ایران باستان", color = Gold, fontSize = 14.sp, letterSpacing = 2.sp)
                    Spacer(Modifier.height(16.dp))
                    Box(Modifier.width(74.dp).height(1.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, Gold, Color.Transparent))))
                    Spacer(Modifier.height(10.dp))
                    Text(if (english) "History, preserved in stone." else "تاریخ؛ به یادگار مانده در سنگ.", color = Color(0xFFE0D8CB), fontSize = 14.sp, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.weight(1f))
                Text(if (english) "EXPLORE THE COLLECTION" else "در گنجینه تاریخ بگرد", color = Muted, fontSize = 11.sp, letterSpacing = 2.sp, modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp))
                LazyRow(contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(features) { item -> FeatureCard(item, english, selected == features.indexOf(item)) { selected = features.indexOf(item) } }
                }
                Spacer(Modifier.height(18.dp))
                MusicPanel(musicOn, { musicOn = !musicOn }, volume, { volume = it }, english)
                Spacer(Modifier.height(12.dp))
                BottomBar(english)
                Spacer(Modifier.height(8.dp))
                Text("SS2", color = Gold.copy(alpha = .8f), fontSize = 12.sp, letterSpacing = 4.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 5.dp))
            }
        }
    }
}

@Composable
private fun Header(english: Boolean, onLanguage: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Surface(color = Color(0x99101720), shape = CircleShape, border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .45f))) {
            IconButton(onClick = {}) { Icon(Icons.Default.Settings, null, tint = Gold) }
        }
        Surface(color = Color(0xCC111820), shape = RoundedCornerShape(30.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .5f))) {
            Row(Modifier.padding(horizontal = 5.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onLanguage) { Text(if (english) "فارسی" else "فارسی", color = if (!english) Color.White else Muted, fontSize = 12.sp) }
                Text("/", color = Gold.copy(alpha = .7f))
                TextButton(onClick = onLanguage) { Text("English", color = if (english) Color.White else Muted, fontSize = 12.sp) }
            }
        }
    }
}

@Composable
private fun FeatureCard(item: Feature, english: Boolean, active: Boolean, onClick: () -> Unit) {
    Column(Modifier.width(174.dp).clip(RoundedCornerShape(18.dp)).background(Panel).border(1.dp, if (active) Gold else Color.White.copy(alpha = .13f), RoundedCornerShape(18.dp)).clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().height(104.dp)) {
            AsyncImage(item.image, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xAA080B10)))))
            Icon(item.icon, null, tint = Color.White.copy(alpha = .9f), modifier = Modifier.align(Alignment.TopEnd).padding(10.dp))
        }
        Column(Modifier.padding(horizontal = 13.dp, vertical = 11.dp)) {
            Text(if (english) item.titleEn else item.titleFa, color = Color(0xFFF1E7D7), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(if (english) "Discover the story" else item.subtitle, color = Muted, fontSize = 10.sp, maxLines = 1)
        }
    }
}

@Composable
private fun MusicPanel(playing: Boolean, onToggle: () -> Unit, volume: Float, onVolume: (Float) -> Unit, english: Boolean) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xAA101720)).border(1.dp, Gold.copy(alpha = .25f), RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.MusicNote, null, tint = Gold)
        Spacer(Modifier.width(8.dp))
        Text(if (english) "Ambient music" else "موسیقی پس‌زمینه", color = Color(0xFFE5D9C6), fontSize = 12.sp)
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onToggle) { Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = Gold) }
        Slider(value = volume, onValueChange = onVolume, modifier = Modifier.width(92.dp), colors = SliderDefaults.colors(thumbColor = Gold, activeTrackColor = Gold, inactiveTrackColor = Muted.copy(alpha = .3f)))
    }
}

@Composable
private fun BottomBar(english: Boolean) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xCC0D1219)).border(1.dp, Gold.copy(alpha = .18f), RoundedCornerShape(18.dp)).padding(vertical = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        BottomItem(Icons.Default.Home, if (english) "Home" else "خانه", true)
        BottomItem(Icons.Default.Timeline, if (english) "Timeline" else "گاه‌شمار", false)
        BottomItem(Icons.Default.Map, if (english) "Map" else "نقشه", false)
        BottomItem(Icons.Default.BookmarkBorder, if (english) "Saved" else "نشانک‌ها", false)
    }
}

@Composable
private fun BottomItem(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, active: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = if (active) Gold else Muted, modifier = Modifier.size(21.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, color = if (active) Gold else Muted, fontSize = 10.sp)
    }
}

@Composable
private fun DustField(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "dust")
    val phase by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(18000, easing = LinearEasing), RepeatMode.Restart), label = "phase")
    val particles = remember { List(58) { DustParticle(Random.nextFloat(), Random.nextFloat(), Random.nextFloat() * 1.8f + .5f, Random.nextFloat() * .45f + .12f) } }
    Canvas(modifier) {
        particles.forEachIndexed { index, p ->
            val drift = (phase * (0.12f + p.radius * .15f) + p.x * .7f) % 1f
            val x = ((p.x + sin((phase * 6.28f + index) * .8f) * .012f) * size.width)
            val y = ((p.y - drift + 1f) % 1f) * size.height
            drawCircle(Color(0xFFE8D3A7).copy(alpha = p.alpha * (0.55f + .45f * sin(phase * 6.28f + index).absoluteValue)), p.radius.dp.toPx(), Offset(x, y))
        }
    }
}

private data class DustParticle(val x: Float, val y: Float, val radius: Float, val alpha: Float)
