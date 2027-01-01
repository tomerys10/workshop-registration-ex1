package patmal.workshops.student.impl.app.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The body of a request that creates a workshop. The description is optional. */
public record WorkshopCreate(
        @NotBlank
        @Size(max = 100)
        String name,

        @Size(max = 500)
        String description) {
}
