package cc.gaoxun.kidstv

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.widget.ImageView
import java.io.IOException
import java.lang.ref.WeakReference
import java.util.concurrent.Executors

// Decodes asset pictures off the main thread and keeps recent ones in memory.
object Images {
    private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 8).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    fun into(view: ImageView, path: String, sample: Int = 1) {
        val key = "$path@$sample"
        view.tag = key
        cache.get(key)?.let { view.setImageBitmap(it); return }
        view.setImageDrawable(null)
        val assets = view.context.applicationContext.assets
        val ref = WeakReference(view)
        worker.execute {
            if (ref.get()?.tag != key) return@execute
            val bmp = cache.get(key) ?: decode(assets, path, sample)?.also { cache.put(key, it) } ?: return@execute
            main.post { ref.get()?.let { if (it.tag == key) it.setImageBitmap(bmp) } }
        }
    }

    private fun decode(assets: AssetManager, path: String, sample: Int): Bitmap? = try {
        assets.open(path).use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
    } catch (_: IOException) {
        null
    }
}
