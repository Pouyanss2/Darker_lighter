package com.example.darkerlite

import android.content.Context
import android.graphics.Color

class ThemeDef(
    val top: Int,
    val bottom: Int,
    val accent: Int,
    val accent2: Int,
    val blob1: Int,
    val blob2: Int,
    val dust: IntArray,
    val nameRes: Int
)

object Themes {
    val list: List<ThemeDef> = listOf(
        ThemeDef(
            0xFF181A1F.toInt(), 0xFF050506.toInt(), 0xFFFFFFFF.toInt(), 0xFF566070.toInt(),
            0x24FFFFFF, 0x1EA9B8FF,
            intArrayOf(
                0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(),
                0xFFCFE3FF.toInt(), 0xFFFFE2C7.toInt(), 0xFFE3D4FF.toInt()
            ),
            R.string.theme_charcoal
        ),
        ThemeDef(
            0xFF0E1D38.toInt(), 0xFF02050C.toInt(), 0xFF8EC1FF.toInt(), 0xFF2F5496.toInt(),
            0x2E4F8EFF, 0x2250D2FF,
            intArrayOf(0xFFFFFFFF.toInt(), 0xFFBFDFFF.toInt(), 0xFF8EC1FF.toInt(), 0xFFA8F0FF.toInt()),
            R.string.theme_midnight
        ),
        ThemeDef(
            0xFF2B1236.toInt(), 0xFF07030A.toInt(), 0xFFE9B0FF.toInt(), 0xFF7C3FA3.toInt(),
            0x2EB46CFF, 0x22FF74C8,
            intArrayOf(0xFFFFFFFF.toInt(), 0xFFF0CCFF.toInt(), 0xFFFFB3E1.toInt(), 0xFFC9B3FF.toInt()),
            R.string.theme_amethyst
        )
    )

    var index = 0
    var pattern = 0 // 0 dust, 1 stars, 2 waves, 3 none

    val current: ThemeDef get() = list[index.coerceIn(0, list.size - 1)]

    fun load(c: Context) {
        index = Prefs.getInt(c, Prefs.THEME, 0)
        pattern = Prefs.getInt(c, Prefs.PATTERN, 0)
    }

    fun setTheme(c: Context, i: Int) {
        index = i
        Prefs.putInt(c, Prefs.THEME, i)
    }

    fun setPattern(c: Context, p: Int) {
        pattern = p
        Prefs.putInt(c, Prefs.PATTERN, p)
    }

    fun lerp(a: Int, b: Int, t: Float): Int {
        fun ch(x: Int, y: Int) = (x + (y - x) * t).toInt().coerceIn(0, 255)
        return Color.argb(
            ch(Color.alpha(a), Color.alpha(b)), ch(Color.red(a), Color.red(b)),
            ch(Color.green(a), Color.green(b)), ch(Color.blue(a), Color.blue(b))
        )
    }

    fun withAlpha(color: Int, alpha: Int): Int = (color and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24)
}
