package patmal.workshops.student.impl.app.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** The body of a request that sets the instructor of a workshop. */
public record InstructorAssociation(
        @NotBlank
        @Size(max = 50)
        @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "may contain only letters, digits, - and _")
        String instructorId) {
}
