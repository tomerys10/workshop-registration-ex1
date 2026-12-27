package patmal.workshops.student.impl.logic;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import patmal.workshops.api.logic.WorkshopSystem;
import patmal.workshops.api.model.Instructor;
import patmal.workshops.api.model.Student;
import patmal.workshops.api.model.Workshop;
import patmal.workshops.student.impl.WorkshopConfig;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The workshop preferences of the students, seen from both sides: the
 * student lists the workshops, and the workshop lists the students. Every
 * test gets a Spring container of its own, with two workshops and three
 * students.
 */
class StudentPreferencesTest {

    private AnnotationConfigApplicationContext context;
    private WorkshopSystem system;
    private Workshop java;
    private Workshop spring;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigApplicationContext(WorkshopConfig.class);
        system = context.getBean(WorkshopSystem.class);
        java = system.createWorkshop("Java", "basics");
        spring = system.createWorkshop("Spring", "advanced");
        system.createStudent("s1", "Alice", "alice@students.edu");
        system.createStudent("s2", "Bob", "bob@students.edu");
        system.createStudent("s3", "Carol", "carol@students.edu");
    }

    @AfterEach
    void tearDown() {
        context.close();
    }

    @Test
    void aNewStudentHasNoPreferencesAndAWorkshopHasNoInterestedStudents() {
        assertTrue(system.getStudent("s1").getPreferredWorkshopIds().isEmpty());
        assertTrue(system.getStudentsInterestedInWorkshop(java.getId()).isEmpty());
    }

    @Test
    void preferencesAreStoredAndTheStudentIsReturned() {
        Student returned = system.updateStudentPreferences("s1", List.of(java.getId(), spring.getId()));

        assertSame(system.getStudent("s1"), returned);
        assertEquals(Set.of(java.getId(), spring.getId()), new HashSet<>(returned.getPreferredWorkshopIds()));
    }

    @Test
    void theRelationIsVisibleFromTheWorkshop() {
        system.updateStudentPreferences("s1", List.of(java.getId(), spring.getId()));
        system.updateStudentPreferences("s3", List.of(java.getId()));

        assertEquals(List.of("s1", "s3"), idsOf(system.getStudentsInterestedInWorkshop(java.getId())));
        assertEquals(List.of("s1"), idsOf(system.getStudentsInterestedInWorkshop(spring.getId())));
    }

    @Test
    void anUpdateReplacesThePreferencesAndAnEmptyListClearsThem() {
        system.updateStudentPreferences("s1", List.of(java.getId()));

        system.updateStudentPreferences("s1", List.of(spring.getId()));
        assertEquals(List.of(spring.getId()), system.getStudent("s1").getPreferredWorkshopIds());
        assertTrue(system.getStudentsInterestedInWorkshop(java.getId()).isEmpty());

        system.updateStudentPreferences("s1", List.of());
        assertTrue(system.getStudent("s1").getPreferredWorkshopIds().isEmpty());
        assertTrue(system.getStudentsInterestedInWorkshop(spring.getId()).isEmpty());
    }

    @Test
    void theSameWorkshopTwiceIsRejectedAndNothingChanges() {
        system.updateStudentPreferences("s1", List.of(java.getId()));

        assertThrows(IllegalArgumentException.class,
                () -> system.updateStudentPreferences("s1", List.of(spring.getId(), spring.getId())));

        assertEquals(List.of(java.getId()), system.getStudent("s1").getPreferredWorkshopIds());
    }

    @Test
    void anUnknownWorkshopRejectsTheWholeRequestAndNothingChanges() {
        system.updateStudentPreferences("s1", List.of(java.getId()));

        assertThrows(IllegalArgumentException.class,
                () -> system.updateStudentPreferences("s1", List.of(spring.getId(), 99)));

        assertEquals(List.of(java.getId()), system.getStudent("s1").getPreferredWorkshopIds());
        assertTrue(system.getStudentsInterestedInWorkshop(spring.getId()).isEmpty());
    }

    @Test
    void anUnknownStudentAndAMissingListAreRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> system.updateStudentPreferences("s99", List.of(java.getId())));
        assertThrows(IllegalArgumentException.class,
                () -> system.updateStudentPreferences("s1", null));

        assertTrue(system.getStudentsInterestedInWorkshop(java.getId()).isEmpty());
    }

    @Test
    void preferencesAreNotEnforcedAndCanChangeWhileTheStudentIsInATeam() {
        Instructor dana = system.createInstructor("i1", "Dana", "dana@univ.edu");
        system.associateWorkshopWithInstructor(dana, java);
        system.associateWorkshopWithInstructor(dana, spring);
        system.updateStudentPreferences("s1", List.of(spring.getId()));

        // s1 prefers Spring, and still joins a team of Java
        system.createTeam("Alpha", java, List.of("s1"));
        assertEquals("Alpha", system.getStudent("s1").getTeamName());
        assertEquals(List.of(spring.getId()), system.getStudent("s1").getPreferredWorkshopIds());

        // a member of a team may still change the preferences
        system.updateStudentPreferences("s1", List.of(java.getId(), spring.getId()));
        assertEquals(List.of("s1"), idsOf(system.getStudentsInterestedInWorkshop(java.getId())));
        assertEquals("Alpha", system.getStudent("s1").getTeamName());
    }

    @Test
    void aWorkshopThatDoesNotExistHasNoInterestedStudents() {
        system.updateStudentPreferences("s1", List.of(java.getId()));

        assertTrue(system.getStudentsInterestedInWorkshop(99).isEmpty());
    }

    private static List<String> idsOf(List<Student> students) {
        List<String> ids = new ArrayList<>();
        for (Student student : students) {
            ids.add(student.getId());
        }
        return ids;
    }
}
