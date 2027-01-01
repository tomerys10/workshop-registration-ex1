package patmal.workshops.student.impl.app.web;

import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import patmal.workshops.api.logic.WorkshopSystem;
import patmal.workshops.api.model.Instructor;
import patmal.workshops.student.impl.exception.ResourceNotFoundException;

import java.net.URI;

/**
 * The instructors of the API. The controller holds no rules: it checks that
 * the instructor it was asked for exists, calls the system, and turns the
 * result into an answer. Every failure is left to ApiExceptionHandler.
 */
@RestController
@RequestMapping("/api/instructors")
public class InstructorController {

    private final WorkshopSystem system;

    @Autowired
    InstructorController(WorkshopSystem system) {
        this.system = system;
    }

    @PostMapping
    public ResponseEntity<InstructorResponse> create(@Valid @RequestBody InstructorCreate body) {
        Instructor instructor = system.createInstructor(body.id(), body.name(), body.email());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(instructor.getId())
                .toUri();
        return ResponseEntity.created(location).body(Responses.instructor(instructor));
    }

    @GetMapping
    public PageResponse<InstructorResponse> list() {
        return PageResponse.ofAll(Responses.instructors(system.getInstructors()));
    }

    @GetMapping("/{id}")
    public InstructorResponse get(@PathVariable String id) {
        return Responses.instructor(require(id));
    }

    @GetMapping("/{id}/students")
    public PageResponse<StudentResponse> students(@PathVariable String id) {
        require(id);
        return PageResponse.ofAll(Responses.students(system.getStudentsOfInstructor(id)));
    }

    /** The system answers null for an unknown id; the API answers 404. */
    private Instructor require(String id) {
        Instructor instructor = system.getInstructor(id);
        if (instructor == null) {
            throw new ResourceNotFoundException("Instructor '" + id + "' does not exist");
        }
        return instructor;
    }
}
