package com.cinevault.app

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Holds the one session, library and downloader of the app. */
class CineApp : Application() {
    lateinit var session: Session
    lateinit var files: LocalFiles
    lateinit var library: Library
    lateinit var offline: Offline

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var refreshing = false

    override fun onCreate() {
        super.onCreate()
        session = Session(this)
        files = LocalFiles(this)
        library = Library(this, files)
        offline = Offline(files, scope)
    }

    private fun mayDownload(): Boolean {
        return !(library.access.needsPass && !library.access.active)
    }

    /** Loads the list, saves the pictures and picks up movies sent from the PC ("To iPhone"). */
    suspend fun refresh() {
        if (refreshing) return
        refreshing = true
        try {
            library.load(session)
            if (!library.offline && library.loaded) {
                offline.syncImages(library.allMovies, session)
                if (mayDownload()) offline.processQueue(library.allMovies, session)
            }
        } finally {
            refreshing = false
        }
    }

    /** Called every minute while the app is open. */
    suspend fun checkQueue() {
        if (!library.offline && library.loaded && !offline.running && mayDownload()) {
            offline.processQueue(library.allMovies, session)
        }
    }
}
