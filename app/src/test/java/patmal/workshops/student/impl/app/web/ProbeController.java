package patmal.workshops.student.impl.app.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import patmal.workshops.student.impl.exception.BusinessRuleException;
import patmal.workshops.student.impl.exception.InvalidInputException;
import patmal.workshops.student.impl.exception.ResourceConflictException;
import patmal.workshops.student.impl.exception.ResourceNotFoundException;

import java.util.List;

/**
 * A controller that only ErrorHandlingTest uses, to raise every kind of
 * failure. It lives in the test sources, so the server never has it.
 */
@RestController
class ProbeController {

    record Named(@NotBlank String name) {
    }

    @PostMapping("/probe/echo")
    Named echo(@Valid @RequestBody Named body) {
        return body;
    }

    @GetMapping("/probe/numbers/{id}")
    int number(@PathVariable int id) {
        return id;
    }

    @GetMapping("/probe/page")
    PageResponse<String> page() {
        return PageResponse.ofAll(List.of("a", "b"));
    }

    @GetMapping("/probe/not-found")
    void notFound() {
        throw new ResourceNotFoundException("Workshop 9 does not exist");
    }

    @GetMapping("/probe/conflict")
    void conflict() {
        throw new ResourceConflictException("A student with id 's1' already exists");
    }

    @GetMapping("/probe/rule")
    void rule() {
        throw new BusinessRuleException("A team has at most 3 students");
    }

    @GetMapping("/probe/invalid")
    void invalid() {
        throw new InvalidInputException("Invalid e-mail address");
    }

    @GetMapping("/probe/boom")
    void boom() {
        throw new IllegalStateException("secret internal state");
    }
}
