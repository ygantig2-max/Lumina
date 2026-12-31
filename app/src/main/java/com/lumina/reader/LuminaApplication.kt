package com.lumina.reader

import android.app.Application
import com.lumina.reader.data.local.LuminaDatabase
import com.lumina.reader.data.preferences.SettingsDataStore
import com.lumina.reader.data.repository.BookRepository
import com.lumina.reader.epub.EpubParser

class AppContainer(application: Application) {
    val database: LuminaDatabase = LuminaDatabase.getInstance(application)
    val settingsDataStore: SettingsDataStore = SettingsDataStore(application)
    val epubParser: EpubParser = EpubParser()
    val bookRepository: BookRepository = BookRepository(
        context = application,
        bookDao = database.bookDao(),
        readerDao = database.readerDao(),
        shelfDao = database.shelfDao(),
        epubParser = epubParser
    )
}

class LuminaApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
