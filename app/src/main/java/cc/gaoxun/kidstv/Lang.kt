package cc.gaoxun.kidstv

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.view.KeyEvent
import java.util.Locale

// The menu language, English or Chinese; the cards and words stay in both.
object Lang {
    const val PREFS = "settings"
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

// Whether a card says itself when it appears; OK says it either way.
object AutoSay {
    private const val KEY = "autoSay"

    fun isOn(ctx: Context): Boolean =
        ctx.applicationContext.getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE).getBoolean(KEY, true)

    fun set(ctx: Context, on: Boolean) {
        ctx.applicationContext.getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, on).apply()
    }
}

// Every screen reads its strings in the chosen language, is made again when coming back after a change, and opens the settings on Menu.
open class LangActivity : Activity() {
    private var createdZh = false

    // Set while a screen in the old language waits to be made again, so it stays quiet.
    protected var relaunching = false
        private set

    override fun attachBaseContext(base: Context) {
        createdZh = Lang.isZh(base)
        super.attachBaseContext(Lang.wrap(base))
    }

    val zh: Boolean get() = Lang.isZh(this)

    override fun onResume() {
        super.onResume()
        if (zh != createdZh) {
            relaunching = true
            recreate()
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode != KeyEvent.KEYCODE_MENU) return super.onKeyDown(keyCode, event)
        openSettings()
        return true
    }

    open fun openSettings() = startActivity(Intent(this, SettingsActivity::class.java))
}
