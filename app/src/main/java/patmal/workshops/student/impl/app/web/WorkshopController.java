package patmal.workshops.student.impl.app.web;

import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import patmal.workshops.api.logic.WorkshopSystem;
import patmal.workshops.api.model.Instructor;
import patmal.workshops.api.model.Workshop;
import patmal.workshops.student.impl.exception.ResourceNotFoundException;

import java.net.URI;

/**
 * The workshops of the API. The controller holds no rules: it checks that
 * the workshop, and the instructor it is given, exist, calls the system, and
 * turns the result into an answer. Every failure is left to
 * ApiExceptionHandler.
 */
@RestController
@RequestMapping("/api/workshops")
public class WorkshopController {

    private final WorkshopSystem system;

    @Autowired
    WorkshopController(WorkshopSystem system) {
        this.system = system;
    }

    @PostMapping
    public ResponseEntity<WorkshopResponse> create(@Valid @RequestBody WorkshopCreate body) {
        Workshop workshop = system.createWorkshop(body.name(), body.description());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(workshop.getId())
                .toUri();
        return ResponseEntity.created(location).body(Responses.workshop(workshop));
    }

    @GetMapping
    public PageResponse<WorkshopResponse> list() {
        return PageResponse.ofAll(Responses.workshops(system.getWorkshops()));
    }

    @GetMapping("/{id}")
    public WorkshopResponse get(@PathVariable Integer id) {
        return Responses.workshop(require(id));
    }

    @PutMapping("/{id}/instructor")
    public WorkshopResponse setInstructor(@PathVariable Integer id, @Valid @RequestBody InstructorAssociation body) {
        Workshop workshop = require(id);
        Instructor instructor = system.getInstructor(body.instructorId());
        if (instructor == null) {
            throw new ResourceNotFoundException("Instructor '" + body.instructorId() + "' does not exist");
        }
        system.associateWorkshopWithInstructor(instructor, workshop);
        return Responses.workshop(require(id));
    }

    @GetMapping("/{id}/students")
    public PageResponse<StudentResponse> students(@PathVariable Integer id) {
        require(id);
        return PageResponse.ofAll(Responses.students(system.getStudentsOfWorkshop(id)));
    }

    @GetMapping("/{id}/interested-students")
    public PageResponse<StudentResponse> interestedStudents(@PathVariable Integer id) {
        require(id);
        return PageResponse.ofAll(Responses.students(system.getStudentsInterestedInWorkshop(id)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Integer id) {
        system.deleteWorkshop(id);
        return ResponseEntity.noContent().build();
    }

    /** The system answers null for an unknown id; the API answers 404. */
    private Workshop require(Integer id) {
        Workshop workshop = system.getWorkshop(id);
        if (workshop == null) {
            throw new ResourceNotFoundException("Workshop " + id + " does not exist");
        }
        return workshop;
    }
}
