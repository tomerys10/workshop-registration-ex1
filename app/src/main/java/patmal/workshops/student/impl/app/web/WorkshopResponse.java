package patmal.workshops.student.impl.app.web;

/**
 * A workshop, as the API answers it. instructorId is null while the workshop
 * has no instructor.
 */
public record WorkshopResponse(Integer id, String name, String description, String instructorId) {
}
