package com.moveventory.app.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao interface InventoryDao {
    @RawQuery(observedEntities=[Project::class, RoomRecord::class, Box::class, Item::class, Movement::class, ItemTransfer::class,
    MovingTask::class, Expense::class, Quote::class, SearchDocument::class,PropertyProfile::class,HouseholdMember::class,
    StoragePlace::class,Shipment::class,ShipmentBox::class,RemovalCompany::class,QuotePayment::class,Attachment::class,
    LooseItem::class,TaskOptions::class,ItemOptions::class,ProjectPlan::class,RoomPlan::class,BoxPlan::class,ItemPlan::class,TaskPlan::class,QuotePlan::class,ExpensePlan::class,CompanyPlan::class,MemberPlan::class,AttachmentPlan::class,StoragePlan::class,MemberRoom::class,LoosePlan::class,LoosePlacement::class])
    fun watchSnapshot(query:androidx.sqlite.db.SupportSQLiteQuery): Flow<Int>

    @Query("SELECT * FROM Project ORDER BY archived, name") fun projects(): Flow<List<Project>>
    @Query("SELECT * FROM Box ORDER BY code") fun boxes(): Flow<List<Box>>
    @Query("SELECT * FROM Item ORDER BY name") fun items(): Flow<List<Item>>
    @Query("SELECT * FROM RoomRecord ORDER BY name") fun rooms(): Flow<List<RoomRecord>>
    @Query("SELECT * FROM MovingTask ORDER BY done, dueDate, title") fun tasks(): Flow<List<MovingTask>>
    @Query("SELECT * FROM Expense") fun expenses(): Flow<List<Expense>>
    @Query("SELECT * FROM Quote") fun quotes(): Flow<List<Quote>>
    @Query("SELECT * FROM Movement ORDER BY timestamp DESC") fun movements(): Flow<List<Movement>>
    @Query("SELECT * FROM ItemTransfer ORDER BY timestamp DESC") fun transfers(): Flow<List<ItemTransfer>>
    @Upsert suspend fun project(value: Project)
    @Insert suspend fun box(value: Box)
    @Update suspend fun updateBox(value: Box)
    @Upsert suspend fun item(value: Item)
    @Upsert suspend fun room(value: RoomRecord)
    @Upsert suspend fun task(value: MovingTask)
    @Upsert suspend fun expense(value: Expense)
    @Upsert suspend fun quote(value: Quote)
    @Insert suspend fun movement(value: Movement)
    @Insert suspend fun transfer(value: ItemTransfer)
    @Delete suspend fun deleteItem(value: Item)
    @Delete suspend fun deleteBox(value: Box)
    @Delete suspend fun deleteTask(value: MovingTask)
    @Delete suspend fun deleteProject(value:Project)
    @Delete suspend fun deleteRoom(value:RoomRecord)
    @Delete suspend fun deleteExpense(value:Expense)
    @Delete suspend fun deleteQuote(value:Quote)
    @Query("SELECT * FROM Box WHERE id=:id") suspend fun boxById(id: String): Box?
    @Query("SELECT * FROM Item WHERE id=:id") suspend fun itemById(id: String): Item?
    @Query("SELECT * FROM Item WHERE boxId=:id") suspend fun contents(id: String): List<Item>
    @Query("SELECT * FROM Box WHERE projectId=:projectId") suspend fun projectBoxes(projectId: String): List<Box>
    @Query("DELETE FROM search_index WHERE boxId=:id") suspend fun clearIndex(id: String)
    @Insert suspend fun index(documents: List<SearchDocument>)
    @Query("SELECT boxId FROM search_index WHERE terms MATCH :query") suspend fun search(query: String): List<String>
    @Query("DELETE FROM Project") suspend fun deleteAll()
    @Query("SELECT * FROM Project") suspend fun allProjects(): List<Project>
    @Query("SELECT * FROM RoomRecord") suspend fun allRooms(): List<RoomRecord>
    @Query("SELECT * FROM Box") suspend fun allBoxes(): List<Box>
    @Query("SELECT * FROM Item") suspend fun allItems(): List<Item>
    @Query("SELECT * FROM Movement") suspend fun allMovements(): List<Movement>
    @Query("SELECT * FROM ItemTransfer") suspend fun allTransfers(): List<ItemTransfer>
    @Query("SELECT * FROM MovingTask") suspend fun allTasks(): List<MovingTask>
    @Query("SELECT * FROM Expense") suspend fun allExpenses(): List<Expense>
    @Query("SELECT * FROM Quote") suspend fun allQuotes(): List<Quote>
    @Query("DELETE FROM search_index") suspend fun clearSearch()
}

@Database(entities = [Project::class, RoomRecord::class, Box::class, Item::class, Movement::class, ItemTransfer::class,
    MovingTask::class, Expense::class, Quote::class, SearchDocument::class,PropertyProfile::class,HouseholdMember::class,
    StoragePlace::class,Shipment::class,ShipmentBox::class,RemovalCompany::class,QuotePayment::class,Attachment::class,
    LooseItem::class,TaskOptions::class,ItemOptions::class,ProjectPlan::class,RoomPlan::class,BoxPlan::class,ItemPlan::class,TaskPlan::class,QuotePlan::class,ExpensePlan::class,CompanyPlan::class,MemberPlan::class,AttachmentPlan::class,StoragePlan::class,MemberRoom::class,LoosePlan::class,LoosePlacement::class], version = 4, exportSchema = true,
    autoMigrations=[AutoMigration(from=1,to=2),AutoMigration(from=2,to=3),AutoMigration(from=3,to=4)])
abstract class InventoryDatabase : RoomDatabase() {
    abstract fun dao(): InventoryDao
    abstract fun operations():OperationsDao
    abstract fun planning():PlanningDao
    companion object {
        fun open(context: Context) = Room.databaseBuilder(context, InventoryDatabase::class.java, "moveventory.db").build()
    }
}
