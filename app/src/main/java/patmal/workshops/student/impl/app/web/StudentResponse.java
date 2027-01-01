package patmal.workshops.student.impl.app.web;

import java.util.List;

/**
 * A student, as the API answers it. The team, the instructor and the team
 * mates are named by their ids. For a free student teamId, teamName and
 * instructorId are null, and teamMateIds is empty.
 */
public record StudentResponse(
        String id,
        String name,
        String email,
        Integer teamId,
        String teamName,
        String instructorId,
        List<String> teamMateIds,
        List<Integer> preferredWorkshopIds) {
}
