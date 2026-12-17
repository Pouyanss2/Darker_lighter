package com.ss2.cyrus.screens
import android.graphics.Paint
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.*

// name fa, name en, longitude, latitude
private val places = listOf(
    listOf("اَنشان", "Anshan", "52.4", "30.0"), listOf("هگمتانه", "Ecbatana", "48.5", "34.8"),
    listOf("سارد", "Sardis", "28.0", "38.5"), listOf("بابل", "Babylon", "44.4", "32.5"),
)
private val seas = listOf(Triple(33f, 34.5f, 8f), Triple(35f, 43f, 6f), Triple(51f, 41f, 2.6f), Triple(51f, 27f, 3f))

@Composable
fun ConquestMap(lang: Int, open: (Int) -> Unit) {
    var step by remember { mutableFloatStateOf(0f) }
    val shown by animateFloatAsState(step, tween(900), label = "route")
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(1.25f).glass()) {
            fun at(lon: Float, lat: Float) = Offset((lon - 24f) / 34f * size.width, (46f - lat) / 22f * size.height)
            seas.forEach { (lon, lat, r) ->
                val w = r / 34f * size.width
                drawOval(Color(0xFF1F4E66), at(lon, lat) - Offset(w, w / 3), Size(w * 2, w / 1.5f))
            }
            val pts = places.map { at(it[2].toFloat(), it[3].toFloat()) }
            val paint = Paint().apply { color = android.graphics.Color.WHITE; textSize = 13.sp.toPx(); textAlign = Paint.Align.CENTER }
            pts.forEachIndexed { i, p ->
                val k = (shown - i + 1).coerceIn(0f, 1f)
                if (i > 0 && k > 0) drawLine(Gold, pts[0], pts[0] + (p - pts[0]) * k, 5f)
                drawCircle(Gold.copy(.25f * k), 60f * k, p)
                drawCircle(if (k > .9f) Gold else Color.Gray, 11f, p)
                drawContext.canvas.nativeCanvas.drawText(places[i][lang], p.x, p.y - 20f, paint)
            }
        }
        val years = listOf(559, 550, 546, 539)
        val i = step.toInt()
        Text("${places[i][lang]} · ${years[i]} " + if (lang == 0) "پ.م" else "BC", color = Gold, fontSize = 22.sp)
        Slider(step, { step = it }, valueRange = 0f..3f, steps = 2)
        Bubble(if (lang == 0) "گام بعدی لشکرکشی" else "Next campaign") { step = (i + 1) % 4f }
        Bubble(if (lang == 0) "خواندن این بخش" else "Read this part") { open(i) }
        Text(if (lang == 0) "نقشهٔ ساده‌شده؛ مرزها دقیق نیستند." else "Simplified map; not exact borders.")
    }
}
