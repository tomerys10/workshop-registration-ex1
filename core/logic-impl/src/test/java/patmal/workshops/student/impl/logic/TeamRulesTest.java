package patmal.workshops.student.impl.logic;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.BeanCreationException;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import patmal.workshops.api.logic.WorkshopSystem;
import patmal.workshops.api.model.Instructor;
import patmal.workshops.api.model.Team;
import patmal.workshops.api.model.Workshop;
import patmal.workshops.student.impl.WorkshopConfig;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The rules that createTeam checks with the settings of the system: the size
 * of a team, the students of one instructor, and a workshop that needs an
 * instructor. This module has no settings file, so the tests also show that
 * the logic works with the defaults alone. A rejected team changes nothing
 * and uses no id.
 */
class TeamRulesTest {

    private AnnotationConfigApplicationContext context;
    private WorkshopSystem system;
    private Instructor dana;
    private Workshop java;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigApplicationContext(WorkshopConfig.class);
        system = context.getBean(WorkshopSystem.class);
        dana = system.createInstructor("i1", "Dana", "dana@univ.edu");
        java = system.createWorkshop("Java", "basics");
        system.associateWorkshopWithInstructor(dana, java);
    }

    @AfterEach
    void tearDown() {
        context.close();
    }

    @Test
    void teamAboveTheMaximumIsRejectedAndNothingChanges() {
        createStudents(system, 4);

        assertThrows(IllegalArgumentException.class,
                () -> system.createTeam("Alpha", java, List.of("s1", "s2", "s3", "s4")));

        assertTrue(system.getTeams().isEmpty());
        assertEquals(4, system.getFreeStudents().size());

        // the rejected call did not use up a team id
        Team team = system.createTeam("Alpha", java, List.of("s1", "s2", "s3"));
        assertEquals(1, team.getId());
    }

    @Test
    void emptyTeamIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> system.createTeam("Alpha", java, List.of()));

        assertTrue(system.getTeams().isEmpty());
    }

    @Test
    void teamsAtTheMinimumAndAtTheMaximumAreAccepted() {
        createStudents(system, 4);

        Team three = system.createTeam("Alpha", java, List.of("s1", "s2", "s3"));
        Team one = system.createTeam("Beta", java, List.of("s4"));

        assertEquals(3, three.getStudents().size());
        assertEquals(1, one.getStudents().size());
    }

    @Test
    void instructorLimitCountsStudentsOverAllOfTheirWorkshops() {
        Workshop spring = system.createWorkshop("Spring", "advanced");
        system.associateWorkshopWithInstructor(dana, spring);
        createStudents(system, 6);

        // five students of the same instructor, in two workshops
        system.createTeam("Alpha", java, List.of("s1", "s2", "s3"));
        system.createTeam("Beta", spring, List.of("s4", "s5"));
        assertEquals(5, system.getStudentsOfInstructor("i1").size());

        // the sixth is rejected in either workshop, and nothing changes
        assertThrows(IllegalArgumentException.class,
                () -> system.createTeam("Gamma", java, List.of("s6")));
        assertThrows(IllegalArgumentException.class,
                () -> system.createTeam("Gamma", spring, List.of("s6")));
        assertEquals(2, system.getTeams().size());
        assertEquals(5, system.getStudentsOfInstructor("i1").size());
        assertEquals(1, system.getFreeStudents().size());

        // another instructor is not affected, and the id continues from the last team
        Instructor noa = system.createInstructor("i2", "Noa", "noa@univ.edu");
        Workshop maven = system.createWorkshop("Maven", "builds");
        system.associateWorkshopWithInstructor(noa, maven);
        Team gamma = system.createTeam("Gamma", maven, List.of("s6"));
        assertEquals(3, gamma.getId());
    }

    @Test
    void workshopWithoutAnInstructorIsRejectedUntilItGetsOne() {
        Workshop spring = system.createWorkshop("Spring", "advanced");
        createStudents(system, 1);

        assertThrows(IllegalArgumentException.class,
                () -> system.createTeam("Alpha", spring, List.of("s1")));
        assertTrue(system.getTeams().isEmpty());
        assertEquals(1, system.getFreeStudents().size());

        system.associateWorkshopWithInstructor(dana, spring);
        Team team = system.createTeam("Alpha", spring, List.of("s1"));
        assertEquals(1, team.getId());
    }

    @Test
    void theLimitsComeFromTheSettingsAndNotFromTheCode() {
        try (AnnotationConfigApplicationContext other = contextWith(Map.of("team.max-students", "2"))) {
            other.refresh();
            WorkshopSystem strict = other.getBean(WorkshopSystem.class);
            Instructor noa = strict.createInstructor("i1", "Noa", "noa@univ.edu");
            Workshop maven = strict.createWorkshop("Maven", "builds");
            strict.associateWorkshopWithInstructor(noa, maven);
            createStudents(strict, 3);

            assertThrows(IllegalArgumentException.class,
                    () -> strict.createTeam("Alpha", maven, List.of("s1", "s2", "s3")));
            assertEquals(2, strict.createTeam("Alpha", maven, List.of("s1", "s2")).getStudents().size());
        }
    }

    @Test
    void settingsThatDoNotMakeSenseStopTheContainer() {
        // a minimum that is larger than the maximum
        try (AnnotationConfigApplicationContext broken = contextWith(
                Map.of("team.min-students", "4", "team.max-students", "3"))) {
            assertThrows(BeanCreationException.class, broken::refresh);
        }
        try (AnnotationConfigApplicationContext broken = contextWith(Map.of("team.min-students", "0"))) {
            assertThrows(BeanCreationException.class, broken::refresh);
        }
    }

    /**
     * A container that is not started yet, in which the given settings take
     * precedence over the defaults.
     */
    private static AnnotationConfigApplicationContext contextWith(Map<String, Object> settings) {
        AnnotationConfigApplicationContext other = new AnnotationConfigApplicationContext();
        other.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test", settings));
        other.register(WorkshopConfig.class);
        return other;
    }

    private static void createStudents(WorkshopSystem target, int count) {
        for (int i = 1; i <= count; i++) {
            target.createStudent("s" + i, "Student " + i, "student" + i + "@students.edu");
        }
    }
}
