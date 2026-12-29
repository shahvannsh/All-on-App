package com.allonapp.planner

import androidx.room.Dao
import androidx.room.ColumnInfo
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "todos")
data class Todo(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val done: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val reminderAt: Long? = null,
    @ColumnInfo(defaultValue = "0") val priority: Int = 0,
    @ColumnInfo(defaultValue = "0") val repeatMode: Int = 0,
    @ColumnInfo(defaultValue = "0") val parentId: Int = 0,
    @ColumnInfo(defaultValue = "''") val project: String = "",
    @ColumnInfo(defaultValue = "0") val doneAt: Long = 0L
)

@Dao
interface TodoDao {
    @Query("SELECT * FROM todos ORDER BY done ASC, priority DESC, createdAt DESC")
    fun getAll(): Flow<List<Todo>>

    @Insert
    suspend fun insert(todo: Todo): Long

    @Update
    suspend fun update(todo: Todo)

    @Delete
    suspend fun delete(todo: Todo)

    @Query("DELETE FROM todos")
    suspend fun clear()

    @Query("DELETE FROM todos WHERE parentId = :parentId")
    suspend fun deleteChildren(parentId: Int)
}
