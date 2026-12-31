package com.lumina.reader.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.lumina.reader.data.local.entity.BookShelfCrossRef
import com.lumina.reader.data.local.entity.ShelfEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ShelfDao {

    @Query("SELECT * FROM shelves ORDER BY name COLLATE NOCASE ASC")
    fun observeShelves(): Flow<List<ShelfEntity>>

    @Query("SELECT * FROM book_shelf_cross_ref")
    fun observeAllCrossRefs(): Flow<List<BookShelfCrossRef>>

    @Query("SELECT * FROM shelves ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAllShelvesSync(): List<ShelfEntity>

    @Query("SELECT * FROM book_shelf_cross_ref")
    suspend fun getAllCrossRefsSync(): List<BookShelfCrossRef>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShelf(shelf: ShelfEntity): Long

    @Delete
    suspend fun deleteShelf(shelf: ShelfEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCrossRef(ref: BookShelfCrossRef)

    @Query("DELETE FROM book_shelf_cross_ref WHERE bookId = :bookId AND shelfId = :shelfId")
    suspend fun deleteCrossRef(bookId: String, shelfId: Long)
}
