package com.ss2.cyrus
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import com.ss2.cyrus.audio.Player
import com.ss2.cyrus.screens.*

private val Night = Color(0xFF17171A)
private val Body = FontFamily(Font(R.font.vazir))
private val Title = FontFamily(Font(R.font.nastaliq))

class MainActivity : ComponentActivity() {
    private lateinit var player: Player
    private var playing by mutableStateOf(false)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        player = Player(this).apply { onStop = { playing = false } }
        val prefs = getSharedPreferences("cyrus", MODE_PRIVATE)
        setContent {
            var splash by remember { mutableStateOf(true) }
            val history = remember { mutableStateListOf<Int>() }
            var lang by remember { mutableIntStateOf(prefs.getInt("lang", 0)) }
            var tab by remember { mutableIntStateOf(0) }
            var volume by remember { mutableFloatStateOf(prefs.getFloat("vol", .7f)) }
            var size by remember { mutableFloatStateOf(prefs.getFloat("size", 17f)) }
            var saved by remember { mutableStateOf(prefs.getStringSet("saved", emptySet())!!.toSet()) }
            var read by remember { mutableIntStateOf(prefs.getInt("read", 0)) }
            var query by remember { mutableStateOf("") }
            var year by remember { mutableFloatStateOf(559f) }
            LaunchedEffect(volume) { player.volume(volume) }
            fun t(fa: String, en: String) = if (lang == 0) fa else en
            fun go(i: Int) { if (i != tab) { history.add(tab); tab = i } }
            fun open(i: Int) { read = i; query = ""; go(1); prefs.edit().putInt("read", i).apply() }
            BackHandler(history.isNotEmpty()) { tab = history.removeAt(history.lastIndex) }
            val dir = if (lang == 0) LayoutDirection.Rtl else LayoutDirection.Ltr
            CompositionLocalProvider(LocalLayoutDirection provides dir) {
                MaterialTheme(darkColorScheme(primary = Gold, background = Night, surface = Night, onPrimary = Night)) {
                    GoldDust()
                    ProvideTextStyle(androidx.compose.ui.text.TextStyle(fontFamily = Body, color = Color(0xFFF3ECDD))) {
                    Scaffold(containerColor = Color.Transparent, bottomBar = {
                        Column {
                            Bubble(if (playing) t("توقف موسیقی", "Pause music") else t("پخش موسیقی", "Play music"), Modifier.align(Alignment.CenterHorizontally)) { if (playing) player.pause() else playing = player.play() }
                            NavigationBar(Modifier.padding(10.dp).glass(32), containerColor = Color.Transparent) {
                                listOf("⌂" to t("خانه", "Home"), "📖" to t("داستان", "Story"), "🗺" to t("فتوحات", "Conquests"), "🏛" to t("گنجینه", "Treasury"), "⚙" to t("تنظیمات", "Settings"))
                                    .forEachIndexed { i, item ->
                                        NavigationBarItem(tab == i, { go(i) }, { Text(item.first) }, label = { Text(item.second) })
                                    }
                            }
                        }
                    }) { pad ->
                        AnimatedContent(tab to read, transitionSpec = {
                            (fadeIn(tween(450)) + slideInVertically(tween(450)) { it / 8 }) togetherWith fadeOut(tween(200))
                        }, label = "page") { (page, chapter) ->
                            val scroll = rememberScrollState()
                            val anchor = with(androidx.compose.ui.platform.LocalDensity.current) { 90.dp.roundToPx() }
                            var target by remember { mutableIntStateOf(-1) }
                            LaunchedEffect(target) { if (target >= 0) scroll.animateScrollTo(target) }
                            Column(Modifier.padding(pad).fillMaxSize().verticalScroll(scroll).padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                when (page) {
                                    0 -> {
                                        Lotus(Modifier.size(56.dp))
                                        Text(t("کوروش بزرگ", "Cyrus the Great"), fontSize = 42.sp, lineHeight = 84.sp, color = Gold, fontFamily = Title)
                                        Image(painterResource(R.drawable.tomb), null, Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(24.dp)), contentScale = ContentScale.Crop)
                                        Button({ open(read) }) { Text(t("ادامهٔ داستان", "Continue reading")) }
                                        chapters.forEachIndexed { i, c ->
                                            TimelineCard(i, c.title[lang], c.year) { open(i) }
                                        }
                                    }
                                    1 -> {
                                        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text(t("جست‌وجو در داستان", "Search")) })
                                        chapters.forEachIndexed { i, c ->
                                            val body = if (lang == 0) story[i] else c.body[1]
                                            if (query.isBlank() || (c.title[lang] + body).contains(query, true)) {
                                                val pic = listOf(R.drawable.persepolis, R.drawable.tomb, R.drawable.sardis, R.drawable.gate, R.drawable.tomb)[i]
                                                Column(Modifier.onGloballyPositioned { if (page == 1 && i == chapter && i > 0 && target < 0) target = (it.positionInParent().y.toInt() - anchor / 4).coerceAtLeast(0) }.glass().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                                    Text(c.title[lang], fontSize = 28.sp, lineHeight = 64.sp, color = Gold, fontFamily = Title)
                                                    Text(c.tag[lang], color = Gold)
                                                    Image(painterResource(pic), null, Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(20.dp)), contentScale = ContentScale.Crop)
                                                    Text(body, fontSize = size.sp, lineHeight = (size * 2f).sp)
                                                    Bubble(if ("$i" in saved) "★" else "☆ " + t("نشان کردن", "Bookmark")) {
                                                        saved = if ("$i" in saved) saved - "$i" else saved + "$i"
                                                        prefs.edit().putStringSet("saved", saved).apply()
                                                    }
                                                }
                                            }
                                        }
                                        chapters.take(3).forEachIndexed { n, c ->
                                            var choice by remember { mutableIntStateOf(-1) }
                                            Text(c.question[lang], color = Gold)
                                            c.options.forEachIndexed { i, o -> Bubble(o[lang], Modifier.fillMaxWidth()) { choice = i } }
                                            if (choice >= 0) Text(if (choice == c.answer) t("درست بود!", "Correct!") else t("دوباره تلاش کن", "Try again"))
                                        }
                                    }
                                    2 -> ConquestMap(lang) { open(it) }
                                    3 -> {
                                        val web = LocalUriHandler.current
                                        Image(painterResource(R.drawable.tomb), null, Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(24.dp)), contentScale = ContentScale.Crop)
                                        Text(t("آرامگاه کوروش، پاسارگاد", "Tomb of Cyrus, Pasargadae"))
                                        Image(painterResource(R.drawable.persepolis), null, Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(24.dp)), contentScale = ContentScale.Crop)
                                        Text(t("تخت جمشید، ساختهٔ جانشینان کوروش", "Persepolis, built by his successors"))
                                        listOf(t("کوروش بزرگ", "Cyrus the Great") to "Cyrus_the_Great",
                                            t("استوانهٔ کوروش", "Cyrus Cylinder") to "Cyrus_Cylinder",
                                            t("پاسارگاد", "Pasargadae") to "Pasargadae").forEach { (name, page) ->
                                            Button({ web.openUri("https://en.wikipedia.org/wiki/$page") }, Modifier.fillMaxWidth()) {
                                                Text(name + t(" (ویکی‌پدیای انگلیسی)", " (Wikipedia)"))
                                            }
                                        }
                                        listOf(R.drawable.cylinder, R.drawable.gate, R.drawable.sardis).forEach { Image(painterResource(it), null, Modifier.fillMaxWidth().glass(), contentScale = ContentScale.FillWidth) }
                                        Text(t("عکس‌ها: ویکی‌انبار؛ فونت: Noto Nastaliq Urdu", "Photos: Wikimedia Commons; font: Noto Nastaliq Urdu"))
                                    }
                                    else -> {
                                        Bubble(t("English", "فارسی"), Modifier.fillMaxWidth()) { lang = 1 - lang; prefs.edit().putInt("lang", lang).apply() }
                                        val colors = SliderDefaults.colors(thumbColor = Color(0xFFFFE6A3), activeTrackColor = Gold, inactiveTrackColor = Color.White.copy(.12f))
                                        Column(Modifier.glass().padding(20.dp)) {
                                            Text("🔊 " + t("بلندی صدا", "Volume") + "  ${(volume * 100).toInt()}%", color = Gold)
                                            Slider(volume, { volume = it; prefs.edit().putFloat("vol", it).apply() }, colors = colors)
                                        }
                                        Column(Modifier.glass().padding(20.dp)) {
                                            Text("🔤 " + t("اندازهٔ متن", "Text size") + "  ${size.toInt()}", color = Gold)
                                            Slider(size, { size = it; prefs.edit().putFloat("size", it).apply() }, valueRange = 14f..26f, colors = colors)
                                        }
                                        Text("SS2", color = Gold, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                    }
                    AnimatedVisibility(splash, enter = fadeIn(), exit = fadeOut(tween(600))) { Splash { splash = false } }
                }
            }
        }
    }
    override fun onStop() { super.onStop(); player.pause() }
    override fun onDestroy() { player.release(); super.onDestroy() }
}
