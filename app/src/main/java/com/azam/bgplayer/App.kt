package com.azam.bgplayer

import android.app.Application
import com.azam.bgplayer.data.DownloadStore
import com.azam.bgplayer.data.LibraryStore
import com.azam.bgplayer.data.OkDownloader
import org.schabi.newpipe.extractor.NewPipe

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        NewPipe.init(OkDownloader.instance)
        LibraryStore.init(this)
        DownloadStore.init(this) // offline songs (needs LibraryStore first)
    }
}
