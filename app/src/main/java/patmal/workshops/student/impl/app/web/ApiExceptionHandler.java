package patmal.workshops.student.impl.app.web;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.Nullable;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import patmal.workshops.student.impl.exception.BusinessRuleException;
import patmal.workshops.student.impl.exception.InvalidInputException;
import patmal.workshops.student.impl.exception.ResourceConflictException;
import patmal.workshops.student.impl.exception.ResourceNotFoundException;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

/**
 * The one place that turns exceptions into answers. The controllers do not
 * catch anything: every exception ends up here, and the answer is a
 * ProblemDetail (RFC 7807, application/problem+json) with at least title,
 * status and detail.
 *
 * The exceptions of the logic tell which kind of failure they are, and each
 * kind has its HTTP status. The exceptions that Spring MVC raises by itself
 * (malformed JSON, a wrong type, an unknown path, a wrong method, a
 * validation failure) arrive through ResponseEntityExceptionHandler, and are
 * given a detail that says what went wrong.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LogManager.getLogger(ApiExceptionHandler.class);

    /** One field that is wrong, in the errors array of a validation failure. */
    public record FieldProblem(String field, String message) {
    }

    @ExceptionHandler(InvalidInputException.class)
    public ProblemDetail invalidInput(InvalidInputException e, WebRequest request) {
        return problem(HttpStatus.BAD_REQUEST, e.getMessage(), request);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail notFound(ResourceNotFoundException e, WebRequest request) {
        return problem(HttpStatus.NOT_FOUND, e.getMessage(), request);
    }

    @ExceptionHandler(ResourceConflictException.class)
    public ProblemDetail conflict(ResourceConflictException e, WebRequest request) {
        return problem(HttpStatus.CONFLICT, e.getMessage(), request);
    }

    @ExceptionHandler(BusinessRuleException.class)
    public ProblemDetail ruleViolation(BusinessRuleException e, WebRequest request) {
        return problem(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage(), request);
    }

    /**
     * Anything that was not expected. The caller gets a problem answer with
     * no internal details, and the details go to the log.
     */
    @ExceptionHandler(Exception.class)
    public ProblemDetail unexpected(Exception e, WebRequest request) {
        log.error("Unexpected failure while handling {}", path(request), e);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "The server could not handle the request", request);
    }

    /** A request that failed Bean Validation: every field that is wrong is listed. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldProblem> errors = new ArrayList<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            String message = error.getDefaultMessage() == null ? "is not valid" : error.getDefaultMessage();
            errors.add(new FieldProblem(error.getField(), message));
        }
        log.warn("Rejected request to {}: {} fields are not valid", path(request), errors.size());

        ProblemDetail body = problem(HttpStatus.BAD_REQUEST, "The request is not valid", request);
        body.setProperty("errors", errors);
        return handleExceptionInternal(ex, body, headers, status, request);
    }

    /**
     * Every other failure of Spring MVC. Its own detail is often empty or
     * technical, so it is completed with a sentence that says what went wrong.
     */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, @Nullable Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        HttpStatus status = HttpStatus.resolve(statusCode.value());
        if (body instanceof ProblemDetail problem && status != null) {
            if (problem.getDetail() == null || problem.getDetail().isBlank()
                    || problem.getDetail().equals(status.getReasonPhrase())) {
                problem.setDetail(describe(status));
            }
            if (problem.getInstance() == null) {
                problem.setInstance(URI.create(path(request)));
            }
            log.warn("Rejected request to {}: {} {}", path(request), status.value(), problem.getDetail());
        }
        return super.handleExceptionInternal(ex, body, headers, statusCode, request);
    }

    private static ProblemDetail problem(HttpStatus status, String detail, WebRequest request) {
        if (status.is4xxClientError()) {
            log.warn("Rejected request to {}: {} {}", path(request), status.value(), detail);
        }
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setInstance(URI.create(path(request)));
        return problem;
    }

    private static String describe(HttpStatus status) {
        return switch (status) {
            case BAD_REQUEST -> "The request could not be read: it may be malformed, or hold a value of the wrong type";
            case NOT_FOUND -> "There is nothing at this path";
            case METHOD_NOT_ALLOWED -> "This path does not support this HTTP method";
            case NOT_ACCEPTABLE -> "The server cannot answer in a format that the request accepts";
            case UNSUPPORTED_MEDIA_TYPE -> "The request must be sent as application/json";
            default -> status.getReasonPhrase();
        };
    }

    private static String path(WebRequest request) {
        return request instanceof ServletWebRequest servlet ? servlet.getRequest().getRequestURI() : "";
    }
}
