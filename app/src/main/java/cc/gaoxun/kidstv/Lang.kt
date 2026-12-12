package cc.gaoxun.kidstv

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import java.util.Locale

// The menu language, English or Chinese; the cards and words stay in both.
object Lang {
    private const val PREFS = "settings"
    private const val KEY = "lang"

    fun isZh(ctx: Context): Boolean {
        val saved = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        return if (saved == null) Locale.getDefault().language == "zh" else saved == "zh"
    }

    fun set(ctx: Context, zh: Boolean) {
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY, if (zh) "zh" else "en").apply()
    }

    fun wrap(base: Context): Context {
        val config = Configuration(base.resources.configuration)
        config.setLocale(if (isZh(base)) Locale.SIMPLIFIED_CHINESE else Locale.ENGLISH)
        return base.createConfigurationContext(config)
    }
}

// Every screen reads its strings in the chosen language.
open class LangActivity : Activity() {
    override fun attachBaseContext(base: Context) = super.attachBaseContext(Lang.wrap(base))

    val zh: Boolean get() = Lang.isZh(this)
}
