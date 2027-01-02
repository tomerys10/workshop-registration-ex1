package patmal.workshops.student.impl.app.web;

import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * The body of a request that replaces the preferences of a student. The list
 * is required, and an empty list removes all the preferences. Whether the
 * same workshop appears twice is a rule of the system, checked there.
 */
public record PreferencesUpdate(@NotNull List<Integer> workshopIds) {
}
