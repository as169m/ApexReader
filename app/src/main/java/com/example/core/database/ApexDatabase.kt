package com.example.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        BookEntity::class,
        ReadingPositionEntity::class,
        BookCollectionEntity::class,
        CollectionBookCrossRef::class,
        BookmarkEntity::class,
        HighlightEntity::class,
        BookNoteEntity::class,
        VocabularyWordEntity::class,
        ReadingSessionEntity::class,
        ReadingGoalEntity::class,
        ReadingJournalEntity::class,
        AuthorizedFolderEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ApexReaderDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao
    abstract fun readingPositionDao(): ReadingPositionDao
    abstract fun collectionDao(): CollectionDao
    abstract fun annotationDao(): AnnotationDao
    abstract fun statisticsDao(): StatisticsDao

    companion object {
        @Volatile
        private var INSTANCE: ApexReaderDatabase? = null

        fun getInstance(context: Context): ApexReaderDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ApexReaderDatabase::class.java,
                    "apex_reader.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
