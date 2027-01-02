package patmal.workshops.student.impl.app.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import patmal.workshops.api.logic.WorkshopSystem;
import patmal.workshops.api.model.Student;
import patmal.workshops.student.impl.exception.ResourceNotFoundException;
import patmal.workshops.student.impl.model.StudentImpl;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

/**
 * The students of the API. The controller holds no rules: it checks that the
 * student it was asked for exists, calls the system, and turns the result
 * into an answer. Every failure is left to ApiExceptionHandler.
 *
 * The import of students from a CSV file is not implemented yet, so that
 * entry point answers 501.
 */
@RestController
@RequestMapping("/api/students")
public class StudentController {

    private final WorkshopSystem system;

    @Autowired
    StudentController(WorkshopSystem system) {
        this.system = system;
    }

    @PostMapping
    public ResponseEntity<StudentResponse> create(@Valid @RequestBody StudentCreate body) {
        Student student = system.createStudent(body.id(), body.name(), body.email());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(student.getId())
                .toUri();
        return ResponseEntity.created(location).body(Responses.student(student));
    }

    /**
     * free=true: only the students that are in no team. free=false: only the
     * students that are in a team. Absent: all the students.
     */
    @GetMapping
    public PageResponse<StudentResponse> list(@RequestParam(required = false) Boolean free) {
        List<Student> students;
        if (free == null) {
            students = system.getStudents();
        } else if (free) {
            students = system.getFreeStudents();
        } else {
            students = inATeam(system.getStudents());
        }
        return PageResponse.ofAll(Responses.students(students));
    }

    @GetMapping("/{id}")
    public StudentResponse get(@PathVariable String id) {
        return Responses.student(require(id));
    }

    @PutMapping("/{id}/preferences")
    public StudentResponse replacePreferences(
            @PathVariable String id, @Valid @RequestBody PreferencesUpdate body) {
        return Responses.student(system.updateStudentPreferences(id, body.workshopIds()));
    }

    @PostMapping("/import")
    public ResponseEntity<ProblemDetail> importStudents(HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_IMPLEMENTED, "Importing students from a CSV file is not implemented");
        problem.setInstance(URI.create(request.getRequestURI()));
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    /** The system answers null for an unknown id; the API answers 404. */
    private Student require(String id) {
        Student student = system.getStudent(id);
        if (student == null) {
            throw new ResourceNotFoundException("Student '" + id + "' does not exist");
        }
        return student;
    }

    private static List<Student> inATeam(List<Student> students) {
        List<Student> taken = new ArrayList<>();
        for (Student student : students) {
            if (((StudentImpl) student).getTeam() != null) {
                taken.add(student);
            }
        }
        return taken;
    }
}
