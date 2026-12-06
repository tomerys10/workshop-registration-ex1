package patmal.workshops.student.impl.logic;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import patmal.workshops.api.model.Student;
import patmal.workshops.api.model.Team;
import patmal.workshops.api.model.Workshop;
import patmal.workshops.student.impl.model.InstructorImpl;
import patmal.workshops.student.impl.model.StudentImpl;
import patmal.workshops.student.impl.model.TeamImpl;
import patmal.workshops.student.impl.model.WorkshopImpl;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The rules of the teams: creation (with full validation before any state
 * change) and the queries that walk over the teams. The teams and their ids
 * come from the repository.
 */
@Component
class TeamManager {

    private static final Logger log = LogManager.getLogger(TeamManager.class);

    private final RepositoryManager repository;

    @Autowired
    TeamManager(RepositoryManager repository) {
        this.repository = repository;
        log.info("Bean created: TeamManager");
    }

    Team create(String name, Workshop workshop, List<String> members) {
        Set<String> seen = new HashSet<>();
        List<StudentImpl> resolved = new ArrayList<>();
        for (String memberId : members) {
            if (!seen.add(memberId)) {
                log.warn("Rejected team '{}': student '{}' listed more than once", name, memberId);
                throw new IllegalArgumentException(
                        "Student '" + memberId + "' is listed more than once");
            }
            StudentImpl student = repository.findStudent(memberId);
            if (student == null) {
                log.warn("Rejected team '{}': student '{}' does not exist", name, memberId);
                throw new IllegalArgumentException(
                        "Student '" + memberId + "' does not exist");
            }
            if (student.getTeam() != null) {
                log.warn("Rejected team '{}': student '{}' already in a team", name, memberId);
                throw new IllegalArgumentException(
                        "Student '" + memberId + "' is already in team '"
                                + student.getTeam().getName() + "'");
            }
            resolved.add(student);
        }

        // every check passed: only now an id is taken and the state changes
        TeamImpl team = new TeamImpl(repository.nextTeamId(), name, workshop);
        for (StudentImpl student : resolved) {
            team.addStudent(student);
            student.setTeam(team);
        }
        repository.saveTeam(team);
        log.info("Created team {} ('{}') with {} students", team.getId(), name, resolved.size());
        return team;
    }

    List<Team> getAll() {
        return new ArrayList<>(repository.findAllTeams());
    }

    TeamImpl byId(Integer id) {
        return repository.findTeam(id);
    }

    List<Student> getStudentsOfInstructor(String instructorId) {
        List<Student> result = new ArrayList<>();
        InstructorImpl instructor = repository.findInstructor(instructorId);
        if (instructor == null) {
            return result;
        }
        for (TeamImpl team : repository.findAllTeams()) {
            Workshop workshop = team.getWorkshop();
            if (workshop != null && workshop.getInstructor() == instructor) {
                result.addAll(team.getStudents());
            }
        }
        return result;
    }

    List<Student> getStudentsOfWorkshop(Integer workshopId) {
        List<Student> result = new ArrayList<>();
        WorkshopImpl workshop = repository.findWorkshop(workshopId);
        if (workshop == null) {
            return result;
        }
        for (TeamImpl team : repository.findAllTeams()) {
            if (workshop.equals(team.getWorkshop())) {
                result.addAll(team.getStudents());
            }
        }
        return result;
    }
}
