package patmal.workshops.student.impl.logic;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import patmal.workshops.api.model.Instructor;
import patmal.workshops.api.model.Workshop;
import patmal.workshops.student.impl.model.InstructorImpl;
import patmal.workshops.student.impl.model.WorkshopImpl;

import java.util.ArrayList;
import java.util.List;

/**
 * The rules of the workshops: creation, lookups and the association between
 * a workshop and its instructor. The workshops and their ids come from the
 * repository.
 */
@Component
class WorkshopManager {

    private static final Logger log = LogManager.getLogger(WorkshopManager.class);

    private final RepositoryManager repository;

    @Autowired
    WorkshopManager(RepositoryManager repository) {
        this.repository = repository;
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
        InstructorImpl instructorImpl = (InstructorImpl) instructor;
        WorkshopImpl workshopImpl = (WorkshopImpl) workshop;

        Instructor previous = workshopImpl.getInstructor();
        if (previous instanceof InstructorImpl && previous != instructorImpl) {
            ((InstructorImpl) previous).removeWorkshop(workshopImpl);
        }
        workshopImpl.setInstructor(instructorImpl);
        instructorImpl.addWorkshop(workshopImpl);
        log.info("Associated workshop {} with instructor '{}'", workshopImpl.getId(), instructorImpl.getId());
    }
}
