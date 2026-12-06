package com.moveventory.app.data

import androidx.room.*

@Entity(foreignKeys=[ForeignKey(entity=Project::class,parentColumns=["id"],childColumns=["projectId"],onDelete=ForeignKey.CASCADE)])
data class ProjectPlan(@PrimaryKey val projectId:String, val packingStart:String="", val completionDate:String="", val stage:String="PLANNING", val reminder:String="OFF", val companyId:String="", val notes:String="")

@Entity(foreignKeys=[ForeignKey(entity=RoomRecord::class,parentColumns=["id"],childColumns=["roomId"],onDelete=ForeignKey.CASCADE)])
data class RoomPlan(@PrimaryKey val roomId:String, val propertyId:String="", val colour:String="TEAL", val icon:String="ROOM", val plannedBoxes:String="", val notes:String="", val checklist:String="")

@Entity(foreignKeys=[ForeignKey(entity=Box::class,parentColumns=["id"],childColumns=["boxId"],onDelete=ForeignKey.CASCADE)])
data class BoxPlan(@PrimaryKey val boxId:String, val size:String="", val length:String="", val width:String="", val height:String="", val lengthUnit:String="cm", val weight:String="", val weightUnit:String="kg", val packingDate:String="", val priority:String="STANDARD", val memberId:String="")

@Entity(foreignKeys=[ForeignKey(entity=Item::class,parentColumns=["id"],childColumns=["itemId"],onDelete=ForeignKey.CASCADE)])
data class ItemPlan(@PrimaryKey val itemId:String, val unit:String="")

@Entity(foreignKeys=[ForeignKey(entity=MovingTask::class,parentColumns=["id"],childColumns=["taskId"],onDelete=ForeignKey.CASCADE)])
data class TaskPlan(@PrimaryKey val taskId:String, val category:String="PACKING", val priority:String="STANDARD", val roomId:String="")

@Entity(foreignKeys=[ForeignKey(entity=Quote::class,parentColumns=["id"],childColumns=["quoteId"],onDelete=ForeignKey.CASCADE)])
data class QuotePlan(@PrimaryKey val quoteId:String, val companyId:String="", val reminder:String="OFF", val quoteDate:String="", val expiryDate:String="", val movingDate:String="", val deposit:String="", val packing:String="UNKNOWN", val loading:String="UNKNOWN", val unloading:String="UNKNOWN", val dismantling:String="UNKNOWN", val reassembly:String="UNKNOWN", val storage:String="UNKNOWN", val materials:String="UNKNOWN", val additionalCharges:String="", val insurance:String="", val exclusions:String="", val cancellation:String="", val notes:String="")

@Entity(foreignKeys=[ForeignKey(entity=Expense::class,parentColumns=["id"],childColumns=["expenseId"],onDelete=ForeignKey.CASCADE)])
data class ExpensePlan(@PrimaryKey val expenseId:String, val category:String="OTHER", val date:String="", val notes:String="")

@Entity(foreignKeys=[ForeignKey(entity=RemovalCompany::class,parentColumns=["id"],childColumns=["companyId"],onDelete=ForeignKey.CASCADE)])
data class CompanyPlan(@PrimaryKey val companyId:String, val address:String="", val services:String="", val booking:String="UNDECIDED")

@Entity(foreignKeys=[ForeignKey(entity=HouseholdMember::class,parentColumns=["id"],childColumns=["memberId"],onDelete=ForeignKey.CASCADE)])
data class MemberPlan(@PrimaryKey val memberId:String, val avatar:String="PERSON", val roomId:String="", val notes:String="")

@Entity(foreignKeys=[ForeignKey(entity=Attachment::class,parentColumns=["id"],childColumns=["attachmentId"],onDelete=ForeignKey.CASCADE)])
data class AttachmentPlan(@PrimaryKey val attachmentId:String, val itemId:String="", val quoteId:String="", val expenseId:String="", val taskId:String="", val storageId:String="", val category:String="OTHER", val condition:String="GENERAL", val notes:String="", val expiryDate:String="", val reminder:String="OFF")

@Entity(foreignKeys=[ForeignKey(entity=StoragePlace::class,parentColumns=["id"],childColumns=["storageId"],onDelete=ForeignKey.CASCADE)])
data class StoragePlan(@PrimaryKey val storageId:String, val reminder:String="OFF")

data class Planning(val projectPlans:List<ProjectPlan> = emptyList(), val roomPlans:List<RoomPlan> = emptyList(), val boxPlans:List<BoxPlan> = emptyList(), val itemPlans:List<ItemPlan> = emptyList(), val taskPlans:List<TaskPlan> = emptyList(), val quotePlans:List<QuotePlan> = emptyList(), val expensePlans:List<ExpensePlan> = emptyList(), val companyPlans:List<CompanyPlan> = emptyList(), val memberPlans:List<MemberPlan> = emptyList(), val attachmentPlans:List<AttachmentPlan> = emptyList(), val storagePlans:List<StoragePlan> = emptyList(), val memberRooms:List<MemberRoom> = emptyList(), val loosePlans:List<LoosePlan> = emptyList(), val loosePlacements:List<LoosePlacement> = emptyList())

@Dao interface PlanningDao {
    @Query("SELECT * FROM MemberRoom") suspend fun memberRooms():List<MemberRoom>
    @Query("DELETE FROM MemberRoom WHERE memberId=:id") suspend fun clearMemberRooms(id:String)
    @Upsert suspend fun save(value:MemberRoom)
    @Query("SELECT * FROM LoosePlan") suspend fun loosePlans():List<LoosePlan>
    @Upsert suspend fun save(value:LoosePlan)
    @Query("SELECT * FROM LoosePlacement") suspend fun loosePlacements():List<LoosePlacement>
    @Upsert suspend fun save(value:LoosePlacement)
    @RawQuery(observedEntities=[ProjectPlan::class,RoomPlan::class,BoxPlan::class,ItemPlan::class,TaskPlan::class,QuotePlan::class,ExpensePlan::class,CompanyPlan::class,MemberPlan::class,AttachmentPlan::class,StoragePlan::class,MemberRoom::class,LoosePlan::class,LoosePlacement::class])
    fun watch(query:androidx.sqlite.db.SupportSQLiteQuery):kotlinx.coroutines.flow.Flow<Int>
    @Query("SELECT * FROM ProjectPlan") suspend fun projectPlans():List<ProjectPlan>
    @Upsert suspend fun save(value:ProjectPlan)
    @Query("SELECT * FROM RoomPlan") suspend fun roomPlans():List<RoomPlan>
    @Upsert suspend fun save(value:RoomPlan)
    @Query("SELECT * FROM BoxPlan") suspend fun boxPlans():List<BoxPlan>
    @Upsert suspend fun save(value:BoxPlan)
    @Query("SELECT * FROM ItemPlan") suspend fun itemPlans():List<ItemPlan>
    @Upsert suspend fun save(value:ItemPlan)
    @Query("SELECT * FROM TaskPlan") suspend fun taskPlans():List<TaskPlan>
    @Upsert suspend fun save(value:TaskPlan)
    @Query("SELECT * FROM QuotePlan") suspend fun quotePlans():List<QuotePlan>
    @Upsert suspend fun save(value:QuotePlan)
    @Query("SELECT * FROM ExpensePlan") suspend fun expensePlans():List<ExpensePlan>
    @Upsert suspend fun save(value:ExpensePlan)
    @Query("SELECT * FROM CompanyPlan") suspend fun companyPlans():List<CompanyPlan>
    @Upsert suspend fun save(value:CompanyPlan)
    @Query("SELECT * FROM MemberPlan") suspend fun memberPlans():List<MemberPlan>
    @Upsert suspend fun save(value:MemberPlan)
    @Query("SELECT * FROM AttachmentPlan") suspend fun attachmentPlans():List<AttachmentPlan>
    @Upsert suspend fun save(value:AttachmentPlan)
    @Query("SELECT * FROM StoragePlan") suspend fun storagePlans():List<StoragePlan>
    @Upsert suspend fun save(value:StoragePlan)
}

suspend fun PlanningDao.readAll()=Planning(projectPlans(),roomPlans(),boxPlans(),itemPlans(),taskPlans(),quotePlans(),expensePlans(),companyPlans(),memberPlans(),attachmentPlans(),storagePlans(),memberRooms(),loosePlans(),loosePlacements())
