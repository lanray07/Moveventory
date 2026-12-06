package com.moveventory.app

import com.moveventory.app.data.*
import com.moveventory.app.domain.SearchText
import androidx.room.withTransaction

data class UnpackingOverview(val delivered:Int,val awaiting:Int,val partial:Int,val completedRooms:Int,val remaining:Long,val ordered:List<Box>)

fun unpackingOverview(s:Snapshot,projectId:String):UnpackingOverview {
    val boxes=s.boxes.filter { it.projectId==projectId && it.status!="ARCHIVED" }
    val contents=s.items.groupBy { it.boxId }; val options=s.operations.itemOptions.associateBy { it.itemId }
    fun remaining(box:Box)=contents[box.id].orEmpty().sumOf { (it.quantity.toLong()-(options[it.id]?.unpacked ?: 0)).coerceAtLeast(0) }
    fun priority(box:Box):Int { val value=s.planning.boxPlans.find { it.boxId==box.id }?.priority ?: "STANDARD"
        return if(box.openFirst) 0 else com.moveventory.app.data.PlanningRules.priorities.indexOf(value).takeIf { it>=0 } ?: 4 }
    fun pending(box:Box)=box.status!="UNPACKED" || remaining(box)>0
    val delivered=boxes.filter { it.status in listOf("DELIVERED","UNPACKING","UNPACKED") }
    return UnpackingOverview(delivered.size,delivered.count { pending(it) },boxes.count { b->val total=contents[b.id].orEmpty().sumOf { it.quantity.toLong() }; remaining(b) in 1 until total },
        s.rooms.count { room->room.projectId==projectId && boxes.any { it.destination==room.name } && boxes.filter { it.destination==room.name }.all { !pending(it) } },
        boxes.sumOf { remaining(it) },delivered.filter { pending(it) }.sortedWith(compareBy<Box> { priority(it) }.thenBy { it.code }))
}

fun possibleDuplicates(s:Snapshot,projectId:String):List<List<Item>> {
    val ids=s.boxes.filter { it.projectId==projectId && it.status!="ARCHIVED" }.map { it.id }.toSet()
    return s.items.filter { it.boxId in ids }.groupBy { SearchText.normalize(it.name) }.filter { it.key.isNotBlank() && it.value.size>1 }.toSortedMap().values.toList()
}

fun suggestedRoomOrder(s:Snapshot,projectId:String):List<RoomRecord> {
    val boxes=s.boxes.filter { it.projectId==projectId && it.status !in listOf("ARCHIVED","UNPACKED") }
    val priorities=s.planning.boxPlans.filter { it.priority in listOf("OPEN_FIRST","ESSENTIAL","SAME_DAY") }.map { it.boxId }.toSet()
    return s.rooms.filter { it.projectId==projectId && boxes.any { b->b.destination==it.name || b.sourceRoom==it.name } }
        .sortedWith(compareByDescending<RoomRecord> { room->boxes.count { (it.destination==room.name || it.sourceRoom==room.name) && (it.openFirst || it.id in priorities) } }.thenBy { it.name })
}

suspend fun InventoryRepository.addReviewedSupplyTasks(projectId:String,titles:List<String>)=database.withTransaction {
    require(dao.allProjects().any { it.id==projectId }); require(titles.size in 1..20 && titles.all { it.isNotBlank() && it.length<=160 })
    val existing=dao.allTasks().filter { it.projectId==projectId }.map { SearchText.normalize(it.title) }.toMutableSet()
    titles.map { it.trim() }.forEach { if(existing.add(SearchText.normalize(it))) dao.task(MovingTask(projectId=projectId,title=it)) }
}
