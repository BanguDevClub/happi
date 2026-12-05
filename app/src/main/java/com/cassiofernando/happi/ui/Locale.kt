package com.cassiofernando.happi.ui

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import java.util.Locale

fun toggleAppLanguage() {
    val applicationLocales = AppCompatDelegate.getApplicationLocales()
    val currentTag = if (applicationLocales.isEmpty) {
        Locale.getDefault().toLanguageTag()
    } else {
        applicationLocales.toLanguageTags()
    }
    val target = if (currentTag.startsWith("pt", ignoreCase = true)) "en" else "pt"
    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(target))
}
