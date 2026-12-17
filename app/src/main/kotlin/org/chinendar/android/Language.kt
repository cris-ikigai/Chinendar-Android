package org.chinendar.android

import androidx.core.content.edit

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList

internal val languageTags = listOf("", "es", "en", "zh-Hans", "zh-Hant", "fr", "de", "pt-PT", "pt-BR", "it")

private fun Context.languagePrefs() = getSharedPreferences("interface", Context.MODE_PRIVATE)

internal fun Context.languageTag(): String {
    if (Build.VERSION.SDK_INT < 33) return languagePrefs().getString("locale","").orEmpty()
    val locales = getSystemService(LocaleManager::class.java)!!.applicationLocales
    if (locales.isEmpty) return ""
    val locale = locales[0]
    return when (locale.language) {
        "zh" -> if (locale.script=="Hant" || locale.country in listOf("HK","TW","MO")) "zh-Hant" else "zh-Hans"
        "pt" -> if (locale.country=="BR" || locale.country.isEmpty()) "pt-BR" else "pt-PT"
        else -> locale.language
    }
}

internal fun Context.inAppLanguage(): Context {
    if (Build.VERSION.SDK_INT >= 33) return this
    val tag = languageTag()
    if (tag.isEmpty()) return this
    return createConfigurationContext(Configuration(resources.configuration).apply {
        setLocales(LocaleList.forLanguageTags(tag))
    })
}

internal fun Context.changeLanguage(tag:String) {
    if (Build.VERSION.SDK_INT >= 33) {
        getSystemService(LocaleManager::class.java)!!.applicationLocales = LocaleList.forLanguageTags(tag)
    } else {
        languagePrefs().edit { putString("locale",tag) }
        val activity = generateSequence(this) { (it as? ContextWrapper)?.baseContext }
            .filterIsInstance<Activity>().firstOrNull()
        activity?.recreate()
    }
    EventWidget.refresh(applicationContext)
}
