package com.ss2.buildstudio

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.zip.ZipInputStream
import java.io.File
import java.io.FileOutputStream

private val Gold = Color(0xFFE0B45A)
private val Bg = Color(0xFF101114)
private val Panel = Color(0xFF1A1C21)
private val Muted = Color(0xFF9A9DA7)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { StudioScreen() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudioScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var zipName by remember { mutableStateOf("هنوز پروژه‌ای انتخاب نشده") }
    var projectInfo by remember { mutableStateOf("یک فایل ZIP از پروژه اندرویدی انتخاب کن.") }
    var status by remember { mutableStateOf("آماده") }
    var appName by remember { mutableStateOf("") }
    var outputName by remember { mutableStateOf("app-release.apk") }
    var versionName by remember { mutableStateOf("") }
    var versionCode by remember { mutableStateOf("") }
    var packageName by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var extractedPath by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                busy = true
                status = "در حال بررسی و استخراج ZIP..."
                try {
                    val result = withContext(Dispatchers.IO) { importZip(context, uri) }
                    extractedPath = result.first
                    zipName = result.second
                    projectInfo = result.third
                    status = "پروژه وارد شد"
                } catch (e: Exception) {
                    status = "خطا: ${e.message ?: "استخراج ناموفق"}"
                } finally { busy = false }
            }
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Gold, secondary = Gold, background = Bg, surface = Panel,
        onPrimary = Color.Black, onBackground = Color.White, onSurface = Color.White
    )) {
        Scaffold(containerColor = Bg, topBar = {
            TopAppBar(
                title = { Column { Text("SS2 BUILD STUDIO", fontWeight = FontWeight.Black, letterSpacing = 1.4.sp); Text("LOCAL PROJECT WORKSPACE", color = Muted, fontSize = 10.sp, letterSpacing = 1.2.sp) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Bg)
            )
        }) { pad ->
            Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("ساخت APK از پروژه ZIP", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Text("ورود پروژه و آماده‌سازی تنظیمات", color = Muted, fontSize = 12.sp)
                    }
                    Box(Modifier.size(46.dp).background(Gold, CircleShape), contentAlignment = Alignment.Center) {
                        Text("SS2", color = Color.Black, fontWeight = FontWeight.Black)
                    }
                }
                CardBox {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.FolderZip, null, tint = Gold, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("فایل پروژه", fontWeight = FontWeight.Bold)
                            Text(zipName, color = Muted, fontSize = 12.sp)
                        }
                    }
                    Text(projectInfo, color = Muted, fontSize = 12.sp)
                    Button(onClick = { picker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) }, enabled = !busy, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color.Black)) {
                        Icon(Icons.Default.UploadFile, null); Spacer(Modifier.width(8.dp)); Text("انتخاب فایل ZIP")
                    }
                }
                CardBox {
                    Text("شخصی‌سازی برنامه", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    StudioField("نام نمایشی برنامه", appName, { appName = it }, "مثلاً SS2 Darker")
                    StudioField("نام فایل خروجی", outputName, { outputName = it }, "مثلاً MyApp.apk")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) { StudioField("Version Name", versionName, { versionName = it }, "1.0") }
                        Box(Modifier.weight(1f)) { StudioField("Version Code", versionCode, { versionCode = it }, "1") }
                    }
                    StudioField("Application ID", packageName, { packageName = it }, "com.example.app")
                    Text("این تنظیمات در نسخه فعلی ذخیره می‌شوند؛ اعمال خودکار آن‌ها روی همه پروژه‌ها در مرحله بعد به موتور ویرایش پروژه متصل می‌شود.", color = Muted, fontSize = 11.sp)
                }
                CardBox {
                    Text("وضعیت پروژه", fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = Gold, strokeWidth = 2.dp)
                        else Icon(Icons.Default.Info, null, tint = Gold)
                        Spacer(Modifier.width(9.dp))
                        Text(status, fontSize = 13.sp)
                    }
                    Text("مسیر کاری: ZIP → بررسی پروژه → تنظیمات → بیلد APK", color = Muted, fontSize = 11.sp)
                    Button(onClick = { status = if (extractedPath == null) "ابتدا یک ZIP انتخاب کن." else "پروژه آماده بررسی است؛ موتور بیلد در نسخه بعد اضافه می‌شود." }, enabled = !busy, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Gold)) {
                        Icon(Icons.Default.Build, null); Spacer(Modifier.width(8.dp)); Text("بررسی و آماده‌سازی بیلد")
                    }
                }
                Text("SS2 • ANDROID BUILD TOOLKIT", color = Muted, fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
            }
        }
    }
}

@Composable
private fun CardBox(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(18.dp)).border(1.dp, Color(0xFF2A2D34), RoundedCornerShape(18.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

@Composable
private fun StudioField(label: String, value: String, onValue: (String) -> Unit, hint: String) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, color = Muted, fontSize = 11.sp)
        OutlinedTextField(value, onValue, modifier = Modifier.fillMaxWidth(), placeholder = { Text(hint, color = Muted) }, singleLine = true, shape = RoundedCornerShape(12.dp), colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Gold, unfocusedBorderColor = Color(0xFF393C44), focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = Gold
        ))
    }
}

private fun importZip(context: android.content.Context, uri: Uri): Triple<String, String, String> {
    val base = File(context.filesDir, "projects").apply { mkdirs() }
    val projectDir = File(base, "project_${System.currentTimeMillis()}").apply { mkdirs() }
    var entries = 0
    var hasSettings = false
    var hasBuild = false
    context.contentResolver.openInputStream(uri).use { input ->
        requireNotNull(input) { "فایل قابل خواندن نیست" }
        ZipInputStream(input).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val out = File(projectDir, entry.name).canonicalFile
                require(out.path.startsWith(projectDir.canonicalPath + File.separator) || out == projectDir) { "مسیر ناامن داخل ZIP شناسایی شد" }
                if (entry.isDirectory) out.mkdirs() else {
                    out.parentFile?.mkdirs()
                    FileOutputStream(out).use { fileOut -> zip.copyTo(fileOut) }
                    entries++
                    if (out.name == "settings.gradle" || out.name == "settings.gradle.kts") hasSettings = true
                    if (out.name == "build.gradle" || out.name == "build.gradle.kts") hasBuild = true
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
    }
    val projectRoot = findGradleRoot(projectDir) ?: projectDir
    val info = "تعداد فایل‌ها: $entries\nGradle settings: ${if (hasSettings) "پیدا شد" else "در ریشه ZIP پیدا نشد"}\nپوشه استخراج: ${projectRoot.name}"
    return Triple(projectRoot.absolutePath, uri.lastPathSegment ?: "project.zip", info)
}

private fun findGradleRoot(dir: File): File? {
    if (File(dir, "settings.gradle").exists() || File(dir, "settings.gradle.kts").exists()) return dir
    return dir.walkTopDown().maxDepth(4).firstOrNull {
        it.isDirectory && (File(it, "settings.gradle").exists() || File(it, "settings.gradle.kts").exists())
    }
}
