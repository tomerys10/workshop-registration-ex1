package patmal.workshops.student.impl.logic;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import patmal.workshops.api.model.Instructor;
import patmal.workshops.api.model.Workshop;
import patmal.workshops.student.impl.exception.ResourceConflictException;
import patmal.workshops.student.impl.exception.ResourceNotFoundException;
import patmal.workshops.student.impl.model.InstructorImpl;
import patmal.workshops.student.impl.model.WorkshopImpl;

import java.util.ArrayList;
import java.util.List;

/**
 * The rules of the workshops: creation, lookups, the association between a
 * workshop and its instructor, and deletion. The workshops and their ids
 * come from the repository.
 *
 * Deleting a workshop reaches into the teams and into the preferences of the
 * students. Those parts are done by the managers that own them, which Spring
 * passes in.
 */
@Component
class WorkshopManager {

    private static final Logger log = LogManager.getLogger(WorkshopManager.class);

    private final RepositoryManager repository;
    private final TeamManager teamManager;
    private final StudentManager studentManager;

    @Autowired
    WorkshopManager(RepositoryManager repository, TeamManager teamManager, StudentManager studentManager) {
        this.repository = repository;
        this.teamManager = teamManager;
        this.studentManager = studentManager;
        log.info("Bean created: WorkshopManager");
    }

    Workshop create(String name, String description) {
        WorkshopImpl workshop = new WorkshopImpl(repository.nextWorkshopId(), name, description);
        repository.saveWorkshop(workshop);
        log.info("Created workshop {} ('{}')", workshop.getId(), name);
        return workshop;
    }

    List<Workshop> getAll() {
        return new ArrayList<>(repository.findAllWorkshops());
    }

    WorkshopImpl byId(Integer id) {
        return repository.findWorkshop(id);
    }

    void associateWithInstructor(Instructor instructor, Workshop workshop) {
        if (instructor == null) {
            log.warn("Rejected association: the instructor does not exist");
            throw new ResourceNotFoundException("The instructor does not exist");
        }
        if (workshop == null) {
            log.warn("Rejected association: the workshop does not exist");
            throw new ResourceNotFoundException("The workshop does not exist");
        }
        InstructorImpl instructorImpl = (InstructorImpl) instructor;
        WorkshopImpl workshopImpl = (WorkshopImpl) workshop;

        // a workshop object that was deleted in the meantime is not a workshop of the system
        if (repository.findWorkshop(workshopImpl.getId()) != workshopImpl) {
            log.warn("Rejected association of workshop {}: it does not exist", workshopImpl.getId());
            throw new ResourceNotFoundException("Workshop " + workshopImpl.getId() + " does not exist");
        }

        // a workshop has one instructor, and the instructor cannot be replaced
        Instructor previous = workshopImpl.getInstructor();
        if (previous != null && previous != instructorImpl) {
            log.warn("Rejected association of workshop {}: it already has instructor '{}'",
                    workshopImpl.getId(), previous.getId());
            throw new ResourceConflictException("Workshop " + workshopImpl.getId()
                    + " already has instructor '" + previous.getId() + "'");
        }

        workshopImpl.setInstructor(instructorImpl);
        instructorImpl.addWorkshop(workshopImpl);
        log.info("Associated workshop {} with instructor '{}'", workshopImpl.getId(), instructorImpl.getId());
    }

    /**
     * Deletes a workshop with everything that depends on it: its teams are
     * deleted and their students become free, it disappears from the
     * preferences of every student, and it leaves the workshops of its
     * instructor. The students and the instructor are not deleted.
     */
    void delete(Integer id) {
        WorkshopImpl workshop = repository.findWorkshop(id);
        if (workshop == null) {
            log.warn("Rejected deletion of workshop {}: it does not exist", id);
            throw new ResourceNotFoundException("Workshop " + id + " does not exist");
        }

        // the only check passed: from here on nothing can fail
        int teams = teamManager.deleteAllOf(workshop);
        int preferences = studentManager.forgetWorkshop(id);
        if (workshop.getInstructor() instanceof InstructorImpl instructor) {
            instructor.removeWorkshop(workshop);
        }
        repository.deleteWorkshop(id);
        log.info("Deleted workshop {} ('{}'): {} teams were deleted, and {} students preferred it",
                id, workshop.getName(), teams, preferences);
    }
}
