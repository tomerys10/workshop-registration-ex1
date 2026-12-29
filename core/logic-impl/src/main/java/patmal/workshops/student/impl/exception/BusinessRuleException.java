package patmal.workshops.student.impl.exception;

/**
 * The request is well formed and names things that exist, but a rule of the
 * system forbids it: the size of a team, the limit on the students of an
 * instructor, or a team for a workshop that has no instructor.
 *
 * It is an IllegalArgumentException, as the API says of every invalid
 * operation, and its type tells which kind of failure it is.
 */
public class BusinessRuleException extends IllegalArgumentException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
