package com.ss2.cyrus
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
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
import com.ss2.cyrus.audio.Player
import com.ss2.cyrus.screens.*

private val Gold = Color(0xFFD1A954)
private val Night = Color(0xFF101C3A)
private val Title = FontFamily.Serif

class MainActivity : ComponentActivity() {
    private lateinit var player: Player
    private var playing by mutableStateOf(false)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        player = Player(this).apply { onStop = { playing = false } }
        val prefs = getSharedPreferences("cyrus", MODE_PRIVATE)
        setContent {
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
            fun open(i: Int) { read = i; query = ""; tab = 1; prefs.edit().putInt("read", i).apply() }
            BackHandler(tab != 0) { tab = 0 }
            val dir = if (lang == 0) LayoutDirection.Rtl else LayoutDirection.Ltr
            CompositionLocalProvider(LocalLayoutDirection provides dir) {
                MaterialTheme(darkColorScheme(primary = Gold, background = Night, surface = Night, onPrimary = Night)) {
                    Scaffold(bottomBar = {
                        Column {
                            TextButton({ if (playing) player.pause() else playing = player.play() }, Modifier.fillMaxWidth()) {
                                Text(if (playing) t("توقف موسیقی", "Pause music") else t("پخش موسیقی", "Play music"))
                            }
                            NavigationBar {
                                listOf("⌂" to t("خانه", "Home"), "📖" to t("داستان", "Story"), "🗺" to t("فتوحات", "Conquests"), "⚙" to t("تنظیمات", "Settings"))
                                    .forEachIndexed { i, item ->
                                        NavigationBarItem(tab == i, { tab = i }, { Text(item.first) }, label = { Text(item.second) })
                                    }
                            }
                        }
                    }) { pad ->
                        key(tab) {
                            Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                when (tab) {
                                    0 -> {
                                        Text(t("کوروش بزرگ", "Cyrus the Great"), fontSize = 42.sp, lineHeight = 84.sp, color = Gold, fontFamily = Title)
                                        Button({ open(read) }) { Text(t("ادامهٔ داستان", "Continue reading")) }
                                        chapters.forEachIndexed { i, c ->
                                            Card({ open(i) }, Modifier.fillMaxWidth()) { Text(c.title[lang], Modifier.padding(20.dp)) }
                                        }
                                    }
                                    1 -> {
                                        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text(t("جست‌وجو", "Search")) })
                                        val c = chapters[read]
                                        val hits = chapters.indices.filter { query.isNotBlank() && (chapters[it].title[lang] + chapters[it].body[lang]).contains(query, true) }
                                        hits.forEach { i -> TextButton({ open(i) }) { Text(chapters[i].title[lang]) } }
                                        if (query.isNotBlank() && hits.isEmpty()) Text(t("چیزی پیدا نشد", "No results"))
                                        LinearProgressIndicator({ (read + 1f) / chapters.size }, Modifier.fillMaxWidth())
                                        Text(c.title[lang], fontSize = 30.sp, lineHeight = 60.sp, color = Gold, fontFamily = Title)
                                        Text(c.tag[lang], color = Gold)
                                        Text(c.body[lang], fontSize = size.sp, lineHeight = (size * 1.8f).sp)
                                        OutlinedButton({
                                            saved = if ("$read" in saved) saved - "$read" else saved + "$read"
                                            prefs.edit().putStringSet("saved", saved).apply()
                                        }) { Text(if ("$read" in saved) t("برداشتن نشان", "Remove bookmark") else t("نشان کردن", "Bookmark")) }
                                        var choice by remember(read) { mutableIntStateOf(-1) }
                                        Text(c.question[lang])
                                        c.options.forEachIndexed { i, o -> OutlinedButton({ choice = i }, Modifier.fillMaxWidth()) { Text(o[lang]) } }
                                        if (choice >= 0) Text(if (choice == c.answer) t("درست بود!", "Correct!") else t("دوباره تلاش کن", "Try again"), color = Gold)
                                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Button({ open(read - 1) }, enabled = read > 0) { Text(t("قبلی", "Previous")) }
                                            Button({ open(read + 1) }, enabled = read < chapters.lastIndex) { Text(t("بعدی", "Next")) }
                                        }
                                        if (saved.isNotEmpty()) Text(t("نشان‌شده‌ها", "Bookmarks"))
                                        saved.forEach { s -> TextButton({ open(s.toInt()) }) { Text(chapters[s.toInt()].title[lang]) } }
                                    }
                                    2 -> {
                                        val y = year.toInt()
                                        Text(t("سال $y پیش از میلاد", "$y BC"), fontSize = 24.sp, color = Gold)
                                        Slider(559f + 530f - year, { year = 559f + 530f - it }, valueRange = 530f..559f)
                                        Text(t("نمای طرح‌واره، نه نقشهٔ دقیق", "Schematic view, not an exact map"))
                                        val spots = listOf(Offset(.6f, .7f), Offset(.55f, .35f), Offset(.12f, .25f), Offset(.35f, .65f))
                                        Canvas(Modifier.fillMaxWidth().height(220.dp)) {
                                            spots.forEachIndexed { i, s ->
                                                if (year <= chapters[i].year) drawCircle(Gold, 34f, Offset(s.x * this.size.width, s.y * this.size.height))
                                            }
                                        }
                                        chapters.take(4).forEachIndexed { i, c ->
                                            if (year <= c.year) TextButton({ open(i) }) { Text("${c.title[lang]} (${c.year})") }
                                        }
                                    }
                                    else -> {
                                        Button({ lang = 1 - lang; prefs.edit().putInt("lang", lang).apply() }) { Text(t("English", "فارسی")) }
                                        Text(t("بلندی صدا", "Volume"))
                                        Slider(volume, { volume = it; prefs.edit().putFloat("vol", it).apply() })
                                        Text(t("اندازهٔ متن داستان", "Story text size"))
                                        Slider(size, { size = it; prefs.edit().putFloat("size", it).apply() }, valueRange = 14f..26f)
                                        Text("SS2", color = Gold, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    override fun onStop() { super.onStop(); player.pause() }
    override fun onDestroy() { player.release(); super.onDestroy() }
}
