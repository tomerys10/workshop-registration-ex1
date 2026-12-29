package patmal.workshops.student.impl.logic;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import patmal.workshops.api.model.Instructor;
import patmal.workshops.student.impl.exception.ResourceConflictException;
import patmal.workshops.student.impl.model.InstructorImpl;

import java.util.ArrayList;
import java.util.List;

/**
 * The rules of the instructors: creation, uniqueness of the id and lookups.
 * The instructors themselves are kept in the repository.
 */
@Component
class InstructorManager {

    private static final Logger log = LogManager.getLogger(InstructorManager.class);

    private final RepositoryManager repository;

    @Autowired
    InstructorManager(RepositoryManager repository) {
        this.repository = repository;
        log.info("Bean created: InstructorManager");
    }

    Instructor create(String id, String name, String email) {
        Emails.requireValid(email);
        if (repository.findInstructor(id) != null) {
            log.warn("Rejected instructor '{}': id already exists", id);
            throw new ResourceConflictException("An instructor with id '" + id + "' already exists");
        }
        InstructorImpl instructor = new InstructorImpl(id, name, email);
        repository.saveInstructor(instructor);
        log.info("Created instructor '{}' ({})", id, name);
        return instructor;
    }

    List<Instructor> getAll() {
        return new ArrayList<>(repository.findAllInstructors());
    }

    InstructorImpl byId(String id) {
        return repository.findInstructor(id);
    }
}
