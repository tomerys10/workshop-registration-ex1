package patmal.workshops.student.impl.exception;

/**
 * The request conflicts with data that exists: an id that is already taken,
 * or a student that is already in a team.
 *
 * It is an IllegalArgumentException, as the API says of every invalid
 * operation, and its type tells which kind of failure it is.
 */
public class ResourceConflictException extends IllegalArgumentException {

    public ResourceConflictException(String message) {
        super(message);
    }
}
