package com.agcompanies.bookverse.features.library.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey val id: String,
    val title: String,
    val authors: String,
    val language: String,
    val category: String,
    val metadataJson: String,
)

@Fts4(contentEntity = BookEntity::class)
@Entity(tableName = "books_fts")
data class BookFtsEntity(
    val title: String,
    val authors: String,
)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val bookId: String,
    val status: String,
    val path: String? = null,
    val sizeBytes: Long = 0L,
    val checksum: String? = null,
    val progress: Float = 0f,
    val error: String? = null,
    val updatedAtMs: Long,
)

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val bookId: String,
    val location: String = "book",
    val createdAtMs: Long,
)

@Entity(tableName = "reading_progress")
data class ReadingProgressEntity(
    @PrimaryKey val bookId: String,
    val location: String,
    val percentage: Float = 0f,
    val updatedAtMs: Long,
)

@Entity(tableName = "reading_history")
data class ReadingHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val bookId: String,
    val openedAtMs: Long,
)

@Entity(tableName = "reading_lists")
data class ReadingListEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

@Entity(tableName = "list_items")
data class ListItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val listId: Long,
    val bookId: String,
    val addedAtMs: Long,
)

@Entity(tableName = "achievements")
data class AchievementEntity(
    @PrimaryKey val id: String,
    val unlockedAtMs: Long? = null,
    val progress: Float = 0f,
)

data class ReaderBookmarkRow(
    val bookId: String,
    val bookTitle: String,
    val location: String,
    val createdAtMs: Long,
)

@Entity(tableName = "catalogue_books")
data class CatalogueBookEntity(
    @PrimaryKey val id: String,
    val title: String,
    val authors: String,
    val language: String,
    val category: String,
    val metadataJson: String,
    val positionOrder: Int,
)

@Entity(tableName = "catalogue_sync")
data class CatalogueSyncEntity(
    @PrimaryKey val id: Int = 1,
    val url: String,
    val etag: String? = null,
    val generatedAt: String? = null,
    val totalCount: Int = 0,
    val lastSyncedAtMs: Long = 0L,
)

@Entity(tableName = "copyright_reports")
data class CopyrightReportEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val bookId: String,
    val bookTitle: String,
    val source: String,
    val reason: String,
    val createdAtMs: Long,
)

@Entity(tableName = "writer_drafts")
data class WriterDraftEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val authorName: String,
    val language: String,
    val category: String,
    val description: String,
    val submissionMode: String,
    val inlineText: String,
    val attachedFileName: String? = null,
    val attachedFilePath: String? = null,
    val attachedFormat: String? = null,
    val attachedSizeBytes: Long = 0L,
    val attachedChecksum: String? = null,
    val licenseChoice: String,
    val agreementAccepted: Boolean = false,
    val status: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val submittedAtMs: Long? = null,
)

@Dao
interface LibraryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBook(book: BookEntity)

    @Query("SELECT * FROM books WHERE id = :bookId LIMIT 1")
    suspend fun getBook(bookId: String): BookEntity?

    @Query("SELECT * FROM books ORDER BY title COLLATE NOCASE")
    suspend fun getAllBooks(): List<BookEntity>

    @Query("SELECT * FROM catalogue_books ORDER BY positionOrder ASC")
    suspend fun getAllCatalogueBooks(): List<CatalogueBookEntity>

    @Query("SELECT * FROM catalogue_books WHERE id = :bookId LIMIT 1")
    suspend fun getCatalogueBook(bookId: String): CatalogueBookEntity?

    @Query("DELETE FROM catalogue_books")
    suspend fun clearCatalogueBooks()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCatalogueBooks(books: List<CatalogueBookEntity>)

    @Transaction
    suspend fun replaceCatalogueBooks(books: List<CatalogueBookEntity>) {
        clearCatalogueBooks()
        if (books.isNotEmpty()) {
            insertCatalogueBooks(books)
        }
    }

    @Query("SELECT * FROM catalogue_sync WHERE id = 1 LIMIT 1")
    suspend fun getCatalogueSync(): CatalogueSyncEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCatalogueSync(sync: CatalogueSyncEntity)

    @Insert
    suspend fun insertCopyrightReport(report: CopyrightReportEntity): Long

    @Query("SELECT * FROM copyright_reports ORDER BY createdAtMs DESC")
    suspend fun getCopyrightReports(): List<CopyrightReportEntity>

    @Query("SELECT * FROM writer_drafts ORDER BY updatedAtMs DESC")
    fun observeWriterDrafts(): Flow<List<WriterDraftEntity>>

    @Query("SELECT * FROM writer_drafts ORDER BY updatedAtMs DESC")
    suspend fun getWriterDrafts(): List<WriterDraftEntity>

    @Query("SELECT * FROM writer_drafts WHERE id = :id LIMIT 1")
    suspend fun getWriterDraft(id: Long): WriterDraftEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWriterDraft(draft: WriterDraftEntity): Long

    @Query("DELETE FROM writer_drafts WHERE id = :id")
    suspend fun deleteWriterDraft(id: Long)

    @Query(
        "UPDATE writer_drafts SET status = :status, submittedAtMs = :submittedAtMs, updatedAtMs = :updatedAtMs WHERE id = :id",
    )
    suspend fun updateWriterDraftStatus(
        id: Long,
        status: String,
        submittedAtMs: Long?,
        updatedAtMs: Long,
    )

    @Query(
        "SELECT books.* FROM books " +
            "JOIN books_fts ON books.rowid = books_fts.rowid " +
            "WHERE books_fts MATCH :ftsQuery " +
            "ORDER BY books.title COLLATE NOCASE"
    )
    suspend fun searchBooksFts(ftsQuery: String): List<BookEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE bookId = :bookId)")
    suspend fun isBookmarked(bookId: String): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE bookId = :bookId)")
    fun observeBookmarked(bookId: String): Flow<Boolean>

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE bookId = :bookId AND location = :location)")
    suspend fun isLocationBookmarked(bookId: String, location: String): Boolean

    @Insert
    suspend fun insertBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE bookId = :bookId")
    suspend fun deleteBookmarksForBook(bookId: String)

    @Query("DELETE FROM bookmarks WHERE bookId = :bookId AND location = :location")
    suspend fun deleteBookmarkAt(bookId: String, location: String)

    @Query(
        "SELECT books.id AS bookId, books.title AS bookTitle, " +
            "bookmarks.location AS location, bookmarks.createdAtMs AS createdAtMs " +
            "FROM bookmarks JOIN books ON books.id = bookmarks.bookId " +
            "ORDER BY bookmarks.createdAtMs DESC"
    )
    fun observeReaderBookmarks(): Flow<List<ReaderBookmarkRow>>

    @Query(
        "SELECT books.id AS bookId, books.title AS bookTitle, " +
            "bookmarks.location AS location, bookmarks.createdAtMs AS createdAtMs " +
            "FROM bookmarks JOIN books ON books.id = bookmarks.bookId " +
            "ORDER BY bookmarks.createdAtMs DESC"
    )
    suspend fun getReaderBookmarks(): List<ReaderBookmarkRow>

    @Query(
        "SELECT DISTINCT books.* FROM books " +
            "JOIN bookmarks ON bookmarks.bookId = books.id " +
            "ORDER BY books.title COLLATE NOCASE"
    )
    fun observeBookmarkedBooks(): Flow<List<BookEntity>>

    @Insert
    suspend fun insertHistory(entry: ReadingHistoryEntity)

    @Query(
        "SELECT books.* FROM books " +
            "JOIN (SELECT bookId, MAX(openedAtMs) AS lastOpened FROM reading_history GROUP BY bookId) history " +
            "ON history.bookId = books.id " +
            "ORDER BY history.lastOpened DESC"
    )
    fun observeHistoryBooks(): Flow<List<BookEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(progress: ReadingProgressEntity)

    @Query("SELECT * FROM reading_progress WHERE bookId = :bookId LIMIT 1")
    suspend fun getProgress(bookId: String): ReadingProgressEntity?

    @Query(
        "SELECT books.* FROM books " +
            "JOIN reading_progress ON reading_progress.bookId = books.id " +
            "WHERE reading_progress.percentage < 1.0 " +
            "ORDER BY reading_progress.updatedAtMs DESC LIMIT 1"
    )
    fun observeContinueReading(): Flow<BookEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDownload(download: DownloadEntity)

    @Query("SELECT * FROM downloads WHERE bookId = :bookId LIMIT 1")
    suspend fun getDownload(bookId: String): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE bookId = :bookId LIMIT 1")
    fun observeDownload(bookId: String): Flow<DownloadEntity?>

    @Query(
        "SELECT books.* FROM books " +
            "JOIN downloads ON downloads.bookId = books.id " +
            "WHERE downloads.status = 'completed' " +
            "ORDER BY downloads.updatedAtMs DESC"
    )
    fun observeDownloadedBooks(): Flow<List<BookEntity>>

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM downloads WHERE status = 'completed'")
    fun observeDownloadedSize(): Flow<Long>

    @Query("DELETE FROM downloads")
    suspend fun clearDownloads()

    @Insert
    suspend fun insertReadingList(list: ReadingListEntity): Long

    @Query("UPDATE reading_lists SET name = :name, updatedAtMs = :updatedAtMs WHERE id = :id")
    suspend fun renameReadingList(id: Long, name: String, updatedAtMs: Long)

    @Query("DELETE FROM list_items WHERE listId = :listId")
    suspend fun deleteItemsInList(listId: Long)

    @Query("DELETE FROM reading_lists WHERE id = :id")
    suspend fun deleteReadingList(id: Long)

    @Query("SELECT * FROM reading_lists ORDER BY createdAtMs DESC")
    fun observeReadingLists(): Flow<List<ReadingListEntity>>

    @Query("SELECT * FROM reading_lists ORDER BY createdAtMs DESC")
    suspend fun getReadingLists(): List<ReadingListEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM list_items WHERE listId = :listId AND bookId = :bookId)")
    suspend fun isBookInList(listId: Long, bookId: String): Boolean

    @Insert
    suspend fun insertListItem(item: ListItemEntity)

    @Query(
        "SELECT books.* FROM books " +
            "JOIN list_items ON list_items.bookId = books.id " +
            "WHERE list_items.listId = :listId " +
            "ORDER BY list_items.addedAtMs DESC"
    )
    fun observeListBooks(listId: Long): Flow<List<BookEntity>>
}

@Database(
    entities = [
        BookEntity::class,
        BookFtsEntity::class,
        DownloadEntity::class,
        BookmarkEntity::class,
        ReadingProgressEntity::class,
        ReadingHistoryEntity::class,
        ReadingListEntity::class,
        ListItemEntity::class,
        AchievementEntity::class,
        CatalogueBookEntity::class,
        CatalogueSyncEntity::class,
        CopyrightReportEntity::class,
        WriterDraftEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class BookDatabase : RoomDatabase() {
    abstract fun libraryDao(): LibraryDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `catalogue_books` (" +
                        "`id` TEXT NOT NULL, `title` TEXT NOT NULL, `authors` TEXT NOT NULL, " +
                        "`language` TEXT NOT NULL, `category` TEXT NOT NULL, " +
                        "`metadataJson` TEXT NOT NULL, `positionOrder` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `catalogue_sync` (" +
                        "`id` INTEGER NOT NULL, `url` TEXT NOT NULL, `etag` TEXT, " +
                        "`generatedAt` TEXT, `totalCount` INTEGER NOT NULL, " +
                        "`lastSyncedAtMs` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `copyright_reports` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`bookId` TEXT NOT NULL, `bookTitle` TEXT NOT NULL, " +
                        "`source` TEXT NOT NULL, `reason` TEXT NOT NULL, " +
                        "`createdAtMs` INTEGER NOT NULL)",
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `writer_drafts` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`title` TEXT NOT NULL, `authorName` TEXT NOT NULL, " +
                        "`language` TEXT NOT NULL, `category` TEXT NOT NULL, " +
                        "`description` TEXT NOT NULL, `submissionMode` TEXT NOT NULL, " +
                        "`inlineText` TEXT NOT NULL, `attachedFileName` TEXT, " +
                        "`attachedFilePath` TEXT, `attachedFormat` TEXT, " +
                        "`attachedSizeBytes` INTEGER NOT NULL, `attachedChecksum` TEXT, " +
                        "`licenseChoice` TEXT NOT NULL, `agreementAccepted` INTEGER NOT NULL, " +
                        "`status` TEXT NOT NULL, `createdAtMs` INTEGER NOT NULL, " +
                        "`updatedAtMs` INTEGER NOT NULL, `submittedAtMs` INTEGER)",
                )
            }
        }
    }
}
