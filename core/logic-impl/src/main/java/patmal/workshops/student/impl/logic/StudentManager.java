package patmal.workshops.student.impl.logic;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import patmal.workshops.api.model.Student;
import patmal.workshops.student.impl.model.StudentImpl;

import java.util.ArrayList;
import java.util.List;

/**
 * The rules of the students: creation, uniqueness of the id, lookups and the
 * free-students query. The students themselves are kept in the repository.
 */
class StudentManager {

    private static final Logger log = LogManager.getLogger(StudentManager.class);

    private final RepositoryManager repository;

    StudentManager(RepositoryManager repository) {
        this.repository = repository;
    }

    Student create(String id, String name, String email) {
        Emails.requireValid(email);
        if (repository.findStudent(id) != null) {
            log.warn("Rejected student '{}': id already exists", id);
            throw new IllegalArgumentException("A student with id '" + id + "' already exists");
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
}
