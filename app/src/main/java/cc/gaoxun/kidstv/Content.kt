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
    val word: String,
    val wordSub: String,
    val faceIsImage: Boolean,
    val sound: String,
    val say: List<String>,
    val ask: List<String>,
    val sayOther: List<String>, // the word in the other language; empty where there is none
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

    // The group after a topic in its section (the first after the last) and whether autoplay goes on to it: not past the section's end.
    fun nextInSection(topic: Topic): Pair<Topic?, Boolean> {
        val group = topics.filter { it.section == topic.section }
        val at = group.indexOf(topic)
        return group[(at + 1) % group.size].takeIf { it != topic } to (at < group.size - 1)
    }

    companion object {
        const val SECTION_WORDS = "words"
        const val SECTION_ENGLISH = "english"
        const val SECTION_HANZI = "hanzi"
        const val KIND_PICTURE = "picture"
        const val KIND_LETTER = "letter"
        const val KIND_HANZI = "hanzi"

        private val cached = mutableMapOf<Boolean, Content>()

        // The content for the menu language: words are shown and spoken in that language only.
        fun get(ctx: Context): Content {
            val zh = Lang.isZh(ctx)
            return synchronized(this) { cached.getOrPut(zh) { load(ctx, zh) } }
        }

        private fun load(ctx: Context, zh: Boolean): Content {
            val text = ctx.assets.open("content.json").use { it.readBytes().toString(Charsets.UTF_8) }
            return parse(JSONObject(text), zh)
        }

        private fun strings(a: JSONArray?): List<String> =
            if (a == null) emptyList() else List(a.length()) { a.getString(it) }

        private fun parse(o: JSONObject, zh: Boolean): Content {
            val topics = o.getJSONArray("topics").let { ta ->
                List(ta.length()) { ti ->
                    val t = ta.getJSONObject(ti)
                    val ia = t.getJSONArray("items")
                    val items = List(ia.length()) { ii ->
                        val base = ia.getJSONObject(ii)
                        // An item's own fields are for Chinese; its "en" object replaces some of them for English.
                        val en = if (zh) null else base.optJSONObject("en")
                        fun str(k: String): String = if (en != null && en.has(k)) en.getString(k) else base.optString(k)
                        fun arr(k: String): JSONArray? = if (en != null && en.has(k)) en.optJSONArray(k) else base.optJSONArray(k)
                        val id = base.getString("id")
                        Item(
                            id = id,
                            img = str("img").ifEmpty { null },
                            text = if (en != null && en.has("text")) en.getString("text") else base.getString("text"),
                            sub = str("sub"),
                            note = str("note"),
                            word = str("word"),
                            wordSub = str("wordSub"),
                            faceIsImage = str("face") == "img",
                            sound = str("sound").ifEmpty { id },
                            say = strings(arr("say")),
                            ask = strings(arr("ask")),
                            sayOther = base.optJSONObject("en")?.optJSONArray("say").let { enSay ->
                                if (zh || enSay == null) strings(enSay) else strings(base.optJSONArray("say"))
                            },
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
