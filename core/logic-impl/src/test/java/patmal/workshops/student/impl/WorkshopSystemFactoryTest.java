package patmal.workshops.student.impl;

import org.junit.jupiter.api.Test;
import patmal.workshops.api.logic.WorkshopSystem;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The bridge must hand out a new, empty and independent system on every call.
 */
class WorkshopSystemFactoryTest {

    @Test
    void everyCallReturnsANewEmptySystem() {
        WorkshopSystem first = WorkshopSystemFactory.create();
        WorkshopSystem second = WorkshopSystemFactory.create();

        assertNotSame(first, second);
        assertTrue(first.getStudents().isEmpty());
        assertTrue(second.getStudents().isEmpty());
    }

    @Test
    void twoSystemsDoNotSeeEachOthersData() {
        WorkshopSystem first = WorkshopSystemFactory.create();
        WorkshopSystem second = WorkshopSystemFactory.create();

        first.createStudent("s1", "Alice", "alice@students.edu");
        first.createWorkshop("Java", "basics");

        assertEquals(1, first.getStudents().size());
        assertTrue(second.getStudents().isEmpty());
        assertTrue(second.getWorkshops().isEmpty());

        // ids are handed out per system: the second one starts from 1 as well
        assertEquals(1, second.createWorkshop("Spring", "advanced").getId());
    }
}
