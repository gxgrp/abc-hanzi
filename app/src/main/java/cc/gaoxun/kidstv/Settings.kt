package cc.gaoxun.kidstv

import android.content.Context

// The settings panel's choices for the cards, kept on the device with the language.
object Settings {
    val PAUSES_S = intArrayOf(2, 4, 8)
    val COUNTDOWNS_S = intArrayOf(5, 10, 20, 0) // 0: the end screen waits for a choice
    val VOICE_SPEEDS = intArrayOf(100, 125, 75) // percent of the clips' own speed
    private const val KEY_AUTO_SAY = "autoSay"
    private const val KEY_MOVE_ON = "moveOn"
    private const val KEY_PAUSE = "pauseS"
    private const val KEY_COUNTDOWN = "countdownS"
    private const val KEY_VOICE_SPEED = "voiceSpeed"

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE)

    // Whether a card says itself when it appears; OK says it either way.
    fun autoSay(ctx: Context) = prefs(ctx).getBoolean(KEY_AUTO_SAY, true)
    fun setAutoSay(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean(KEY_AUTO_SAY, on).apply()

    // Whether Chinese cards go on to the next card by themselves when a card screen opens.
    fun moveOn(ctx: Context) = prefs(ctx).getBoolean(KEY_MOVE_ON, true)
    fun setMoveOn(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean(KEY_MOVE_ON, on).apply()

    // Seconds on a card, after its voice and strokes, before the next one.
    fun pauseS(ctx: Context) = prefs(ctx).getInt(KEY_PAUSE, 2)
    fun setPauseS(ctx: Context, s: Int) = prefs(ctx).edit().putInt(KEY_PAUSE, s).apply()

    // Seconds the end screen counts down before the next group.
    fun countdownS(ctx: Context) = prefs(ctx).getInt(KEY_COUNTDOWN, 10)
    fun setCountdownS(ctx: Context, s: Int) = prefs(ctx).edit().putInt(KEY_COUNTDOWN, s).apply()

    // How fast the voice clips play, in percent; needs Android 6.
    fun voiceSpeed(ctx: Context) = prefs(ctx).getInt(KEY_VOICE_SPEED, 100)
    fun setVoiceSpeed(ctx: Context, percent: Int) = prefs(ctx).edit().putInt(KEY_VOICE_SPEED, percent).apply()

    // The choice after `current`, back to the first after the last or for a value not in the list.
    fun next(values: IntArray, current: Int): Int = values[(values.indexOf(current) + 1) % values.size]
}
