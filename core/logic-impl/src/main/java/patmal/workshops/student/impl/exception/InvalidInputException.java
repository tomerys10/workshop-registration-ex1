package patmal.workshops.student.impl.exception;

/**
 * The request itself is wrong, whatever the data of the system is: an
 * invalid e-mail address, a missing list, the same id twice in a list, or a
 * CSV file that does not have the expected form.
 *
 * It is an IllegalArgumentException, as the API says of every invalid
 * operation, and its type tells which kind of failure it is.
 */
public class InvalidInputException extends IllegalArgumentException {

    public InvalidInputException(String message) {
        super(message);
    }
}
