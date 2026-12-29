package patmal.workshops.student.impl.logic;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import patmal.workshops.api.model.Student;
import patmal.workshops.student.impl.exception.InvalidInputException;
import patmal.workshops.student.impl.exception.ResourceConflictException;
import patmal.workshops.student.impl.exception.ResourceNotFoundException;
import patmal.workshops.student.impl.model.StudentImpl;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The rules of the students: creation, uniqueness of the id, lookups, the
 * free-students query and the workshop preferences. The students themselves
 * are kept in the repository.
 */
@Component
class StudentManager {

    private static final Logger log = LogManager.getLogger(StudentManager.class);

    private final RepositoryManager repository;

    @Autowired
    StudentManager(RepositoryManager repository) {
        this.repository = repository;
        log.info("Bean created: StudentManager");
    }

    Student create(String id, String name, String email) {
        Emails.requireValid(email);
        if (repository.findStudent(id) != null) {
            log.warn("Rejected student '{}': id already exists", id);
            throw new ResourceConflictException("A student with id '" + id + "' already exists");
        }
        StudentImpl student = new StudentImpl(id, name, email);
        repository.saveStudent(student);
        log.info("Created student '{}' ({})", id, name);
        return student;
    }

    List<Student> getAll() {
        return new ArrayList<>(repository.findAllStudents());
    }

    StudentImpl byId(String id) {
        return repository.findStudent(id);
    }

    List<Student> getFree() {
        List<Student> free = new ArrayList<>();
        for (StudentImpl student : repository.findAllStudents()) {
            if (student.getTeam() == null) {
                free.add(student);
            }
        }
        return free;
    }

    /**
     * Replaces the preferences of a student. Everything is checked before
     * anything changes: when the request is rejected the student keeps the
     * preferences he or she had.
     *
     * The list itself is checked first, and only then the ids it names, so a
     * request that is wrong in itself is reported as such even when it also
     * names something that does not exist.
     */
    Student updatePreferences(String studentId, List<Integer> workshopIds) {
        // the request itself is wrong
        if (workshopIds == null) {
            throw rejectedPreferences(studentId,
                    new InvalidInputException("The list of preferred workshops is missing"));
        }
        Set<Integer> preferred = new LinkedHashSet<>();
        for (Integer workshopId : workshopIds) {
            if (workshopId == null) {
                throw rejectedPreferences(studentId,
                        new InvalidInputException("A preferred workshop has no id"));
            }
            if (!preferred.add(workshopId)) {
                throw rejectedPreferences(studentId,
                        new InvalidInputException("Workshop " + workshopId + " is listed more than once"));
            }
        }

        // an id that names something that does not exist
        StudentImpl student = repository.findStudent(studentId);
        if (student == null) {
            throw rejectedPreferences(studentId,
                    new ResourceNotFoundException("Student '" + studentId + "' does not exist"));
        }
        for (Integer workshopId : preferred) {
            if (repository.findWorkshop(workshopId) == null) {
                throw rejectedPreferences(studentId,
                        new ResourceNotFoundException("Workshop " + workshopId + " does not exist"));
            }
        }

        // every check passed: only now the preferences change
        student.setPreferredWorkshopIds(preferred);
        log.info("Student '{}' now prefers the workshops {}", studentId, preferred);
        return student;
    }

    /**
     * Logs the rejection and hands the exception back, so that it can be
     * thrown. Nothing changed in the system when this is called.
     */
    private <E extends IllegalArgumentException> E rejectedPreferences(String studentId, E failure) {
        log.warn("Rejected preferences of student '{}': {}", studentId, failure.getMessage());
        return failure;
    }

    /**
     * The other side of the preferences: the students that have the workshop
     * among their preferences, whether they are in a team or not. A workshop
     * that does not exist has no interested students.
     */
    List<Student> getInterestedIn(Integer workshopId) {
        List<Student> interested = new ArrayList<>();
        for (StudentImpl student : repository.findAllStudents()) {
            if (student.prefersWorkshop(workshopId)) {
                interested.add(student);
            }
        }
        return interested;
    }

    /**
     * Takes the workshop out of the preferences of every student, and
     * returns how many students had it. It is the part of deleting a
     * workshop that belongs to the students.
     */
    int forgetWorkshop(Integer workshopId) {
        int changed = 0;
        for (StudentImpl student : repository.findAllStudents()) {
            if (student.removePreferredWorkshop(workshopId)) {
                changed++;
            }
        }
        return changed;
    }
}
