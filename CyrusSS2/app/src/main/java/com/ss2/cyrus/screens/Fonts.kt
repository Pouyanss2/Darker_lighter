package com.ss2.cyrus.screens
import android.content.Context
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.intl.LocaleList

/** Uses assets/fonts/nastaliq.ttf when present; otherwise the system Nastaliq chosen by the Urdu locale. */
fun titleStyle(context: Context): TextStyle {
    val bundled = context.assets.list("fonts")?.contains("nastaliq.ttf") == true
    return if (bundled) TextStyle(fontFamily = FontFamily(Font("fonts/nastaliq.ttf", context.assets)))
    else TextStyle(fontFamily = FontFamily.Default, localeList = LocaleList("ur-PK"))
}
