package com.cinevault.app

import android.content.Context
import android.os.StatFs
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Where the app keeps everything it saved from the PC (videos, pictures, the movie list). It all stays inside the app. */
class LocalFiles(ctx: Context) {
    val root: File = File(ctx.getExternalFilesDir(null) ?: ctx.filesDir, "CineVault").also { it.mkdirs() }
    val videos: File = File(root, "videos").also { it.mkdirs() }
    val images: File = File(root, "images").also { it.mkdirs() }
    val libraryFile: File = File(root, "library.json")

    fun videoFile(id: Int, ext: String): File = File(videos, "$id.$ext")

    fun existingVideo(id: Int): File? {
        val list = videos.listFiles() ?: return null
        for (f in list) {
            if (f.name.endsWith(".part")) continue
            if (f.name.substringBeforeLast('.') == id.toString()) return f
        }
        return null
    }

    fun imageFile(id: Int, wide: Boolean): File = File(images, "$id" + (if (wide) "_wide.jpg" else "_poster.jpg"))

    fun downloadedIds(): Set<Int> {
        val out = HashSet<Int>()
        val list = videos.listFiles() ?: return out
        for (f in list) {
            if (f.name.endsWith(".part")) continue
            val id = f.name.substringBeforeLast('.').toIntOrNull()
            if (id != null) out.add(id)
        }
        return out
    }

    fun videosSize(): Long {
        var total = 0L
        val list = videos.listFiles() ?: return 0L
        for (f in list) {
            if (f.name.endsWith(".part")) continue
            total += f.length()
        }
        return total
    }

    fun removeVideo(id: Int) {
        val list = videos.listFiles() ?: return
        for (f in list) {
            if (f.name.startsWith("$id.")) f.delete()
        }
    }

    fun removeAllVideos() {
        val list = videos.listFiles() ?: return
        for (f in list) f.delete()
    }

    fun freeBytes(): Long {
        return try {
            StatFs(root.path).availableBytes
        } catch (e: Exception) {
            Long.MAX_VALUE
        }
    }
}

private class StoppedByUser : Exception("stopped")

/** Saves the movies of the PC on this phone so they play without the PC. */
class Offline(private val files: LocalFiles, private val scope: CoroutineScope) {
    var have by mutableStateOf(files.downloadedIds())
    var bytes by mutableStateOf(files.videosSize())
    var running by mutableStateOf(false)
    var currentTitle by mutableStateOf("")
    var fraction by mutableStateOf(0f)
    var done by mutableStateOf(0)
    var total by mutableStateOf(0)
    var message by mutableStateOf<String?>(null)

    @Volatile
    private var stopRequested = false
    private var job: Job? = null

    fun refresh() {
        have = files.downloadedIds()
        bytes = files.videosSize()
    }

    fun remove(ids: List<Int>) {
        for (id in ids) files.removeVideo(id)
        refresh()
    }

    fun removeAll() {
        files.removeAllVideos()
        refresh()
    }

    fun stop() {
        stopRequested = true
    }

    // ---------- pictures (small: all of them are saved whenever the PC is reachable) ----------

    suspend fun syncImages(movies: List<Movie>, session: Session) {
        for (m in movies) {
            if (m.hasPoster) saveImage(m.id, false, session)
            if (m.hasWide) saveImage(m.id, true, session)
        }
    }

    private suspend fun saveImage(id: Int, wide: Boolean, session: Session) {
        val file = files.imageFile(id, wide)
        if (file.exists()) return
        val url = session.imageUrl(id, wide)
        withContext(Dispatchers.IO) {
            var conn: HttpURLConnection? = null
            try {
                conn = URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = 10000
                conn.readTimeout = 20000
                if (conn.responseCode == 200) {
                    val data = conn.inputStream.use { it.readBytes() }
                    if (data.isNotEmpty()) {
                        val tmp = File(file.path + ".tmp")
                        tmp.writeBytes(data)
                        tmp.renameTo(file)
                    }
                }
            } catch (e: Exception) {
                // a missing picture is not important
            } finally {
                conn?.disconnect()
            }
        }
    }

    // ---------- videos ----------

    private fun openFor(url: String, from: Long): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 90000
        if (from > 0) c.setRequestProperty("Range", "bytes=$from-")
        return c
    }

    /** Downloads one big file with progress. A stopped or broken download is continued next time from where it ended. */
    private fun fetchBlocking(url: String, dest: File, onProgress: (Float) -> Unit) {
        val part = File(dest.path + ".part")
        var existing = if (part.exists()) part.length() else 0L
        var conn = openFor(url, existing)
        try {
            var code = conn.responseCode
            if (code == 416) {
                // the saved part does not fit the file any more: start again from the beginning
                conn.disconnect()
                part.delete()
                existing = 0L
                conn = openFor(url, 0L)
                code = conn.responseCode
            }
            if (code != 200 && code != 206) {
                when (code) {
                    403 -> throw ApiError("You need an active pass to download.")
                    404 -> throw ApiError("The video file was not found on the PC. Plug in its disk and try again.")
                    else -> throw ApiError("The PC answered with error $code.")
                }
            }
            val append = code == 206 && existing > 0
            if (!append) existing = 0L
            val length = conn.contentLengthLong
            val totalSize = if (length > 0) existing + length else 0L
            var written = existing
            var lastReported = -1f
            val buffer = ByteArray(64 * 1024)
            conn.inputStream.use { input ->
                FileOutputStream(part, append).use { out ->
                    while (true) {
                        if (stopRequested) throw StoppedByUser()
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        written += n
                        if (totalSize > 0) {
                            val f = written.toFloat() / totalSize.toFloat()
                            if (f - lastReported >= 0.004f) {
                                lastReported = f
                                onProgress(f)
                            }
                        }
                    }
                }
            }
            if (totalSize > 0 && written < totalSize) {
                throw ApiError("The download was interrupted (connection lost or storage full). Press download again to continue.")
            }
            if (dest.exists()) dest.delete()
            if (!part.renameTo(dest)) throw ApiError("The movie could not be saved on this phone.")
        } catch (e: IOException) {
            throw ApiError("The download was interrupted (connection lost or storage full). Press download again to continue.")
        } finally {
            conn.disconnect()
        }
    }

    /** Downloads every playable movie in the list that is not on the phone yet, one after the other. */
    fun download(movies: List<Movie>, session: Session, onFinish: (() -> Unit)? = null) {
        if (running) {
            message = "A download is already running."
            return
        }
        val todo = movies.filter { it.playable && it.available && !have.contains(it.id) }
        if (todo.isEmpty()) {
            message = "Nothing new to download."
            return
        }
        running = true
        stopRequested = false
        message = null
        done = 0
        total = todo.size
        job = scope.launch {
            var failed = 0
            var lastError = ""
            var noSpace = false
            for (m in todo) {
                if (stopRequested) break
                if (files.freeBytes() < 1_500_000_000L) {
                    noSpace = true
                    break
                }
                currentTitle = m.title
                fraction = 0f
                saveImage(m.id, false, session)
                val url = session.streamUrl(m.id)
                try {
                    withContext(Dispatchers.IO) {
                        fetchBlocking(url, files.videoFile(m.id, m.ext.lowercase())) { f -> fraction = f }
                    }
                    done += 1
                    refresh()
                } catch (e: StoppedByUser) {
                    break
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (stopRequested) break
                    failed += 1
                    lastError = e.message ?: ""
                }
            }
            running = false
            currentTitle = ""
            refresh()
            onFinish?.invoke()
            message = when {
                stopRequested -> "Download stopped. $done saved."
                noSpace -> "The phone storage is almost full. $done saved."
                failed > 0 -> "$done saved, $failed could not be downloaded. $lastError"
                else -> "All done: $done saved on this phone."
            }
        }
    }

    // ---------- "To iPhone" on the PC (works for Android too) ----------

    /** Movies the PC asked this phone to save: download them by themselves; saved ones leave the PC's queue. */
    suspend fun processQueue(movies: List<Movie>, session: Session) {
        if (running) return
        val ids = ArrayList<Int>()
        try {
            val o = session.getJson("/api/queue")
            val arr = o.optJSONArray("ids") ?: return
            for (i in 0 until arr.length()) ids.add(arr.optInt(i))
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            return
        }
        if (ids.isEmpty()) return
        refresh()
        val saved = ids.filter { have.contains(it) }
        if (saved.isNotEmpty()) session.postQuiet("/api/queue/done", JSONObject().put("ids", JSONArray(saved)))
        val wanted = ids.toSet() - saved.toSet()
        if (wanted.isEmpty()) return
        val todo = movies.filter { wanted.contains(it.id) && it.playable && it.available }
        // a movie the phone cannot play (or that is missing on the PC) would never download: take it off the queue
        val skip = wanted - todo.map { it.id }.toSet()
        if (skip.isNotEmpty()) session.postQuiet("/api/queue/done", JSONObject().put("ids", JSONArray(skip.toList())))
        if (todo.isEmpty()) return
        download(todo, session) {
            val nowSaved = todo.map { it.id }.filter { have.contains(it) }
            if (nowSaved.isNotEmpty()) session.postQuiet("/api/queue/done", JSONObject().put("ids", JSONArray(nowSaved)))
        }
    }
}
