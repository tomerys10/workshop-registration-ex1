package patmal.workshops.student.impl.app.web;

import patmal.workshops.api.model.Instructor;
import patmal.workshops.api.model.Student;
import patmal.workshops.api.model.Team;
import patmal.workshops.api.model.Workshop;
import patmal.workshops.student.impl.model.StudentImpl;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns the objects of the system into the answers of the API. The objects
 * refer to each other, and an answer names the other objects by their ids
 * only, so no answer contains a cycle.
 */
final class Responses {

    private Responses() {
    }

    static InstructorResponse instructor(Instructor instructor) {
        List<Integer> workshopIds = new ArrayList<>();
        for (Workshop workshop : instructor.getWorkshops()) {
            workshopIds.add(workshop.getId());
        }
        return new InstructorResponse(instructor.getId(), instructor.getName(), instructor.getEmail(), workshopIds);
    }

    static WorkshopResponse workshop(Workshop workshop) {
        Instructor instructor = workshop.getInstructor();
        return new WorkshopResponse(workshop.getId(), workshop.getName(), workshop.getDescription(),
                instructor == null ? null : instructor.getId());
    }

    static StudentResponse student(Student student) {
        // the API of the model gives the name of the team, and the id is read from the team itself
        Team team = ((StudentImpl) student).getTeam();
        Instructor instructor = student.getInstructor();
        List<String> teamMateIds = new ArrayList<>();
        for (Student mate : student.getTeamMates()) {
            teamMateIds.add(mate.getId());
        }
        return new StudentResponse(
                student.getId(),
                student.getName(),
                student.getEmail(),
                team == null ? null : team.getId(),
                student.getTeamName(),
                instructor == null ? null : instructor.getId(),
                teamMateIds,
                student.getPreferredWorkshopIds());
    }

    static List<InstructorResponse> instructors(List<Instructor> instructors) {
        List<InstructorResponse> result = new ArrayList<>();
        for (Instructor instructor : instructors) {
            result.add(instructor(instructor));
        }
        return result;
    }

    static List<WorkshopResponse> workshops(List<Workshop> workshops) {
        List<WorkshopResponse> result = new ArrayList<>();
        for (Workshop workshop : workshops) {
            result.add(workshop(workshop));
        }
        return result;
    }

    static List<StudentResponse> students(List<Student> students) {
        List<StudentResponse> result = new ArrayList<>();
        for (Student student : students) {
            result.add(student(student));
        }
        return result;
    }
}
