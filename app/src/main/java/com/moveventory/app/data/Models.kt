package com.moveventory.app.data

import androidx.room.*
import com.moveventory.app.domain.BoxQr

@Entity data class Project(@PrimaryKey val id: String = BoxQr.newId(), val name: String,
    val movingDate: String = "", val plannedBoxes: Int? = null, val currency: String = "GBP",
    val budget: String = "0.00", val archived: Boolean = false)

@Entity(indices = [Index("projectId")], foreignKeys = [ForeignKey(entity = Project::class, parentColumns = ["id"], childColumns = ["projectId"], onDelete = ForeignKey.CASCADE)])
data class RoomRecord(@PrimaryKey val id: String = BoxQr.newId(), val projectId: String, val name: String)

@Entity(indices = [Index("projectId"), Index(value = ["projectId", "code"], unique = true)],
    foreignKeys = [ForeignKey(entity = Project::class, parentColumns = ["id"], childColumns = ["projectId"], onDelete = ForeignKey.CASCADE)])
data class Box(@PrimaryKey val id: String = BoxQr.newId(), val projectId: String, val code: String,
    val name: String, val sourceRoom: String = "", val destination: String = "", val location: String = "",
    val status: String = "PLANNED", val fragile: Boolean = false, val heavy: Boolean = false,
    val openFirst: Boolean = false, val notes: String = "", val updatedAt: Long = System.currentTimeMillis())

@Entity(indices = [Index("boxId")], foreignKeys = [ForeignKey(entity = Box::class, parentColumns = ["id"], childColumns = ["boxId"], onDelete = ForeignKey.CASCADE)])
data class Item(@PrimaryKey val id: String = BoxQr.newId(), val boxId: String, val name: String, val quantity: Int = 1,
    val category: String = "", val tags: String = "", val description: String = "")

@Entity(indices = [Index("boxId")], foreignKeys = [ForeignKey(entity = Box::class, parentColumns = ["id"], childColumns = ["boxId"], onDelete = ForeignKey.CASCADE)])
data class Movement(@PrimaryKey val id: String = BoxQr.newId(), val boxId: String, val oldStatus: String, val newStatus: String,
    val location: String, val timestamp: Long = System.currentTimeMillis())

@Entity(indices = [Index("projectId")], foreignKeys = [ForeignKey(entity = Project::class, parentColumns = ["id"], childColumns = ["projectId"], onDelete = ForeignKey.CASCADE)])
data class ItemTransfer(@PrimaryKey val id: String = BoxQr.newId(), val projectId: String, val itemName: String,
    val fromBoxId: String, val toBoxId: String, val quantity: Int, val timestamp: Long = System.currentTimeMillis())

@Entity(indices = [Index("projectId")], foreignKeys = [ForeignKey(entity = Project::class, parentColumns = ["id"], childColumns = ["projectId"], onDelete = ForeignKey.CASCADE)])
data class MovingTask(@PrimaryKey val id: String = BoxQr.newId(), val projectId: String, val title: String, val dueDate: String = "", val done: Boolean = false)

@Entity(indices = [Index("projectId")], foreignKeys = [ForeignKey(entity = Project::class, parentColumns = ["id"], childColumns = ["projectId"], onDelete = ForeignKey.CASCADE)])
data class Expense(@PrimaryKey val id: String = BoxQr.newId(), val projectId: String, val title: String, val amount: String, val currency: String, val estimated: Boolean = false)

@Entity(indices = [Index("projectId")], foreignKeys = [ForeignKey(entity = Project::class, parentColumns = ["id"], childColumns = ["projectId"], onDelete = ForeignKey.CASCADE)])
data class Quote(@PrimaryKey val id: String = BoxQr.newId(), val projectId: String, val company: String, val amount: String, val currency: String, val services: String)

@Fts4 @Entity(tableName = "search_index") data class SearchDocument(
    val boxId: String, val itemId: String, val terms: String)

data class Snapshot(val projects: List<Project> = emptyList(), val rooms: List<RoomRecord> = emptyList(), val boxes: List<Box> = emptyList(),
    val items: List<Item> = emptyList(), val movements: List<Movement> = emptyList(), val transfers: List<ItemTransfer> = emptyList(),
    val tasks: List<MovingTask> = emptyList(), val expenses: List<Expense> = emptyList(), val quotes: List<Quote> = emptyList(),
    val operations:Operations = Operations(), val planning:Planning = Planning())

data class FinderHit(val box: Box, val items: List<Item>, val score: Int)
