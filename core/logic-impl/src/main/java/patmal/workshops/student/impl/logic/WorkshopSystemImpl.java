package patmal.workshops.student.impl.logic;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import patmal.workshops.api.logic.WorkshopSystem;
import patmal.workshops.api.model.Instructor;
import patmal.workshops.api.model.Student;
import patmal.workshops.api.model.Team;
import patmal.workshops.api.model.Workshop;

import java.io.File;
import java.util.List;

/**
 * The single entry point of the system. It is intentionally thin: it holds no
 * rules and no data, and every call is delegated to the manager that owns the
 * area (instructors, students, workshops, teams, export or import).
 *
 * It is a Spring bean, and so are the managers: the container creates them
 * and passes them in through the constructor. Nothing here is created with
 * new.
 *
 * Every operation is synchronized. The system is one object that several
 * threads may call at the same time, and all of them reach the data through
 * this class, so the operations run one at a time and none of them sees the
 * data in the middle of a change made by another.
 */
@Component
public class WorkshopSystemImpl implements WorkshopSystem {

    private static final Logger log = LogManager.getLogger(WorkshopSystemImpl.class);

    private final InstructorManager instructorManager;
    private final StudentManager studentManager;
    private final WorkshopManager workshopManager;
    private final TeamManager teamManager;
    private final JsonExporter jsonExporter;
    private final CsvImporter csvImporter;

    @Autowired
    WorkshopSystemImpl(InstructorManager instructorManager,
                       StudentManager studentManager,
                       WorkshopManager workshopManager,
                       TeamManager teamManager,
                       JsonExporter jsonExporter,
                       CsvImporter csvImporter) {
        this.instructorManager = instructorManager;
        this.studentManager = studentManager;
        this.workshopManager = workshopManager;
        this.teamManager = teamManager;
        this.jsonExporter = jsonExporter;
        this.csvImporter = csvImporter;
        log.info("Bean created: WorkshopSystemImpl (facade)");
    }

    @Override
    public synchronized Instructor createInstructor(String id, String name, String email) {
        return instructorManager.create(id, name, email);
    }

    @Override
    public synchronized Student createStudent(String id, String name, String email) {
        return studentManager.create(id, name, email);
    }

    @Override
    public synchronized Workshop createWorkshop(String name, String description) {
        return workshopManager.create(name, description);
    }

    @Override
    public synchronized void associateWorkshopWithInstructor(Instructor instructor, Workshop workshop) {
        workshopManager.associateWithInstructor(instructor, workshop);
    }

    @Override
    public synchronized Team createTeam(String name, Workshop workshop, List<String> members) {
        return teamManager.create(name, workshop, members);
    }

    @Override
    public synchronized List<Instructor> getInstructors() {
        return instructorManager.getAll();
    }

    @Override
    public synchronized Instructor getInstructor(String id) {
        return instructorManager.byId(id);
    }

    @Override
    public synchronized List<Student> getStudents() {
        return studentManager.getAll();
    }

    @Override
    public synchronized Student getStudent(String id) {
        return studentManager.byId(id);
    }

    @Override
    public synchronized List<Workshop> getWorkshops() {
        return workshopManager.getAll();
    }

    @Override
    public synchronized Workshop getWorkshop(Integer id) {
        return workshopManager.byId(id);
    }

    @Override
    public synchronized List<Team> getTeams() {
        return teamManager.getAll();
    }

    @Override
    public synchronized Team getTeam(Integer id) {
        return teamManager.byId(id);
    }

    @Override
    public synchronized List<Student> getFreeStudents() {
        return studentManager.getFree();
    }

    @Override
    public synchronized List<Student> getStudentsOfInstructor(String instructorId) {
        return teamManager.getStudentsOfInstructor(instructorId);
    }

    @Override
    public synchronized List<Student> getStudentsOfWorkshop(Integer workshopId) {
        return teamManager.getStudentsOfWorkshop(workshopId);
    }

    @Override
    public synchronized Student updateStudentPreferences(String studentId, List<Integer> workshopIds) {
        return studentManager.updatePreferences(studentId, workshopIds);
    }

    @Override
    public synchronized List<Student> getStudentsInterestedInWorkshop(Integer workshopId) {
        return studentManager.getInterestedIn(workshopId);
    }

    @Override
    public synchronized void deleteWorkshop(Integer id) {
        workshopManager.delete(id);
    }

    @Override
    public synchronized void deleteTeam(Integer id) {
        teamManager.delete(id);
    }

    @Override
    public synchronized void exportInstructorsDataToJson(File targetFileName) {
        jsonExporter.exportInstructors(targetFileName);
    }

    @Override
    public synchronized void exportStudentsDataToJson(File targetFileName) {
        jsonExporter.exportStudents(targetFileName);
    }

    @Override
    public synchronized void exportTeamsDataToJson(File targetFileName) {
        jsonExporter.exportTeams(targetFileName);
    }

    @Override
    public synchronized List<Student> importStudentDataFromFile(File source) {
        return csvImporter.importStudents(source);
    }
}
