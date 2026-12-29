package patmal.workshops.student.impl.exception;

/**
 * An id names something that does not exist: an unknown student, workshop,
 * team or instructor, wherever the id was given.
 *
 * It is an IllegalArgumentException, as the API says of every invalid
 * operation, and its type tells which kind of failure it is.
 */
public class ResourceNotFoundException extends IllegalArgumentException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
