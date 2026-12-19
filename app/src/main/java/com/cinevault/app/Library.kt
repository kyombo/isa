package com.cinevault.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** The movie list of the PC, arranged like the shelves of Vyrel Movie Store on the PC. */
class Library(ctx: Context, private val files: LocalFiles) {
    private val prefs = ctx.getSharedPreferences("cinevault", Context.MODE_PRIVATE)

    var cards by mutableStateOf<List<Card>>(emptyList())
    var shelves by mutableStateOf<List<Shelf>>(emptyList())
    var hero by mutableStateOf<List<Card>>(emptyList())
    var genres by mutableStateOf<List<String>>(emptyList())
    var vjs by mutableStateOf<List<String>>(emptyList())
    var list by mutableStateOf<Set<Int>>(emptySet())
    var progress by mutableStateOf<Map<Int, Int>>(emptyMap())
    var access by mutableStateOf(Access(false, true, ""))
    var loaded by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var nonTranslatedName by mutableStateOf("Non-translated")
    var offline by mutableStateOf(false)          // the PC could not be reached: only movies saved on the phone are shown
    var allMovies by mutableStateOf<List<Movie>>(emptyList())

    fun clear() {
        cards = emptyList()
        shelves = emptyList()
        hero = emptyList()
        genres = emptyList()
        vjs = emptyList()
        list = emptySet()
        progress = emptyMap()
        loaded = false
        error = null
        offline = false
        allMovies = emptyList()
    }

    private fun readSaved(): LibraryData? {
        return try {
            if (!files.libraryFile.exists()) null else LibraryData.parse(files.libraryFile.readText())
        } catch (e: Exception) {
            null
        }
    }

    suspend fun load(session: Session) {
        if (!session.signedIn) return
        try {
            val text = session.send("/api/library", "GET", null, true)
            val r = withContext(Dispatchers.Default) { LibraryData.parse(text) }
            withContext(Dispatchers.IO) {
                try {
                    files.libraryFile.writeText(text)
                } catch (e: Exception) {
                    // the list is only a copy for offline use
                }
            }
            offline = false
            error = null
            session.sessionExpired = false
            applyData(r, null)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!session.signedIn) return
            val saved = withContext(Dispatchers.IO) { readSaved() }
            if (saved != null) {
                offline = true
                error = null
                applyData(saved, files.downloadedIds())
            } else {
                error = e.message ?: "Could not load the movies."
            }
        }
    }

    private fun localProgress(): Map<Int, Int> {
        val out = HashMap<Int, Int>()
        try {
            val o = JSONObject(prefs.getString("cv.localprogress", "{}") ?: "{}")
            val keys = o.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val id = k.toIntOrNull() ?: continue
                out[id] = o.optInt(k, 0)
            }
        } catch (e: Exception) {
            // ignore
        }
        return out
    }

    private fun applyData(r: LibraryData, onlyIds: Set<Int>?) {
        list = r.list
        val p = HashMap<Int, Int>(r.progress)
        if (onlyIds != null) {
            for ((k, v) in localProgress()) p[k] = v
        }
        progress = p
        access = r.access
        nonTranslatedName = r.nonTranslated
        allMovies = r.movies
        val shown = if (onlyIds != null) r.movies.filter { onlyIds.contains(it.id) } else r.movies
        cards = collapse(shown)
        refreshShelves()
        loaded = true
    }

    /** All episodes of one series become ONE card (like on the PC). A title with a single episode stays as it is. */
    private fun collapse(movies: List<Movie>): List<Card> {
        val groups = HashMap<String, MutableList<Movie>>()
        for (m in movies) {
            if (m.seriesKey.isNotEmpty()) groups.getOrPut(m.seriesKey) { ArrayList() }.add(m)
        }
        val seen = HashSet<String>()
        val result = ArrayList<Card>()
        for (m in movies) {
            if (m.seriesKey.isEmpty()) {
                result.add(Card("m" + m.id, m.title, m, emptyList()))
            } else {
                val g = groups[m.seriesKey]
                if (g != null && g.size >= 2) {
                    if (seen.add(m.seriesKey)) {
                        val eps = g.sortedWith(compareBy<Movie>({ it.season }, { it.episode }))
                        result.add(Card("s" + m.seriesKey, m.series, m, eps))
                    }
                } else {
                    result.add(Card("m" + m.id, m.title, m, emptyList()))
                }
            }
        }
        return result
    }

    fun isFinished(m: Movie, seconds: Int): Boolean {
        if (m.minutes <= 0) return false
        return seconds.toDouble() >= (m.minutes * 60).toDouble() * 0.95
    }

    private fun continueWatching(): List<Card> {
        val found = ArrayList<Card>()
        for (c in cards) {
            val parts: List<Movie> = if (c.isSeries) c.episodes else listOf(c.movie)
            for (m in parts) {
                val s = progress[m.id] ?: 0
                if (s >= 30 && !isFinished(m, s)) {
                    found.add(c)
                    break
                }
            }
            if (found.size >= 15) break
        }
        return found
    }

    /** Rebuilds the shelves: Continue watching, Recently added, Most watched, one per genre, one per VJ, Non-translated. */
    fun refreshShelves() {
        val out = ArrayList<Shelf>()
        val anyVj = cards.any { it.vj.isNotEmpty() }
        val translated: List<Card> = if (anyVj) cards.filter { it.vj.isNotEmpty() } else cards
        val plain: List<Card> = if (anyVj) cards.filter { it.vj.isEmpty() } else emptyList()

        val resume = continueWatching()
        if (resume.isNotEmpty()) out.add(Shelf("continue", "Continue watching", resume))
        if (translated.isNotEmpty()) out.add(Shelf("recent", "Recently added", translated.take(20)))
        val popular = translated.filter { it.views > 0 }.sortedByDescending { it.views }
        if (popular.isNotEmpty()) out.add(Shelf("popular", "Most watched", popular.take(20)))

        val genreSet = HashSet<String>()
        for (c in translated) genreSet.addAll(c.movie.genreList)
        for (g in genreSet.sorted()) {
            val inGenre = translated.filter { it.movie.genreList.contains(g) }
            if (inGenre.isNotEmpty()) out.add(Shelf("g-$g", g, inGenre.take(30)))
        }

        val vjSet = HashSet<String>()
        for (c in cards) if (c.vj.isNotEmpty()) vjSet.add(c.vj)
        val vjNames = vjSet.sorted()
        for (v in vjNames) {
            val byVj = cards.filter { it.vj == v }
            if (byVj.isNotEmpty()) out.add(Shelf("v-$v", v, byVj.take(30)))
        }
        if (plain.isNotEmpty()) out.add(Shelf("plain", nonTranslatedName, plain.take(40)))

        val allGenres = HashSet<String>()
        for (c in cards) allGenres.addAll(c.movie.genreList)
        genres = allGenres.sorted()
        vjs = vjNames
        shelves = out

        hero = (translated + plain).filter { it.wideArt != null }.take(8)
    }

    // ---------- My List and resume ----------

    fun isInList(card: Card): Boolean {
        for (id in card.allIds) if (list.contains(id)) return true
        return false
    }

    fun toggleList(card: Card, session: Session) {
        val present = card.allIds.filter { list.contains(it) }
        if (present.isEmpty()) {
            list = list + card.movie.id
            session.postQuiet("/api/list", JSONObject().put("id", card.movie.id))
        } else {
            for (id in present) {
                list = list - id
                session.postQuiet("/api/list", JSONObject().put("id", id))
            }
        }
    }

    fun saveProgress(movieId: Int, seconds: Int, session: Session) {
        progress = progress + (movieId to seconds)
        try {
            val o = JSONObject(prefs.getString("cv.localprogress", "{}") ?: "{}")
            o.put(movieId.toString(), seconds)
            prefs.edit().putString("cv.localprogress", o.toString()).apply()
        } catch (e: Exception) {
            // ignore
        }
        session.postQuiet("/api/progress", JSONObject().put("id", movieId).put("seconds", seconds))
    }
}
