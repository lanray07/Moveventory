package com.moveventory.app.data

import androidx.room.*
import com.moveventory.app.domain.BoxQr

@Entity(indices=[Index("projectId")],foreignKeys=[ForeignKey(entity=Project::class,parentColumns=["id"],childColumns=["projectId"],onDelete=ForeignKey.CASCADE)])
data class PropertyProfile(@PrimaryKey val id:String=BoxQr.newId(),val projectId:String,val label:String,val kind:String="DESTINATION",val address:String="")
@Entity(indices=[Index("projectId")],foreignKeys=[ForeignKey(entity=Project::class,parentColumns=["id"],childColumns=["projectId"],onDelete=ForeignKey.CASCADE)])
data class HouseholdMember(@PrimaryKey val id:String=BoxQr.newId(),val projectId:String,val name:String)
@Entity(indices=[Index("projectId")],foreignKeys=[ForeignKey(entity=Project::class,parentColumns=["id"],childColumns=["projectId"],onDelete=ForeignKey.CASCADE)])
data class StoragePlace(@PrimaryKey val id:String=BoxQr.newId(),val projectId:String,val label:String,val provider:String="",val unit:String="",val monthlyCost:String="0.00",val currency:String="GBP",val startDate:String="",val endDate:String="",val notes:String="",val archived:Boolean=false)
@Entity(indices=[Index("projectId")],foreignKeys=[ForeignKey(entity=Project::class,parentColumns=["id"],childColumns=["projectId"],onDelete=ForeignKey.CASCADE)])
data class Shipment(@PrimaryKey val id:String=BoxQr.newId(),val projectId:String,val label:String,val destination:String="",val departedAt:Long?=null,val arrivedAt:Long?=null)
@Entity(primaryKeys=["shipmentId","boxId"],indices=[Index("boxId")],foreignKeys=[ForeignKey(entity=Shipment::class,parentColumns=["id"],childColumns=["shipmentId"],onDelete=ForeignKey.CASCADE),ForeignKey(entity=Box::class,parentColumns=["id"],childColumns=["boxId"],onDelete=ForeignKey.CASCADE)])
data class ShipmentBox(val shipmentId:String,val boxId:String,val loadedAt:Long?=null,val deliveredAt:Long?=null)
@Entity(indices=[Index("projectId")],foreignKeys=[ForeignKey(entity=Project::class,parentColumns=["id"],childColumns=["projectId"],onDelete=ForeignKey.CASCADE)])
data class RemovalCompany(@PrimaryKey val id:String=BoxQr.newId(),val projectId:String,val name:String,val contact:String="",val phone:String="",val email:String="",val website:String="",val notes:String="")
@Entity(indices=[Index("quoteId")],foreignKeys=[ForeignKey(entity=Quote::class,parentColumns=["id"],childColumns=["quoteId"],onDelete=ForeignKey.CASCADE)])
data class QuotePayment(@PrimaryKey val id:String=BoxQr.newId(),val quoteId:String,val amount:String,val currency:String,val refund:Boolean=false,val recordedAt:Long=System.currentTimeMillis())
@Entity(indices=[Index("projectId"),Index("boxId")],foreignKeys=[ForeignKey(entity=Project::class,parentColumns=["id"],childColumns=["projectId"],onDelete=ForeignKey.CASCADE),ForeignKey(entity=Box::class,parentColumns=["id"],childColumns=["boxId"],onDelete=ForeignKey.CASCADE)])
data class Attachment(@PrimaryKey val id:String=BoxQr.newId(),val projectId:String,val boxId:String?=null,val name:String,val mime:String,val payload:String,val createdAt:Long=System.currentTimeMillis())
@Entity(indices=[Index("projectId")],foreignKeys=[ForeignKey(entity=Project::class,parentColumns=["id"],childColumns=["projectId"],onDelete=ForeignKey.CASCADE)])
data class LooseItem(@PrimaryKey val id:String=BoxQr.newId(),val projectId:String,val name:String,val quantity:Int=1,val destination:String="",val disposition:String="MOVE",val notes:String="")
@Entity(foreignKeys=[ForeignKey(entity=MovingTask::class,parentColumns=["id"],childColumns=["taskId"],onDelete=ForeignKey.CASCADE)])
data class TaskOptions(@PrimaryKey val taskId:String,val reminder:Boolean=false,val relativeDays:Int?=null,val memberId:String?=null,val notes:String="")
@Entity(foreignKeys=[ForeignKey(entity=Item::class,parentColumns=["id"],childColumns=["itemId"],onDelete=ForeignKey.CASCADE)])
data class ItemOptions(@PrimaryKey val itemId:String,val unpacked:Int=0,val fragile:Boolean=false,val priority:Boolean=false,val value:String="",val currency:String="GBP",val condition:String="")

data class Operations(val properties:List<PropertyProfile> = emptyList(),val members:List<HouseholdMember> = emptyList(),val storage:List<StoragePlace> = emptyList(),val shipments:List<Shipment> = emptyList(),val shipmentBoxes:List<ShipmentBox> = emptyList(),val companies:List<RemovalCompany> = emptyList(),val payments:List<QuotePayment> = emptyList(),val attachments:List<Attachment> = emptyList(),val loose:List<LooseItem> = emptyList(),val taskOptions:List<TaskOptions> = emptyList(),val itemOptions:List<ItemOptions> = emptyList(),val attachmentsEncrypted:Boolean=true)

@Dao interface OperationsDao {
    @RawQuery(observedEntities=[PropertyProfile::class,HouseholdMember::class,StoragePlace::class,Shipment::class,ShipmentBox::class,RemovalCompany::class,QuotePayment::class,Attachment::class,LooseItem::class,TaskOptions::class,ItemOptions::class])
    fun watch(query:androidx.sqlite.db.SupportSQLiteQuery):kotlinx.coroutines.flow.Flow<Int>
    @Query("SELECT * FROM PropertyProfile") suspend fun properties():List<PropertyProfile>
    @Query("SELECT * FROM HouseholdMember") suspend fun members():List<HouseholdMember>
    @Query("SELECT * FROM StoragePlace") suspend fun storage():List<StoragePlace>
    @Query("SELECT * FROM Shipment") suspend fun shipments():List<Shipment>
    @Query("SELECT * FROM ShipmentBox") suspend fun shipmentBoxes():List<ShipmentBox>
    @Query("SELECT * FROM RemovalCompany") suspend fun companies():List<RemovalCompany>
    @Query("SELECT * FROM QuotePayment") suspend fun payments():List<QuotePayment>
    @Query("SELECT * FROM Attachment") suspend fun attachments():List<Attachment>
    @Query("SELECT * FROM LooseItem") suspend fun loose():List<LooseItem>
    @Query("SELECT * FROM TaskOptions") suspend fun taskOptions():List<TaskOptions>
    @Query("SELECT * FROM ItemOptions") suspend fun itemOptions():List<ItemOptions>
    @Upsert suspend fun property(value:PropertyProfile)
    @Upsert suspend fun member(value:HouseholdMember)
    @Upsert suspend fun storage(value:StoragePlace)
    @Upsert suspend fun shipment(value:Shipment)
    @Upsert suspend fun assignment(value:ShipmentBox)
    @Upsert suspend fun company(value:RemovalCompany)
    @Insert suspend fun payment(value:QuotePayment)
    @Upsert suspend fun attachment(value:Attachment)
    @Upsert suspend fun loose(value:LooseItem)
    @Upsert suspend fun taskOption(value:TaskOptions)
    @Upsert suspend fun itemOption(value:ItemOptions)
    @Delete suspend fun deleteAttachment(value:Attachment)
    @Delete suspend fun deleteLoose(value:LooseItem)
    @Delete suspend fun deleteCompany(value:RemovalCompany)
    @Delete suspend fun deleteMember(value:HouseholdMember)
    @Delete suspend fun deleteProperty(value:PropertyProfile)
}
