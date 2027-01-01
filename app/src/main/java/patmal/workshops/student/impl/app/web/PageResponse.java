package patmal.workshops.student.impl.app.web;

import java.util.List;

/**
 * The envelope of every list of the API: the elements of one page, and the
 * numbers that describe the page.
 *
 * In this part the server does not page and does not sort: every list is
 * answered with all of its elements as one page.
 */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

    /**
     * All the elements as one page: page 0, size the number of elements,
     * totalElements the same number, and totalPages 1 (0 for an empty list).
     * The list is copied, so a later change to it does not change the answer.
     */
    public static <T> PageResponse<T> ofAll(List<T> elements) {
        int count = elements.size();
        return new PageResponse<>(List.copyOf(elements), 0, count, count, count == 0 ? 0 : 1);
    }
}
