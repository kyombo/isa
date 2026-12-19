package com.cinevault.app

import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale

// ---------- small helpers for reading the PC's answers ----------

fun JSONObject.str(name: String): String {
    if (!has(name) || isNull(name)) return ""
    return optString(name, "")
}

fun JSONObject.int(name: String): Int {
    if (!has(name) || isNull(name)) return 0
    return optInt(name, 0)
}

fun JSONObject.dbl(name: String): Double {
    if (!has(name) || isNull(name)) return 0.0
    val v = optDouble(name, 0.0)
    return if (v.isNaN()) 0.0 else v
}

fun JSONObject.flag(name: String, fallback: Boolean): Boolean {
    if (!has(name) || isNull(name)) return fallback
    return optBoolean(name, fallback)
}

data class Access(val needsPass: Boolean, val active: Boolean, val ends: String) {
    companion object {
        fun from(o: JSONObject?): Access {
            if (o == null) return Access(false, true, "")
            return Access(o.flag("required", false), o.flag("active", true), o.str("ends"))
        }
    }
}

private val PLAYABLE_EXT = setOf("mp4", "m4v", "mov", "mkv", "webm", "3gp", "ts")

private fun parseAdded(text: String): Long {
    if (text.isEmpty()) return 0L
    return try {
        val f = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
        f.parse(text)?.time ?: 0L
    } catch (e: Exception) {
        0L
    }
}

data class Movie(
    val id: Int,
    val title: String,
    val year: Int,
    val rating: Double,
    val minutes: Int,
    val genres: String,
    val desc: String,
    val vj: String,
    val views: Int,
    val added: String,
    val series: String,
    val seriesKey: String,
    val season: Int,
    val episode: Int,
    val ext: String,
    val available: Boolean,
    val hasPoster: Boolean,
    val realPoster: Boolean,
    val hasWide: Boolean
) {
    /** Android plays more than an iPhone: MP4, M4V, MOV, MKV, WEBM, 3GP. AVI and WMV do not play. */
    val playable: Boolean get() = PLAYABLE_EXT.contains(ext.lowercase(Locale.US))

    val addedMillis: Long = parseAdded(added)

    val genreList: List<String>
        get() = genres.split(",").map { it.trim() }.filter { it.isNotEmpty() }

    /** 119 minutes -> "1h 59m" */
    val durationText: String
        get() {
            if (minutes <= 0) return ""
            val h = minutes / 60
            val m = minutes % 60
            if (h == 0) return "${m}m"
            if (m == 0) return "${h}h"
            return "${h}h ${m}m"
        }

    companion object {
        fun from(o: JSONObject): Movie {
            return Movie(
                id = o.int("id"),
                title = o.str("title"),
                year = o.int("year"),
                rating = o.dbl("rating"),
                minutes = o.int("minutes"),
                genres = o.str("genres"),
                desc = o.str("desc"),
                vj = o.str("vj"),
                views = o.int("views"),
                added = o.str("added"),
                series = o.str("series"),
                seriesKey = o.str("seriesKey"),
                season = o.int("season"),
                episode = o.int("episode"),
                ext = o.str("ext"),
                available = o.flag("available", true),
                hasPoster = o.flag("hasPoster", false),
                realPoster = o.flag("realPoster", false),
                hasWide = o.flag("hasWide", false)
            )
        }
    }
}

/** One card on a shelf: a movie, or all episodes of one series. */
data class Card(
    val id: String,
    val title: String,
    val movie: Movie,            // the movie itself, or the newest episode of the series
    val episodes: List<Movie>    // empty for a normal movie, otherwise in watching order
) {
    val isSeries: Boolean get() = episodes.isNotEmpty()

    val vj: String
        get() {
            if (isSeries) {
                for (e in episodes) if (e.vj.isNotEmpty()) return e.vj
                return ""
            }
            return movie.vj
        }

    val rating: Double
        get() {
            if (isSeries) {
                var best = 0.0
                for (e in episodes) if (e.rating > best) best = e.rating
                return best
            }
            return movie.rating
        }

    val year: Int
        get() {
            if (isSeries) {
                var first = 0
                for (e in episodes) if (e.year > 0 && (first == 0 || e.year < first)) first = e.year
                return first
            }
            return movie.year
        }

    val views: Int
        get() {
            if (isSeries) {
                var total = 0
                for (e in episodes) total += e.views
                return total
            }
            return movie.views
        }

    val genres: String get() = movie.genres

    val desc: String
        get() {
            if (isSeries) {
                for (e in episodes) if (e.desc.isNotEmpty()) return e.desc
            }
            return movie.desc
        }

    val seasons: List<Int> get() = episodes.map { it.season }.toSet().sorted()

    val allIds: List<Int> get() = if (isSeries) episodes.map { it.id } else listOf(movie.id)

    /** The movie whose poster stands for this card. */
    val art: Movie
        get() {
            if (!isSeries) return movie
            for (e in episodes) if (e.realPoster) return e
            for (e in episodes) if (e.hasPoster) return e
            return movie
        }

    /** The movie whose wide banner picture stands for this card (null when there is none). */
    val wideArt: Movie?
        get() {
            if (!isSeries) return if (movie.hasWide) movie else null
            for (e in episodes) if (e.hasWide) return e
            return null
        }

    val newEpisodes: Int
        get() {
            val cutoff = System.currentTimeMillis() - 7L * 24L * 3600L * 1000L
            var n = 0
            for (e in episodes) if (e.addedMillis > cutoff) n += 1
            return n
        }

    /** "2 seasons · 20 ep" or the year */
    val subtitle: String
        get() {
            if (isSeries) {
                val s = maxOf(1, seasons.size)
                val word = if (s == 1) "season" else "seasons"
                return "$s $word · ${episodes.size} ep"
            }
            if (movie.year > 0) return movie.year.toString()
            return ""
        }
}

data class Shelf(val id: String, val title: String, val cards: List<Card>)

// ---------- answers of the PC ----------

data class LoginResult(
    val token: String,
    val userId: Int,
    val username: String,
    val name: String,
    val admin: Boolean,
    val access: Access
) {
    companion object {
        fun from(o: JSONObject): LoginResult {
            return LoginResult(
                token = o.str("token"),
                userId = o.int("userId"),
                username = o.str("username"),
                name = o.str("name"),
                admin = o.flag("admin", false),
                access = Access.from(o.optJSONObject("access"))
            )
        }
    }
}

data class LibraryData(
    val movies: List<Movie>,
    val list: Set<Int>,
    val progress: Map<Int, Int>,
    val nonTranslated: String,
    val access: Access,
    val name: String,
    val admin: Boolean
) {
    companion object {
        fun parse(text: String): LibraryData {
            val o = JSONObject(text)
            val arr: JSONArray = o.optJSONArray("movies") ?: JSONArray()
            val movies = ArrayList<Movie>(arr.length())
            for (i in 0 until arr.length()) {
                val m = arr.optJSONObject(i) ?: continue
                movies.add(Movie.from(m))
            }
            val list = HashSet<Int>()
            val la = o.optJSONArray("list")
            if (la != null) {
                for (i in 0 until la.length()) list.add(la.optInt(i))
            }
            val progress = HashMap<Int, Int>()
            val po = o.optJSONObject("progress")
            if (po != null) {
                val keys = po.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val id = k.toIntOrNull() ?: continue
                    progress[id] = po.optInt(k, 0)
                }
            }
            val nt = o.str("nonTranslated")
            return LibraryData(
                movies = movies,
                list = list,
                progress = progress,
                nonTranslated = if (nt.isEmpty()) "Non-translated" else nt,
                access = Access.from(o.optJSONObject("access")),
                name = o.str("name"),
                admin = o.flag("admin", false)
            )
        }
    }
}

data class Plan(val name: String, val caption: String, val hours: Int, val price: Int, val best: Boolean)

data class PlansResult(
    val plans: List<Plan>,
    val payTo: String,
    val phone: String,
    val waiting: Boolean,
    val access: Access
) {
    companion object {
        fun from(o: JSONObject): PlansResult {
            val out = ArrayList<Plan>()
            val arr = o.optJSONArray("plans")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val p = arr.optJSONObject(i) ?: continue
                    out.add(Plan(p.str("name"), p.str("caption"), p.int("hours"), p.int("price"), p.flag("best", false)))
                }
            }
            return PlansResult(out, o.str("payTo"), o.str("phone"), o.flag("waiting", false), Access.from(o.optJSONObject("access")))
        }
    }
}

data class PayResult(val ok: Boolean, val reference: String, val amount: Int, val payTo: String) {
    companion object {
        fun from(o: JSONObject): PayResult {
            return PayResult(o.flag("ok", true), o.str("reference"), o.int("amount"), o.str("payTo"))
        }
    }
}
