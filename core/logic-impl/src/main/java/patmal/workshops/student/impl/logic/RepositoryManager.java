package patmal.workshops.student.impl.logic;

import patmal.workshops.student.impl.model.InstructorImpl;
import patmal.workshops.student.impl.model.StudentImpl;
import patmal.workshops.student.impl.model.TeamImpl;
import patmal.workshops.student.impl.model.WorkshopImpl;

import java.util.List;

/**
 * The only place that stores and finds the data of the system, and the one
 * that hands out the ids of workshops and teams. The managers depend on this
 * interface only, so the way the data is kept can be replaced without
 * changing them.
 *
 * A find method returns null when nothing is stored under the given key. A
 * findAll method returns the objects in the order they were saved, as a list
 * the caller is free to change. A delete method only forgets the object
 * itself: what else has to change with it is a rule, and belongs to the
 * managers.
 */
interface RepositoryManager {

    void saveInstructor(InstructorImpl instructor);

    InstructorImpl findInstructor(String id);

    List<InstructorImpl> findAllInstructors();

    void saveStudent(StudentImpl student);

    StudentImpl findStudent(String id);

    List<StudentImpl> findAllStudents();

    /**
     * Hands out the id of the next workshop. Every call uses up one id, so it
     * is called only when the workshop is certain to be created.
     */
    int nextWorkshopId();

    void saveWorkshop(WorkshopImpl workshop);

    WorkshopImpl findWorkshop(Integer id);

    List<WorkshopImpl> findAllWorkshops();

    /**
     * Forgets the workshop that is stored under the id. Its id is not handed
     * out again.
     */
    void deleteWorkshop(Integer id);

    /**
     * Hands out the id of the next team. Every call uses up one id, so it is
     * called only after the team passed all of its checks.
     */
    int nextTeamId();

    void saveTeam(TeamImpl team);

    TeamImpl findTeam(Integer id);

    List<TeamImpl> findAllTeams();

    /**
     * Forgets the team that is stored under the id. Its id is not handed out
     * again.
     */
    void deleteTeam(Integer id);
}
