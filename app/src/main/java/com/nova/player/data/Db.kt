package com.nova.player.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Room Database for persistent playback state
 */
@Database(entities = [VideoState::class, Bookmark::class], version = 2, exportSchema = false)
@TypeConverters(Converters::class)
abstract class NovaDb : RoomDatabase() {
    abstract fun novaDao(): NovaDao

    companion object {
        @Volatile
        private var INSTANCE: NovaDb? = null

        @Synchronized
        fun getInstance(context: Context): NovaDb {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context).apply {
                    INSTANCE = this
                }
            }
        }
    }

    private companion object {
        fun buildDatabase(context: Context): NovaDb {
            return Room.databaseBuilder(
                context.applicationContext,
                NovaDb::class.java,
                "nova_database"
            ).addCallback(DatabaseCallback()).build()
        }

        class DatabaseCallback : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                // Initialize any default data here
            }
        }
    }
}

/**
 * Converters for Room type conversion
 */
object Converters {
    @TypeConverter
    fun fromString(value: String?): String? = value

    @TypeConverter
    fun fromInt(value: Int?): Int? = value

    @TypeConverter
    fun fromFloat(value: Float?): Float? = value

    @TypeConverter
    fun fromBoolean(value: Boolean?): Boolean? = value

    @TypeConverter
    fun fromLongArray(value: LongArray?): String? {
        if (value == null) return null
        return value.joinToString(";")
    }

    @TypeConverter
    fun toLongArray(value: String?): LongArray? {
        if (value == null || value.isBlank()) return null
        return value.split(";").mapNotNull { it.toLongOrNull() }.toTypedArray()
    }
}

/**
 * Video state - saved per video for resume playback
 */
data class VideoState(
    val id: String,
    val uri: String,
    val position: Long,          // Current playback position in ms
    val playbackSpeed: Float = 1f,
    val delayMs: Int = 0,        // Delay before play
    val resizeMode: ResizeMode.Value = "fit",
    val selectedTrackIndex: Int?, // Audio or subtitle track index
    val autoNext: Boolean = false,
    val sleepTimerMinutes: Int = 0
)

/**
 * Bookmark for manual positioning
 */
data class Bookmark(
    val id: Long,
    val mediaId: String,
    val name: String,
    val position: Long,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * DAO for database operations
 */
@TypeConverters(Converters::class)
abstract class NovaDao {
    /**
     * Get saved state for a video
     */
    abstract suspend fun getVideoState(mediaId: String): VideoState?

    /**
     * Save video playback state
     */
    abstract suspend fun saveVideoState(videoState: VideoState)

    /**
     * Delete all state for a video
     */
    abstract suspend fun deleteVideoState(mediaId: String)

    /**
     * Get bookmark at position
     */
    abstract suspend fun getBookmarkAtPosition(mediaId: String, position: Long): Bookmark?

    /**
     * Create new bookmark
     */
    abstract suspend fun createBookmark(bookmark: Bookmark)

    /**
     * Update bookmark position
     */
    abstract suspend fun updateBookmarkPosition(bookmarkId: Long, position: Long)

    /**
     * Delete bookmark
     */
    abstract suspend fun deleteBookmark(id: Long)

    /**
     * Get all bookmarks for a media item
     */
    abstract suspend fun getBookmarksForMedia(mediaId: String): List<Bookmark>

    /**
     * Remove bookmark at current position
     */
    abstract suspend fun removeNearbyBookmark(mediaId: String, position: Long, thresholdMs: Int = 5000)
}

/**
 * Repository for database operations using Kotlin coroutines
 */
class MediaRepo(private val db: NovaDb) {
    private val dao: NovaDao by lazy { db.novaDao() }

    suspend fun getVideoState(mediaId: String): VideoState? =
        withContext(Dispatchers.IO) { dao.getVideoState(mediaId) }

    suspend fun saveVideoState(videoState: VideoState) =
        withContext(Dispatchers.IO) { dao.saveVideoState(videoState) }

    suspend fun deleteVideoState(mediaId: String) =
        withContext(Dispatchers.IO) { dao.deleteVideoState(mediaId) }

    suspend fun getBookmarksForMedia(mediaId: String): List<Bookmark> =
        withContext(Dispatchers.IO) { dao.getBookmarksForMedia(mediaId) }

    suspend fun createBookmark(bookmark: Bookmark) =
        withContext(Dispatchers.IO) { dao.createBookmark(bookmark) }

    suspend fun updateBookmarkPosition(bookmarkId: Long, position: Long) =
        withContext(Dispatchers.IO) { dao.updateBookmarkPosition(bookmarkId, position) }

    suspend fun removeNearbyBookmark(mediaId: String, position: Long, thresholdMs: Int) =
        withContext(Dispatchers.IO) { dao.removeNearbyBookmark(mediaId, position, thresholdMs) }

    suspend fun getBookmarkAtPosition(mediaId: String, position: Long): Bookmark? =
        withContext(Dispatchers.IO) { dao.getBookmarkAtPosition(mediaId, position) }

    fun observeBookmarksForMedia(mediaId: String): kotlinx.coroutines.flow.Flow<List<Bookmark>> =
        db.novaDao().liveBookmarksForMedia(mediaId) ?: emptyList()
}
