package patmal.workshops.student.impl.logic;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import patmal.workshops.api.logic.WorkshopSystem;
import patmal.workshops.api.model.Instructor;
import patmal.workshops.api.model.Workshop;
import patmal.workshops.student.impl.WorkshopConfig;
import patmal.workshops.student.impl.exception.BusinessRuleException;
import patmal.workshops.student.impl.exception.InvalidInputException;
import patmal.workshops.student.impl.exception.ResourceConflictException;
import patmal.workshops.student.impl.exception.ResourceNotFoundException;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every rejected operation tells which kind of failure it is, by the type of
 * its exception: something that does not exist, a conflict with the data, a
 * rule of the system, or a request that is wrong in itself. Every test gets
 * a Spring container of its own, with one instructor that teaches one
 * workshop, a workshop without an instructor, and seven free students.
 */
class FailureKindsTest {

    private AnnotationConfigApplicationContext context;
    private WorkshopSystem system;
    private Instructor dana;
    private Workshop java;
    private Workshop orphan;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigApplicationContext(WorkshopConfig.class);
        system = context.getBean(WorkshopSystem.class);
        dana = system.createInstructor("i1", "Dana", "dana@univ.edu");
        java = system.createWorkshop("Java", "basics");
        orphan = system.createWorkshop("Spring", "advanced");
        system.associateWorkshopWithInstructor(dana, java);
        for (int i = 1; i <= 7; i++) {
            system.createStudent("s" + i, "Student " + i, "student" + i + "@students.edu");
        }
    }

    @AfterEach
    void tearDown() {
        context.close();
    }

    @Test
    void anIdThatNamesNothingIsNotFound() {
        assertThrowsExactly(ResourceNotFoundException.class,
                () -> system.createTeam("Alpha", java, List.of("s1", "s99")));
        assertThrowsExactly(ResourceNotFoundException.class,
                () -> system.createTeam("Alpha", null, List.of("s1")));
        assertThrowsExactly(ResourceNotFoundException.class,
                () -> system.updateStudentPreferences("s99", List.of(java.getId())));
        assertThrowsExactly(ResourceNotFoundException.class,
                () -> system.updateStudentPreferences("s1", List.of(java.getId(), 99)));
        assertThrowsExactly(ResourceNotFoundException.class, () -> system.deleteTeam(99));
        assertThrowsExactly(ResourceNotFoundException.class, () -> system.deleteWorkshop(99));
        assertThrowsExactly(ResourceNotFoundException.class,
                () -> system.associateWorkshopWithInstructor(null, java));
        assertThrowsExactly(ResourceNotFoundException.class,
                () -> system.associateWorkshopWithInstructor(dana, null));
    }

    @Test
    void aDeletedWorkshopIsNotFound() {
        system.deleteWorkshop(java.getId());

        assertThrowsExactly(ResourceNotFoundException.class,
                () -> system.createTeam("Alpha", java, List.of("s1")));
        assertThrowsExactly(ResourceNotFoundException.class,
                () -> system.associateWorkshopWithInstructor(dana, java));
    }

    @Test
    void anIdThatIsTakenAndAStudentThatIsInATeamAreConflicts() {
        system.createTeam("Alpha", java, List.of("s1"));

        assertThrowsExactly(ResourceConflictException.class,
                () -> system.createInstructor("i1", "Someone Else", "other@univ.edu"));
        assertThrowsExactly(ResourceConflictException.class,
                () -> system.createStudent("s1", "Someone Else", "other@students.edu"));
        assertThrowsExactly(ResourceConflictException.class,
                () -> system.createTeam("Beta", java, List.of("s2", "s1")));

        // a workshop that already has an instructor
        Instructor noa = system.createInstructor("i2", "Noa", "noa@univ.edu");
        assertThrowsExactly(ResourceConflictException.class,
                () -> system.associateWorkshopWithInstructor(noa, java));
        assertEquals(dana, java.getInstructor());
    }

    @Test
    void theRulesOfTheSystemAreRuleViolations() {
        // the size of a team
        assertThrowsExactly(BusinessRuleException.class,
                () -> system.createTeam("Alpha", java, List.of()));
        assertThrowsExactly(BusinessRuleException.class,
                () -> system.createTeam("Alpha", java, List.of("s1", "s2", "s3", "s4")));

        // a workshop without an instructor
        assertThrowsExactly(BusinessRuleException.class,
                () -> system.createTeam("Alpha", orphan, List.of("s1")));

        // the limit of an instructor: five students, and the sixth is one too many
        system.createTeam("Alpha", java, List.of("s1", "s2", "s3"));
        system.createTeam("Beta", java, List.of("s4", "s5"));
        assertThrowsExactly(BusinessRuleException.class,
                () -> system.createTeam("Gamma", java, List.of("s6")));
    }

    @Test
    void aRequestThatIsWrongInItselfIsInvalidInput() {
        assertThrowsExactly(InvalidInputException.class,
                () -> system.createInstructor("i2", "Noa", "not-an-email"));
        assertThrowsExactly(InvalidInputException.class,
                () -> system.createStudent("s8", "Hila", null));
        assertThrowsExactly(InvalidInputException.class,
                () -> system.createTeam("Alpha", java, List.of("s1", "s1")));
        assertThrowsExactly(InvalidInputException.class,
                () -> system.createTeam("Alpha", java, null));
        assertThrowsExactly(InvalidInputException.class,
                () -> system.updateStudentPreferences("s1", List.of(java.getId(), java.getId())));
        assertThrowsExactly(InvalidInputException.class,
                () -> system.updateStudentPreferences("s1", null));
        assertThrowsExactly(InvalidInputException.class,
                () -> system.updateStudentPreferences("s1", Arrays.asList(java.getId(), null)));
    }

    @Test
    void aCsvFileOfTheWrongFormIsInvalidInputAndARejectedLineKeepsItsOwnKind(@TempDir Path folder)
            throws IOException {
        File wrongHeader = csv(folder, "wrong-header.csv", "id,email,name\ns8,hila@students.edu,Hila\n");
        File tooFewValues = csv(folder, "too-few-values.csv", "id,name,email\ns8,Hila\n");
        File takenId = csv(folder, "taken-id.csv", "id,name,email\ns1,Someone Else,other@students.edu\n");
        File badEmail = csv(folder, "bad-email.csv", "id,name,email\ns8,Hila,not-an-email\n");

        assertThrowsExactly(InvalidInputException.class, () -> system.importStudentDataFromFile(wrongHeader));
        assertThrowsExactly(InvalidInputException.class, () -> system.importStudentDataFromFile(tooFewValues));

        // a line is registered as any other student, and fails in the same way
        assertThrowsExactly(ResourceConflictException.class, () -> system.importStudentDataFromFile(takenId));
        assertThrowsExactly(InvalidInputException.class, () -> system.importStudentDataFromFile(badEmail));

        assertEquals(7, system.getStudents().size());
    }

    @Test
    void aRequestWithSeveralFaultsIsReportedByTheFirstKindInAFixedOrder() {
        system.createTeam("Alpha", java, List.of("s1"));

        // wrong in itself, before an id that names nothing
        assertThrowsExactly(InvalidInputException.class,
                () -> system.createTeam("Beta", java, List.of("s2", "s2", "s99")));
        assertThrowsExactly(InvalidInputException.class,
                () -> system.updateStudentPreferences("s99", List.of(99, 99)));

        // an id that names nothing, before a conflict
        assertThrowsExactly(ResourceNotFoundException.class,
                () -> system.createTeam("Beta", java, List.of("s1", "s99")));

        // a conflict, before a rule: the team is too big and also holds s1
        assertThrowsExactly(ResourceConflictException.class,
                () -> system.createTeam("Beta", java, List.of("s1", "s2", "s3", "s4")));

        // an id that names nothing, before a rule: too big, in a workshop without an instructor
        assertThrowsExactly(ResourceNotFoundException.class,
                () -> system.createTeam("Beta", orphan, List.of("s2", "s3", "s4", "s99")));
    }

    @Test
    void everyKindIsStillAnIllegalArgumentExceptionAndARejectionChangesNothing() {
        assertInstanceOf(IllegalArgumentException.class, new ResourceNotFoundException("x"));
        assertInstanceOf(IllegalArgumentException.class, new ResourceConflictException("x"));
        assertInstanceOf(IllegalArgumentException.class, new BusinessRuleException("x"));
        assertInstanceOf(IllegalArgumentException.class, new InvalidInputException("x"));

        assertThrowsExactly(BusinessRuleException.class,
                () -> system.createTeam("Alpha", java, List.of("s1", "s2", "s3", "s4")));
        assertThrowsExactly(ResourceNotFoundException.class,
                () -> system.createTeam("Alpha", java, List.of("s1", "s99")));

        assertTrue(system.getTeams().isEmpty());
        assertEquals(7, system.getFreeStudents().size());

        // no rejection used up a team id
        assertEquals(1, system.createTeam("Alpha", java, List.of("s1")).getId());
    }

    private static File csv(Path folder, String name, String content) throws IOException {
        Path file = folder.resolve(name);
        Files.writeString(file, content, StandardCharsets.UTF_8);
        return file.toFile();
    }
}
