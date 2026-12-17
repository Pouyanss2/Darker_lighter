package com.ss2.cyrus.screens
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.*
import com.ss2.cyrus.R

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ConquestMap(lang: Int, open: (Int) -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val state = rememberTransformableState { zoom, pan, _ ->
        scale = (scale * zoom).coerceIn(1f, 5f)
        val limit = 500f * (scale - 1f)
        offset = Offset((offset.x + pan.x * scale).coerceIn(-limit, limit), (offset.y + pan.y * scale).coerceIn(-limit, limit))
    }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(813f / 358f).glass(16).clipToBounds()
            .transformable(state, canPan = { scale > 1f })) {
            Image(painterResource(R.drawable.map), null, Modifier.fillMaxSize().graphicsLayer {
                scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y
            }, contentScale = ContentScale.Fit)
        }
        Text(if (lang == 0) "برای بزرگ‌نمایی، دو انگشت را باز کنید." else "Pinch to zoom.")
        Bubble(if (lang == 0) "اندازهٔ اولیه" else "Reset zoom") { scale = 1f; offset = Offset.Zero }
        listOf(1 to 550, 2 to 546, 3 to 539).forEach { (i, year) ->
            Bubble("${chapters[i].title[lang]} · $year " + if (lang == 0) "پ.م" else "BC", Modifier.fillMaxWidth()) { open(i) }
        }
        Text(if (lang == 0) "نقشه: SG، مجوز CC BY-SA (World History Encyclopedia)" else "Map: SG, CC BY-SA (World History Encyclopedia)")
    }
}
