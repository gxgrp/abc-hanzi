package cc.gaoxun.kidstv

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class Item(
    val id: String,
    val img: String?,
    val text: String,
    val sub: String,
    val note: String,
    val faceIsImage: Boolean,
    val sound: String,
    val say: List<String>,
    val ask: List<String>,
)

class Topic(
    val id: String,
    val section: String,
    val kind: String,
    val title: String,
    val titleZh: String,
    val icon: String?,
    val iconText: String?,
    val items: List<Item>,
) {
    fun title(zh: Boolean): String = if (zh) titleZh else title
}

// sfx: each prompt's clips per language ("en", "zh").
class Content(val topics: List<Topic>, val quizRounds: Int, val sfx: Map<String, Map<String, List<String>>>) {
    fun topic(id: String?): Topic? = topics.firstOrNull { it.id == id }
    fun sfx(name: String, zh: Boolean): List<String> = sfx[name]?.get(if (zh) "zh" else "en").orEmpty()

    companion object {
        const val SECTION_WORDS = "words"
        const val SECTION_ENGLISH = "english"
        const val SECTION_HANZI = "hanzi"
        const val KIND_PICTURE = "picture"
        const val KIND_LETTER = "letter"
        const val KIND_HANZI = "hanzi"

        @Volatile private var cached: Content? = null

        fun get(ctx: Context): Content = cached ?: synchronized(this) {
            cached ?: load(ctx).also { cached = it }
        }

        private fun load(ctx: Context): Content {
            val text = ctx.assets.open("content.json").use { it.readBytes().toString(Charsets.UTF_8) }
            return parse(JSONObject(text))
        }

        private fun strings(a: JSONArray?): List<String> =
            if (a == null) emptyList() else List(a.length()) { a.getString(it) }

        private fun parse(o: JSONObject): Content {
            val topics = o.getJSONArray("topics").let { ta ->
                List(ta.length()) { ti ->
                    val t = ta.getJSONObject(ti)
                    val ia = t.getJSONArray("items")
                    val items = List(ia.length()) { ii ->
                        val i = ia.getJSONObject(ii)
                        Item(
                            id = i.getString("id"),
                            img = i.optString("img").ifEmpty { null },
                            text = i.getString("text"),
                            sub = i.optString("sub"),
                            note = i.optString("note"),
                            faceIsImage = i.optString("face") == "img",
                            sound = i.optString("sound").ifEmpty { i.getString("id") },
                            say = strings(i.optJSONArray("say")),
                            ask = strings(i.optJSONArray("ask")),
                        )
                    }
                    Topic(
                        id = t.getString("id"),
                        section = t.getString("section"),
                        kind = t.getString("kind"),
                        title = t.getString("title"),
                        titleZh = t.getString("titleZh"),
                        icon = t.optString("icon").ifEmpty { null },
                        iconText = t.optString("iconText").ifEmpty { null },
                        items = items,
                    )
                }
            }
            val sfxObj = o.optJSONObject("sfx")
            val sfx = buildMap {
                sfxObj?.keys()?.forEach { k ->
                    val langs = sfxObj.getJSONObject(k)
                    put(k, buildMap { langs.keys().forEach { l -> put(l, strings(langs.optJSONArray(l))) } })
                }
            }
            return Content(topics, o.optInt("quizRounds", 10), sfx)
        }
    }
}
