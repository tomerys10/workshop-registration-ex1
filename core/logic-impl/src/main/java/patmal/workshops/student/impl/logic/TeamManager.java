package patmal.workshops.student.impl.logic;

import jakarta.annotation.PostConstruct;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import patmal.workshops.api.model.Instructor;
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
 * change), deletion and the queries that walk over the teams. The teams and
 * their ids come from the repository.
 *
 * The limits on the size of a team and on the students of one instructor are
 * settings of the system. They arrive from application.properties through
 * @Value, and the numbers themselves are not written in the code.
 */
@Component
class TeamManager {

    private static final Logger log = LogManager.getLogger(TeamManager.class);

    private final RepositoryManager repository;
    private final int minTeamSize;
    private final int maxTeamSize;
    private final int maxStudentsPerInstructor;

    @Autowired
    TeamManager(RepositoryManager repository,
                @Value("${team.min-students:1}") int minTeamSize,
                @Value("${team.max-students:3}") int maxTeamSize,
                @Value("${instructor.max-students:5}") int maxStudentsPerInstructor) {
        this.repository = repository;
        this.minTeamSize = minTeamSize;
        this.maxTeamSize = maxTeamSize;
        this.maxStudentsPerInstructor = maxStudentsPerInstructor;
        log.info("Bean created: TeamManager");
    }

    /**
     * Runs once, right after the container built this bean. Settings that do
     * not make sense stop the container from starting, so the system never
     * runs with limits that cannot be kept.
     */
    @PostConstruct
    void checkSettings() {
        log.info("Settings read: team.min-students={}, team.max-students={}, instructor.max-students={}",
                minTeamSize, maxTeamSize, maxStudentsPerInstructor);
        if (minTeamSize <= 0) {
            throw new IllegalStateException(
                    "team.min-students must be a positive number, but it is " + minTeamSize);
        }
        if (maxTeamSize < minTeamSize) {
            throw new IllegalStateException(
                    "team.max-students (" + maxTeamSize + ") is smaller than team.min-students ("
                            + minTeamSize + ")");
        }
        if (maxStudentsPerInstructor < minTeamSize) {
            throw new IllegalStateException(
                    "instructor.max-students (" + maxStudentsPerInstructor
                            + ") is smaller than team.min-students (" + minTeamSize
                            + "), so no team could ever be created");
        }
    }

    Team create(String name, Workshop workshop, List<String> members) {
        int size = members == null ? 0 : members.size();
        if (size < minTeamSize) {
            throw rejected(name, "A team needs at least " + minTeamSize
                    + " students, but " + size + " were given");
        }
        if (size > maxTeamSize) {
            throw rejected(name, "A team has at most " + maxTeamSize
                    + " students, but " + size + " were given");
        }
        // a workshop object that was deleted in the meantime is not a workshop of the system
        if (workshop != null && repository.findWorkshop(workshop.getId()) != workshop) {
            throw rejected(name, "Workshop " + workshop.getId() + " does not exist");
        }
        // a fixed rule, not a setting: a team registers only to a workshop with an instructor
        if (workshop == null || workshop.getInstructor() == null) {
            throw rejected(name, "The workshop has no instructor yet");
        }

        Set<String> seen = new HashSet<>();
        List<StudentImpl> resolved = new ArrayList<>();
        for (String memberId : members) {
            if (!seen.add(memberId)) {
                throw rejected(name, "Student '" + memberId + "' is listed more than once");
            }
            StudentImpl student = repository.findStudent(memberId);
            if (student == null) {
                throw rejected(name, "Student '" + memberId + "' does not exist");
            }
            if (student.getTeam() != null) {
                throw rejected(name, "Student '" + memberId + "' is already in team '"
                        + student.getTeam().getName() + "'");
            }
            resolved.add(student);
        }

        // the limit is on the students of the instructor, over all of their workshops
        Instructor instructor = workshop.getInstructor();
        int current = countStudentsOf(instructor);
        if (current + resolved.size() > maxStudentsPerInstructor) {
            throw rejected(name, "Instructor '" + instructor.getId() + "' already has " + current
                    + " students and " + resolved.size() + " more would pass the limit of "
                    + maxStudentsPerInstructor);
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

    /**
     * Logs the rejection and builds the exception for it. Nothing changed in
     * the system and no id was taken when this is called.
     */
    private IllegalArgumentException rejected(String teamName, String reason) {
        log.warn("Rejected team '{}': {}", teamName, reason);
        return new IllegalArgumentException(reason);
    }

    private int countStudentsOf(Instructor instructor) {
        int count = 0;
        for (TeamImpl team : repository.findAllTeams()) {
            Workshop workshop = team.getWorkshop();
            if (workshop != null && workshop.getInstructor() == instructor) {
                count += team.getStudents().size();
            }
        }
        return count;
    }

    /**
     * Deletes a team. Its students become free and are not deleted; the
     * workshop and its instructor stay. The students of an instructor are
     * counted from the teams, so the instructor has room again right away.
     */
    void delete(Integer id) {
        TeamImpl team = repository.findTeam(id);
        if (team == null) {
            log.warn("Rejected deletion of team {}: it does not exist", id);
            throw new IllegalArgumentException("Team " + id + " does not exist");
        }
        int freed = remove(team);
        log.info("Deleted team {} ('{}'): {} students are free again", id, team.getName(), freed);
    }

    /**
     * Deletes every team of the workshop, and returns how many there were.
     * It is the part of deleting a workshop that belongs to the teams.
     */
    int deleteAllOf(Workshop workshop) {
        int deleted = 0;
        for (TeamImpl team : repository.findAllTeams()) {
            if (workshop.equals(team.getWorkshop())) {
                remove(team);
                log.info("Deleted team {} ('{}') together with workshop {}",
                        team.getId(), team.getName(), workshop.getId());
                deleted++;
            }
        }
        return deleted;
    }

    /** Frees the students of the team and forgets the team. */
    private int remove(TeamImpl team) {
        List<Student> members = team.getStudents();
        for (Student member : members) {
            ((StudentImpl) member).setTeam(null);
        }
        repository.deleteTeam(team.getId());
        return members.size();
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
