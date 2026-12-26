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
    public Instructor createInstructor(String id, String name, String email) {
        return instructorManager.create(id, name, email);
    }

    @Override
    public Student createStudent(String id, String name, String email) {
        return studentManager.create(id, name, email);
    }

    @Override
    public Workshop createWorkshop(String name, String description) {
        return workshopManager.create(name, description);
    }

    @Override
    public void associateWorkshopWithInstructor(Instructor instructor, Workshop workshop) {
        workshopManager.associateWithInstructor(instructor, workshop);
    }

    @Override
    public Team createTeam(String name, Workshop workshop, List<String> members) {
        return teamManager.create(name, workshop, members);
    }

    @Override
    public List<Instructor> getInstructors() {
        return instructorManager.getAll();
    }

    @Override
    public Instructor getInstructor(String id) {
        return instructorManager.byId(id);
    }

    @Override
    public List<Student> getStudents() {
        return studentManager.getAll();
    }

    @Override
    public Student getStudent(String id) {
        return studentManager.byId(id);
    }

    @Override
    public List<Workshop> getWorkshops() {
        return workshopManager.getAll();
    }

    @Override
    public Workshop getWorkshop(Integer id) {
        return workshopManager.byId(id);
    }

    @Override
    public List<Team> getTeams() {
        return teamManager.getAll();
    }

    @Override
    public Team getTeam(Integer id) {
        return teamManager.byId(id);
    }

    @Override
    public List<Student> getFreeStudents() {
        return studentManager.getFree();
    }

    @Override
    public List<Student> getStudentsOfInstructor(String instructorId) {
        return teamManager.getStudentsOfInstructor(instructorId);
    }

    @Override
    public List<Student> getStudentsOfWorkshop(Integer workshopId) {
        return teamManager.getStudentsOfWorkshop(workshopId);
    }

    // The operations added by API 3.0. They are declared so that the project
    // compiles against the new interfaces, and are not implemented yet.

    @Override
    public void deleteWorkshop(Integer id) {
        throw new UnsupportedOperationException("deleteWorkshop is not implemented yet");
    }

    @Override
    public void deleteTeam(Integer id) {
        throw new UnsupportedOperationException("deleteTeam is not implemented yet");
    }

    @Override
    public Student updateStudentPreferences(String studentId, List<Integer> workshopIds) {
        throw new UnsupportedOperationException("updateStudentPreferences is not implemented yet");
    }

    @Override
    public List<Student> getStudentsInterestedInWorkshop(Integer workshopId) {
        throw new UnsupportedOperationException("getStudentsInterestedInWorkshop is not implemented yet");
    }

    @Override
    public void exportInstructorsDataToJson(File targetFileName) {
        jsonExporter.exportInstructors(targetFileName);
    }

    @Override
    public void exportStudentsDataToJson(File targetFileName) {
        jsonExporter.exportStudents(targetFileName);
    }

    @Override
    public void exportTeamsDataToJson(File targetFileName) {
        jsonExporter.exportTeams(targetFileName);
    }

    @Override
    public List<Student> importStudentDataFromFile(File source) {
        return csvImporter.importStudents(source);
    }
}
