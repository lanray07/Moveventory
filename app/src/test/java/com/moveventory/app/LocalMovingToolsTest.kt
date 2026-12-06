package com.moveventory.app

import com.moveventory.app.data.*
import org.junit.Assert.*
import org.junit.Test

class LocalMovingToolsTest {
    @Test fun storageReportsIncludeLooseItemsAndRespectPrivateFieldDefaults() {
        val p=Project(name="Move");val place=StoragePlace(projectId=p.id,label="Unit A");val loose=LooseItem(projectId=p.id,name="Chair",notes="PRIVATE_NOTES")
        val s=Snapshot(projects=listOf(p),operations=Operations(storage=listOf(place),loose=listOf(loose)),planning=Planning(loosePlans=listOf(LoosePlan(loose.id,value="999",condition="PRIVATE_CONDITION")),loosePlacements=listOf(LoosePlacement(loose.id,place.id))))
        val copy=com.moveventory.app.reports.ReportCopy("Storage","Recorded",mapOf("notes" to "Notes","value" to "Value","condition" to "Condition"),emptyMap(),java.util.Locale.UK)
        fun text(privacy:com.moveventory.app.reports.ReportPrivacy)=com.moveventory.app.reports.MovingReports.text(com.moveventory.app.reports.MovingReports.create(s,p,com.moveventory.app.reports.ReportKind.STORAGE,privacy,copy))
        val privateText=text(com.moveventory.app.reports.ReportPrivacy());assertTrue(privateText.contains("Chair"));assertTrue(privateText.contains("Unit A"));assertFalse(privateText.contains("PRIVATE_"));assertFalse(privateText.contains("999"))
        val detailed=text(com.moveventory.app.reports.ReportPrivacy(notes=true,values=true));assertTrue(detailed.contains("PRIVATE_NOTES"));assertTrue(detailed.contains("PRIVATE_CONDITION"));assertTrue(detailed.contains("999"))
    }
    @Test fun aCompletedStatusDoesNotHideOutstandingItemQuantities() {
        val p=Project(name="Move");val room=RoomRecord(projectId=p.id,name="Kitchen")
        val box=Box(projectId=p.id,code="KIT-001",name="Legacy box",destination=room.name,status="UNPACKED")
        val s=Snapshot(projects=listOf(p),rooms=listOf(room),boxes=listOf(box),items=listOf(Item(boxId=box.id,name="Mugs",quantity=4)))
        val overview=unpackingOverview(s,p.id)
        assertEquals(4L,overview.remaining);assertEquals(1,overview.awaiting);assertEquals(0,overview.completedRooms);assertEquals(listOf(box.id),overview.ordered.map { it.id })
    }
    @Test fun longSpeechRetainsTextAndNeverSplitsSurrogatePairs() {
        val text=("Moving task 😀. ").repeat(800); val parts=speechChunks(text,127)
        assertEquals(text,parts.joinToString("")); assertTrue(parts.all { it.length<=127 && !Character.isHighSurrogate(it.last()) && !Character.isLowSurrogate(it.first()) })
        assertTrue(speechChunks("",10).isEmpty()); assertEquals(listOf("Move"),speechChunks("Move",10))
    }
    @Test fun unpackingSummaryDistinguishesPartialFromCompleteAndScopesProjects() {
        val p=Project(name="Move"); val room=RoomRecord(projectId=p.id,name="Kitchen")
        val b=Box(projectId=p.id,code="KIT-001",name="Cups",destination=room.name,status="UNPACKING")
        val i=Item(boxId=b.id,name="Mugs",quantity=4)
        val s=Snapshot(projects=listOf(p),rooms=listOf(room),boxes=listOf(b,b.copy(id="foreign",projectId="other")),items=listOf(i),operations=Operations(itemOptions=listOf(ItemOptions(i.id,unpacked=1))))
        val summary=unpackingOverview(s,p.id); assertEquals(1,summary.delivered); assertEquals(1,summary.awaiting); assertEquals(1,summary.partial); assertEquals(3L,summary.remaining); assertEquals(0,summary.completedRooms)
        val done=unpackingOverview(s.copy(boxes=listOf(b.copy(status="UNPACKED")),operations=Operations(itemOptions=listOf(ItemOptions(i.id,unpacked=4)))),p.id)
        assertEquals(0,done.awaiting); assertEquals(0,done.partial); assertEquals(0L,done.remaining); assertEquals(1,done.completedRooms)
    }
    @Test fun unpackingOrderUsesOnlyRecordedPriorityAndDelivery() {
        val p=Project(name="Move"); val standard=Box(projectId=p.id,code="BOX-001",name="General",status="DELIVERED")
        val priority=standard.copy(id="priority",code="BOX-002"); val undelivered=standard.copy(id="packed",code="BOX-003",status="PACKED",openFirst=true)
        val s=Snapshot(projects=listOf(p),boxes=listOf(standard,priority,undelivered),planning=Planning(boxPlans=listOf(BoxPlan(priority.id,priority="ESSENTIAL"))))
        assertEquals(listOf(priority.id,standard.id),unpackingOverview(s,p.id).ordered.map { it.id })
    }
    @Test fun duplicatesArePossibleMatchesAcrossBoxesAndNeverCombineQuantities() {
        val p=Project(name="Move"); val b=Box(projectId=p.id,code="BOX-001",name="First"); val c=b.copy(id="second",code="BOX-002")
        val a=Item(boxId=b.id,name="Cafetera Élite",quantity=2); val other=Item(boxId=c.id,name="cafetera elite",quantity=1)
        val s=Snapshot(projects=listOf(p),boxes=listOf(b,c,c.copy(id="foreign",projectId="other")),items=listOf(a,other,other.copy(id="foreign-item",boxId="foreign")))
        assertEquals(listOf(setOf(a.id,other.id)),possibleDuplicates(s,p.id).map { group->group.map { it.id }.toSet() }); assertEquals(2,a.quantity)
    }
    @Test fun emptyRoomsAreNotInventedAsCompletedAndLegacyMemberRoomsRemainReadable() {
        val p=Project(name="Move"); val r=RoomRecord(projectId=p.id,name="Room"); val m=HouseholdMember(projectId=p.id,name="Alex")
        val s=Snapshot(projects=listOf(p),rooms=listOf(r),operations=Operations(members=listOf(m)),planning=Planning(memberPlans=listOf(MemberPlan(m.id,roomId=r.id))))
        assertEquals(0,unpackingOverview(s,p.id).completedRooms); assertEquals(setOf(r.id),assignedRoomIds(s,m.id))
    }
}
