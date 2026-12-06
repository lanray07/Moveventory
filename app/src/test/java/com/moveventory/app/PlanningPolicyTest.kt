package com.moveventory.app

import com.moveventory.app.data.*
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class PlanningPolicyTest {
    @Test fun localizedDateTimeAndSignedNumbersNormalizeWithoutChangingFreeText() {
        assertEquals(LocalDate.of(2027,1,16),LocalDate.parse(com.moveventory.app.domain.NumberInput.asciiDigits("٢٠٢٧-٠١-١٦")))
        assertEquals(LocalTime.of(13,30),LocalTime.parse(com.moveventory.app.domain.NumberInput.asciiDigits("١٣:٣٠")))
        assertEquals("-1000",com.moveventory.app.domain.NumberInput.canonical("\u061c−١٬٠٠٠",java.util.Locale.forLanguageTag("ar-EG")))
    }
    @Test fun indianGroupingAndLocalDigitsRemainNumeric() {
        val locale=java.util.Locale.forLanguageTag("hi-IN")
        assertEquals("1234567",com.moveventory.app.domain.NumberInput.canonical("१२,३४,५६७",locale))
        assertEquals("-1000",com.moveventory.app.domain.NumberInput.canonical("-१,०००",locale))
        assertEquals("123456.75",com.moveventory.app.domain.NumberInput.canonical("१,२३,४५६.७५",locale))
    }
    @Test fun quietWindowsHandleOvernightDaytimeDisabledAndBoundaries() {
        assertTrue(ReminderPolicy.quiet(LocalTime.of(22,0))); assertFalse(ReminderPolicy.quiet(LocalTime.of(8,0)))
        assertTrue(ReminderPolicy.quiet(LocalTime.of(14,0),LocalTime.NOON,LocalTime.of(16,0)))
        assertFalse(ReminderPolicy.quiet(LocalTime.of(16,0),LocalTime.NOON,LocalTime.of(16,0)))
        assertFalse(ReminderPolicy.quiet(LocalTime.MIDNIGHT,LocalTime.NOON,LocalTime.NOON))
    }
    @Test fun projectReminderDatesChangeWithMoveAndArchivedProjectsStaySilent() {
        val p=Project(name="Move",movingDate="2027-02-20"); val t=MovingTask(projectId=p.id,title="Unpack")
        val options=TaskOptions(t.id,reminder=true,relativeDays=-1)
        assertEquals(LocalDate.of(2027,2,21),ReminderPolicy.due(t,options,p))
        assertEquals(LocalDate.of(2027,3,2),ReminderPolicy.due(t,options,p.copy(movingDate="2027-03-01")))
        val s=Snapshot(projects=listOf(p),tasks=listOf(t),operations=Operations(taskOptions=listOf(options)),planning=Planning(projectPlans=listOf(ProjectPlan(p.id,reminder="ON"))))
        assertTrue(ReminderPolicy.candidates(s,LocalDate.of(2027,2,20)).any { it.first.startsWith("project:") })
        assertFalse(ReminderPolicy.candidates(s,LocalDate.of(2027,2,20)).any { it.first==t.id })
        assertTrue(ReminderPolicy.candidates(s.copy(projects=listOf(p.copy(archived=true))),LocalDate.of(2027,2,20)).isEmpty())
    }
    @Test fun expiryRemindersUseRecordedDatesAndOptInOnly() {
        val p=Project(name="Move"); val storage=StoragePlace(projectId=p.id,label="Unit",endDate="2027-02-20")
        val s=Snapshot(projects=listOf(p),operations=Operations(storage=listOf(storage)),planning=Planning(storagePlans=listOf(StoragePlan(storage.id,"ON"))))
        assertTrue(ReminderPolicy.candidates(s,LocalDate.of(2027,2,12)).isEmpty())
        assertEquals(listOf("storage:${storage.id}" to "2027-02-20"),ReminderPolicy.candidates(s,LocalDate.of(2027,2,13)))
        assertTrue(ReminderPolicy.candidates(s.copy(planning=Planning()),LocalDate.of(2027,2,20)).isEmpty())
    }
    @Test fun storageProjectionUsesExplicitCalendarMonthsAndKeepsCurrenciesSeparate() {
        val storage=StoragePlace(projectId="p",label="Unit",monthlyCost="125.00",currency="GBP",startDate="2027-01-31",endDate="2027-03-01")
        assertEquals("250.00",storageProjection(storage)!!.toPlainString())
        assertEquals("125.00",storageProjection(storage.copy(endDate="2027-01-31"))!!.toPlainString())
        assertNull(storageProjection(storage.copy(endDate=""))); assertNull(storageProjection(storage.copy(endDate="2027-01-01")))
    }
    @Test fun planningValidationRejectsInconsistentDatesUnitsAndForeignIds() {
        val p=Project(name="Move"); val box=Box(projectId=p.id,code="KIT-001",name="Kitchen"); val s=Snapshot(projects=listOf(p),boxes=listOf(box))
        PlanningRules.validate(s.copy(planning=Planning(boxPlans=listOf(BoxPlan(box.id,length="30.5",weight="1.25")))))
        assertTrue(runCatching { PlanningRules.validate(s.copy(planning=Planning(projectPlans=listOf(ProjectPlan(p.id,packingStart="2027-03-01",completionDate="2027-02-01"))))) }.isFailure)
        assertTrue(runCatching { PlanningRules.validate(s.copy(planning=Planning(boxPlans=listOf(BoxPlan(box.id,weight="-2"))))) }.isFailure)
        assertTrue(runCatching { PlanningRules.validate(s.copy(planning=Planning(boxPlans=listOf(BoxPlan(box.id,lengthUnit="yards"))))) }.isFailure)
        assertTrue(runCatching { PlanningRules.validate(s.copy(planning=Planning(boxPlans=listOf(BoxPlan(box.id,memberId="foreign"))))) }.isFailure)
    }
}
