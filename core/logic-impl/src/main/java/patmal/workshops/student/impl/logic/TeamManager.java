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
import patmal.workshops.student.impl.exception.BusinessRuleException;
import patmal.workshops.student.impl.exception.InvalidInputException;
import patmal.workshops.student.impl.exception.ResourceConflictException;
import patmal.workshops.student.impl.exception.ResourceNotFoundException;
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
 * settings of the system. They arrive through @Value from the configuration
 * of the application (the application.properties of the server, or a value on
 * the command line), and the @Value expressions hold the defaults that are
 * used when a setting is not given.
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

    /**
     * Creates a team. Everything is checked before anything changes, and the
     * checks come in the order of the kinds of failure: first what is wrong
     * in the request itself, then ids that name nothing, then conflicts with
     * the data, and the rules of the system last. So a request with several
     * faults is always reported in the same way.
     */
    Team create(String name, Workshop workshop, List<String> members) {
        // the request itself is wrong
        if (members == null) {
            throw rejected(name, new InvalidInputException("The list of students is missing"));
        }
        Set<String> seen = new HashSet<>();
        for (String memberId : members) {
            if (!seen.add(memberId)) {
                throw rejected(name, new InvalidInputException(
                        "Student '" + memberId + "' is listed more than once"));
            }
        }

        // an id that names something that does not exist
        if (workshop == null) {
            throw rejected(name, new ResourceNotFoundException("The workshop does not exist"));
        }
        // a workshop object that was deleted in the meantime is not a workshop of the system
        if (repository.findWorkshop(workshop.getId()) != workshop) {
            throw rejected(name, new ResourceNotFoundException(
                    "Workshop " + workshop.getId() + " does not exist"));
        }
        List<StudentImpl> resolved = new ArrayList<>();
        for (String memberId : members) {
            StudentImpl student = repository.findStudent(memberId);
            if (student == null) {
                throw rejected(name, new ResourceNotFoundException(
                        "Student '" + memberId + "' does not exist"));
            }
            resolved.add(student);
        }

        // a conflict with data that exists
        for (StudentImpl student : resolved) {
            if (student.getTeam() != null) {
                throw rejected(name, new ResourceConflictException("Student '" + student.getId()
                        + "' is already in team '" + student.getTeam().getName() + "'"));
            }
        }

        // the rules of the system
        int size = resolved.size();
        if (size < minTeamSize) {
            throw rejected(name, new BusinessRuleException("A team needs at least " + minTeamSize
                    + " students, but " + size + " were given"));
        }
        if (size > maxTeamSize) {
            throw rejected(name, new BusinessRuleException("A team has at most " + maxTeamSize
                    + " students, but " + size + " were given"));
        }
        // a fixed rule, not a setting: a team registers only to a workshop with an instructor
        Instructor instructor = workshop.getInstructor();
        if (instructor == null) {
            throw rejected(name, new BusinessRuleException(
                    "Workshop " + workshop.getId() + " has no instructor yet"));
        }
        // the limit is on the students of the instructor, over all of their workshops
        int current = countStudentsOf(instructor);
        if (current + size > maxStudentsPerInstructor) {
            throw rejected(name, new BusinessRuleException("Instructor '" + instructor.getId()
                    + "' already has " + current + " students and " + size
                    + " more would pass the limit of " + maxStudentsPerInstructor));
        }

        // every check passed: only now an id is taken and the state changes
        TeamImpl team = new TeamImpl(repository.nextTeamId(), name, workshop);
        for (StudentImpl student : resolved) {
            team.addStudent(student);
            student.setTeam(team);
        }
        repository.saveTeam(team);
        log.info("Created team {} ('{}') with {} students", team.getId(), name, size);
        return team;
    }

    /**
     * Logs the rejection and hands the exception back, so that it can be
     * thrown. Nothing changed in the system and no id was taken when this is
     * called.
     */
    private <E extends IllegalArgumentException> E rejected(String teamName, E failure) {
        log.warn("Rejected team '{}': {}", teamName, failure.getMessage());
        return failure;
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
            throw new ResourceNotFoundException("Team " + id + " does not exist");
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
