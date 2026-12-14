package com.example.core.common

import android.content.Context
import com.example.core.database.ApexReaderDatabase
import com.example.core.database.ApexRepository
import com.example.core.datastore.ReaderPreferencesStore
import com.example.engine.library.BookImportEngine
import com.example.engine.speech.TextToSpeechEngine

/**
 * Clean constructor-injection container for Apex Reader.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: ApexReaderDatabase by lazy { ApexReaderDatabase.getInstance(appContext) }
    val repository: ApexRepository by lazy { ApexRepository(database) }
    val preferencesStore: ReaderPreferencesStore by lazy { ReaderPreferencesStore(appContext) }
    val importEngine: BookImportEngine by lazy { BookImportEngine(appContext, repository) }
    val ttsEngine: TextToSpeechEngine by lazy { TextToSpeechEngine(appContext) }

    fun release() {
        ttsEngine.shutdown()
    }
}
