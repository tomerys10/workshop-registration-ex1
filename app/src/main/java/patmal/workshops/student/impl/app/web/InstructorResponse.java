package patmal.workshops.student.impl.app.web;

import java.util.List;

/** An instructor, as the API answers it. The workshops are named by their ids. */
public record InstructorResponse(String id, String name, String email, List<Integer> workshopIds) {
}
