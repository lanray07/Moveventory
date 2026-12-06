package com.moveventory.app

import com.moveventory.app.data.*
import java.time.*
import org.junit.Test
import org.junit.Assert.*

class ReminderPolicyTest {
    @Test fun movingDateOffsetsRecalculateAndInvalidDatesDoNotSchedule() {
        val task=MovingTask(projectId="p",title="Pack",dueDate="2026-12-10")
        val project=Project(id="p",name="Move",movingDate="2026-12-20")
        assertEquals(LocalDate.of(2026,12,17),ReminderPolicy.due(task,TaskOptions(task.id,relativeDays=3),project))
        assertEquals(LocalDate.of(2026,12,22),ReminderPolicy.due(task,TaskOptions(task.id,relativeDays=3),project.copy(movingDate="2026-12-25")))
        assertEquals(LocalDate.of(2026,12,10),ReminderPolicy.due(task,TaskOptions(task.id),project))
        assertNull(ReminderPolicy.due(task,TaskOptions(task.id,relativeDays=3),project.copy(movingDate="")))
    }
    @Test fun quietHoursCrossMidnight() {
        assertTrue(ReminderPolicy.quiet(LocalTime.of(22,0))); assertTrue(ReminderPolicy.quiet(LocalTime.of(7,59)))
        assertFalse(ReminderPolicy.quiet(LocalTime.of(8,0))); assertFalse(ReminderPolicy.quiet(LocalTime.of(21,59)))
    }
}
