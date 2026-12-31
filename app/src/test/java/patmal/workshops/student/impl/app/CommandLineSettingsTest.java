package patmal.workshops.student.impl.app;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import patmal.workshops.api.logic.WorkshopSystem;
import patmal.workshops.api.model.Instructor;
import patmal.workshops.api.model.Workshop;
import patmal.workshops.student.impl.exception.BusinessRuleException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;

/**
 * The server is started as with --team.max-students=2 on the command line.
 * The value of the command line beats the one of application.properties, and
 * the settings that were not given keep the values of the file.
 */
@SpringBootTest(args = "--team.max-students=2")
class CommandLineSettingsTest {

    @Autowired
    private Environment environment;

    @Autowired
    private WorkshopSystem system;

    @Test
    void aValueOnTheCommandLineBeatsTheFile() {
        assertEquals("2", environment.getProperty("team.max-students"));
        assertEquals("1", environment.getProperty("team.min-students"));
        assertEquals("5", environment.getProperty("instructor.max-students"));
    }

    @Test
    void theRulesWorkWithTheValueOfTheCommandLine() {
        Instructor dana = system.createInstructor("i1", "Dana", "dana@univ.edu");
        Workshop java = system.createWorkshop("Java", "basics");
        system.associateWorkshopWithInstructor(dana, java);
        for (int i = 1; i <= 3; i++) {
            system.createStudent("s" + i, "Student " + i, "student" + i + "@students.edu");
        }

        // three students are a legal team by the file, and too many by the command line
        assertThrowsExactly(BusinessRuleException.class,
                () -> system.createTeam("Alpha", java, List.of("s1", "s2", "s3")));
        assertEquals(2, system.createTeam("Alpha", java, List.of("s1", "s2")).getStudents().size());
    }
}
