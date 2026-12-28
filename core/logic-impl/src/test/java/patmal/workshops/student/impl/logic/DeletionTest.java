package patmal.workshops.student.impl.logic;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import patmal.workshops.api.logic.WorkshopSystem;
import patmal.workshops.api.model.Instructor;
import patmal.workshops.api.model.Student;
import patmal.workshops.api.model.Team;
import patmal.workshops.api.model.Workshop;
import patmal.workshops.student.impl.WorkshopConfig;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Deleting a team and deleting a workshop, with everything that changes
 * together with them. Every test gets a Spring container of its own, with
 * one instructor that teaches two workshops, and six free students.
 */
class DeletionTest {

    private AnnotationConfigApplicationContext context;
    private WorkshopSystem system;
    private Instructor dana;
    private Workshop java;
    private Workshop spring;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigApplicationContext(WorkshopConfig.class);
        system = context.getBean(WorkshopSystem.class);
        dana = system.createInstructor("i1", "Dana", "dana@univ.edu");
        java = system.createWorkshop("Java", "basics");
        spring = system.createWorkshop("Spring", "advanced");
        system.associateWorkshopWithInstructor(dana, java);
        system.associateWorkshopWithInstructor(dana, spring);
        for (int i = 1; i <= 6; i++) {
            system.createStudent("s" + i, "Student " + i, "student" + i + "@students.edu");
        }
    }

    @AfterEach
    void tearDown() {
        context.close();
    }

    // ---- deleting a team ------------------------------------------------------------------------------------

    @Test
    void deletingATeamFreesItsStudentsAndKeepsEverythingElse() {
        Team alpha = system.createTeam("Alpha", java, List.of("s1", "s2"));
        Team beta = system.createTeam("Beta", java, List.of("s3"));

        system.deleteTeam(alpha.getId());

        // the team is gone, and the other team is not touched
        assertNull(system.getTeam(alpha.getId()));
        assertEquals(List.of(beta), system.getTeams());
        assertEquals(List.of("s3"), idsOf(system.getStudentsOfWorkshop(java.getId())));

        // its students are still in the system, and they are free
        assertEquals(6, system.getStudents().size());
        Student s1 = system.getStudent("s1");
        assertNull(s1.getTeamName());
        assertNull(s1.getInstructor());
        assertTrue(s1.getTeamMates().isEmpty());
        assertEquals(List.of("s1", "s2", "s4", "s5", "s6"), idsOf(system.getFreeStudents()));

        // the workshop and its instructor stay as they were
        assertSame(java, system.getWorkshop(java.getId()));
        assertSame(dana, java.getInstructor());
        assertEquals(List.of(java, spring), dana.getWorkshops());
    }

    @Test
    void deletingATeamGivesTheInstructorRoomAgain() {
        system.createTeam("Alpha", java, List.of("s1", "s2", "s3"));
        Team beta = system.createTeam("Beta", spring, List.of("s4", "s5"));

        // the instructor is full: five students over the two workshops
        assertThrows(IllegalArgumentException.class,
                () -> system.createTeam("Gamma", java, List.of("s6")));

        system.deleteTeam(beta.getId());
        assertEquals(3, system.getStudentsOfInstructor("i1").size());

        // two places are free again, and the students of the deleted team may use them
        system.createTeam("Gamma", java, List.of("s6", "s4"));
        assertEquals(5, system.getStudentsOfInstructor("i1").size());
        assertThrows(IllegalArgumentException.class,
                () -> system.createTeam("Delta", spring, List.of("s5")));
    }

    @Test
    void theIdOfADeletedTeamIsNotUsedAgain() {
        Team alpha = system.createTeam("Alpha", java, List.of("s1"));
        Team beta = system.createTeam("Beta", java, List.of("s2"));
        assertEquals(2, beta.getId());

        // also when the team with the highest id is the one that is deleted
        system.deleteTeam(beta.getId());
        system.deleteTeam(alpha.getId());

        Team gamma = system.createTeam("Gamma", java, List.of("s1"));
        assertEquals(3, gamma.getId());
        assertNull(system.getTeam(1));
        assertNull(system.getTeam(2));
    }

    @Test
    void deletingATeamThatDoesNotExistIsRejectedAndNothingChanges() {
        Team alpha = system.createTeam("Alpha", java, List.of("s1", "s2"));

        assertThrows(IllegalArgumentException.class, () -> system.deleteTeam(99));
        assertThrows(IllegalArgumentException.class, () -> system.deleteTeam(null));

        assertEquals(List.of(alpha), system.getTeams());
        assertEquals("Alpha", system.getStudent("s1").getTeamName());

        // a team can be deleted only once
        system.deleteTeam(alpha.getId());
        assertThrows(IllegalArgumentException.class, () -> system.deleteTeam(alpha.getId()));
    }

    // ---- deleting a workshop --------------------------------------------------------------------------------

    @Test
    void deletingAWorkshopDeletesItsTeamsAndFreesTheirStudents() {
        Team alpha = system.createTeam("Alpha", java, List.of("s1", "s2"));
        Team beta = system.createTeam("Beta", java, List.of("s3"));
        Team gamma = system.createTeam("Gamma", spring, List.of("s4"));

        system.deleteWorkshop(java.getId());

        assertNull(system.getWorkshop(java.getId()));
        assertEquals(List.of(spring), system.getWorkshops());

        // both of its teams are gone, and the team of the other workshop stays
        assertNull(system.getTeam(alpha.getId()));
        assertNull(system.getTeam(beta.getId()));
        assertEquals(List.of(gamma), system.getTeams());
        assertTrue(system.getStudentsOfWorkshop(java.getId()).isEmpty());

        // the students are not deleted: they are free, and s4 is still in its team
        assertEquals(6, system.getStudents().size());
        assertEquals(List.of("s1", "s2", "s3", "s5", "s6"), idsOf(system.getFreeStudents()));
        assertNull(system.getStudent("s1").getInstructor());
        assertEquals("Gamma", system.getStudent("s4").getTeamName());
        assertEquals(List.of("s4"), idsOf(system.getStudentsOfInstructor("i1")));
    }

    @Test
    void deletingAWorkshopTakesItFromItsInstructorWhoStays() {
        system.deleteWorkshop(java.getId());

        assertSame(dana, system.getInstructor("i1"));
        assertEquals(List.of(spring), dana.getWorkshops());
        assertSame(dana, spring.getInstructor());
    }

    @Test
    void deletingAWorkshopTakesItFromThePreferencesOfEveryStudent() {
        system.updateStudentPreferences("s1", List.of(java.getId(), spring.getId()));
        system.updateStudentPreferences("s2", List.of(java.getId()));
        system.updateStudentPreferences("s3", List.of(spring.getId()));

        system.deleteWorkshop(java.getId());

        assertEquals(List.of(spring.getId()), system.getStudent("s1").getPreferredWorkshopIds());
        assertTrue(system.getStudent("s2").getPreferredWorkshopIds().isEmpty());
        assertEquals(List.of(spring.getId()), system.getStudent("s3").getPreferredWorkshopIds());
        assertTrue(system.getStudentsInterestedInWorkshop(java.getId()).isEmpty());
        assertEquals(List.of("s1", "s3"), idsOf(system.getStudentsInterestedInWorkshop(spring.getId())));

        // the deleted workshop cannot be preferred any more
        assertThrows(IllegalArgumentException.class,
                () -> system.updateStudentPreferences("s2", List.of(java.getId())));
    }

    @Test
    void aWorkshopWithoutAnInstructorAndWithoutTeamsCanBeDeleted() {
        Workshop maven = system.createWorkshop("Maven", "builds");

        system.deleteWorkshop(maven.getId());

        assertNull(system.getWorkshop(maven.getId()));
        assertEquals(List.of(java, spring), system.getWorkshops());
        assertEquals(List.of(java, spring), dana.getWorkshops());
    }

    @Test
    void theIdOfADeletedWorkshopIsNotUsedAgain() {
        // also when the workshop with the highest id is the one that is deleted
        system.deleteWorkshop(spring.getId());
        system.deleteWorkshop(java.getId());

        Workshop maven = system.createWorkshop("Maven", "builds");

        assertEquals(3, maven.getId());
        assertNull(system.getWorkshop(1));
        assertNull(system.getWorkshop(2));
    }

    @Test
    void deletingAWorkshopThatDoesNotExistIsRejectedAndNothingChanges() {
        Team alpha = system.createTeam("Alpha", java, List.of("s1"));

        assertThrows(IllegalArgumentException.class, () -> system.deleteWorkshop(99));
        assertThrows(IllegalArgumentException.class, () -> system.deleteWorkshop(null));

        assertEquals(List.of(java, spring), system.getWorkshops());
        assertEquals(List.of(alpha), system.getTeams());

        // a workshop can be deleted only once
        system.deleteWorkshop(java.getId());
        assertThrows(IllegalArgumentException.class, () -> system.deleteWorkshop(java.getId()));
    }

    @Test
    void aDeletedWorkshopCannotBeUsedAnyMore() {
        Instructor noa = system.createInstructor("i2", "Noa", "noa@univ.edu");
        system.deleteWorkshop(java.getId());

        // the caller still holds the object, but the system does not know it any more
        assertThrows(IllegalArgumentException.class,
                () -> system.createTeam("Alpha", java, List.of("s1")));
        assertThrows(IllegalArgumentException.class,
                () -> system.associateWorkshopWithInstructor(noa, java));

        assertTrue(system.getTeams().isEmpty());
        assertEquals(6, system.getFreeStudents().size());
        assertTrue(noa.getWorkshops().isEmpty());
        assertEquals(List.of(spring), dana.getWorkshops());
    }

    private static List<String> idsOf(List<Student> students) {
        List<String> ids = new ArrayList<>();
        for (Student student : students) {
            ids.add(student.getId());
        }
        return ids;
    }
}
