package patmal.workshops.student.impl.logic;

import jakarta.annotation.PreDestroy;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.stereotype.Repository;
import patmal.workshops.student.impl.model.InstructorImpl;
import patmal.workshops.student.impl.model.StudentImpl;
import patmal.workshops.student.impl.model.TeamImpl;
import patmal.workshops.student.impl.model.WorkshopImpl;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Keeps the data in memory. The maps remember the order of insertion, so
 * every list comes back in the order the objects were created. Ids of
 * workshops and teams start at 1 and only grow, so the id of a deleted
 * workshop or team is never used again.
 *
 * It is a Spring bean: every container has one repository of its own, and
 * the managers receive it through the RepositoryManager interface.
 */
@Repository
class InMemoryRepositoryManager implements RepositoryManager {

    private static final Logger log = LogManager.getLogger(InMemoryRepositoryManager.class);

    private final Map<String, InstructorImpl> instructors = new LinkedHashMap<>();
    private final Map<String, StudentImpl> students = new LinkedHashMap<>();
    private final Map<Integer, WorkshopImpl> workshops = new LinkedHashMap<>();
    private final Map<Integer, TeamImpl> teams = new LinkedHashMap<>();
    private int nextWorkshopId = 1;
    private int nextTeamId = 1;

    InMemoryRepositoryManager() {
        log.info("Bean created: InMemoryRepositoryManager (empty in-memory repository)");
    }

    /**
     * Runs once, when the container closes and before this bean is thrown
     * away. It only reports what the repository held at that moment; the
     * data itself is not touched.
     */
    @PreDestroy
    void logContentsOnClose() {
        log.info("Container closing: the repository held {} students, {} teams, {} workshops and {} instructors",
                students.size(), teams.size(), workshops.size(), instructors.size());
    }

    @Override
    public void saveInstructor(InstructorImpl instructor) {
        instructors.put(instructor.getId(), instructor);
    }

    @Override
    public InstructorImpl findInstructor(String id) {
        return instructors.get(id);
    }

    @Override
    public List<InstructorImpl> findAllInstructors() {
        return new ArrayList<>(instructors.values());
    }

    @Override
    public void saveStudent(StudentImpl student) {
        students.put(student.getId(), student);
    }

    @Override
    public StudentImpl findStudent(String id) {
        return students.get(id);
    }

    @Override
    public List<StudentImpl> findAllStudents() {
        return new ArrayList<>(students.values());
    }

    @Override
    public int nextWorkshopId() {
        return nextWorkshopId++;
    }

    @Override
    public void saveWorkshop(WorkshopImpl workshop) {
        workshops.put(workshop.getId(), workshop);
    }

    @Override
    public WorkshopImpl findWorkshop(Integer id) {
        return workshops.get(id);
    }

    @Override
    public List<WorkshopImpl> findAllWorkshops() {
        return new ArrayList<>(workshops.values());
    }

    @Override
    public void deleteWorkshop(Integer id) {
        // the counter is not touched, so the id is never handed out again
        workshops.remove(id);
    }

    @Override
    public int nextTeamId() {
        return nextTeamId++;
    }

    @Override
    public void saveTeam(TeamImpl team) {
        teams.put(team.getId(), team);
    }

    @Override
    public TeamImpl findTeam(Integer id) {
        return teams.get(id);
    }

    @Override
    public List<TeamImpl> findAllTeams() {
        return new ArrayList<>(teams.values());
    }

    @Override
    public void deleteTeam(Integer id) {
        // the counter is not touched, so the id is never handed out again
        teams.remove(id);
    }
}
