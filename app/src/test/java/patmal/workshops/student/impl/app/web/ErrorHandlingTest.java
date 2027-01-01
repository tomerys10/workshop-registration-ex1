package patmal.workshops.student.impl.app.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The error handling and the page envelope, tested through a controller that
 * exists only for this test: the real controllers are written in the next
 * steps. Every error answer is application/problem+json with title, status
 * and detail.
 */
@WebMvcTest(controllers = ProbeController.class)
@Import(ApiExceptionHandler.class)
class ErrorHandlingTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper mapper;

    @Test
    void eachKindOfFailureOfTheLogicHasItsStatus() throws Exception {
        assertProblem(get("/probe/not-found"), 404, "Not Found", "Workshop 9 does not exist");
        assertProblem(get("/probe/conflict"), 409, "Conflict", "A student with id 's1' already exists");
        assertProblem(get("/probe/rule"), 422, "Unprocessable Entity", "A team has at most 3 students");
        assertProblem(get("/probe/invalid"), 400, "Bad Request", "Invalid e-mail address");
    }

    @Test
    void anUnexpectedFailureIsAProblemWithoutInternalDetails() throws Exception {
        JsonNode body = assertProblem(get("/probe/boom"), 500, "Internal Server Error",
                "The server could not handle the request");
        assertFalse(body.toString().contains("secret"), body.toString());
    }

    @Test
    void aValidationFailureIs400AndListsTheFieldsThatAreWrong() throws Exception {
        MvcResult result = mvc.perform(post("/probe/echo")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andReturn();

        JsonNode body = problem(result, 400, "Bad Request", "The request is not valid");
        assertEquals(1, body.get("errors").size());
        assertEquals("name", body.get("errors").get(0).get("field").asText());
        assertFalse(body.get("errors").get(0).get("message").asText().isBlank());
    }

    @Test
    void aValidBodyIsAccepted() throws Exception {
        MvcResult result = mvc.perform(post("/probe/echo")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Java\"}"))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals("Java", mapper.readTree(result.getResponse().getContentAsString()).get("name").asText());
    }

    @Test
    void malformedJsonIs400() throws Exception {
        assertProblem(post("/probe/echo").contentType(MediaType.APPLICATION_JSON).content("{ this is not json"),
                400, "Bad Request", null);
    }

    @Test
    void aFieldThatTheRequestDoesNotKnowIs400() throws Exception {
        assertProblem(post("/probe/echo").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Java\",\"colour\":\"red\"}"), 400, "Bad Request", null);
    }

    @Test
    void aValueOfTheWrongTypeInThePathIs400() throws Exception {
        assertProblem(get("/probe/numbers/abc"), 400, "Bad Request", null);
    }

    @Test
    void anUnknownPathIs404() throws Exception {
        assertProblem(get("/probe/nothing-here"), 404, "Not Found", null);
    }

    @Test
    void aWrongMethodIs405() throws Exception {
        assertProblem(post("/probe/numbers/1"), 405, "Method Not Allowed", null);
    }

    @Test
    void aListIsAnsweredInThePageEnvelope() throws Exception {
        JsonNode body = mapper.readTree(mvc.perform(get("/probe/page"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());

        assertEquals(2, body.get("content").size());
        assertEquals("a", body.get("content").get(0).asText());
        assertEquals(0, body.get("page").asInt());
        assertEquals(2, body.get("size").asInt());
        assertEquals(2, body.get("totalElements").asLong());
        assertEquals(1, body.get("totalPages").asInt());
    }

    @Test
    void anEmptyListIsOnePageWithNoPages() {
        PageResponse<String> empty = PageResponse.ofAll(List.of());

        assertTrue(empty.content().isEmpty());
        assertEquals(0, empty.page());
        assertEquals(0, empty.size());
        assertEquals(0, empty.totalElements());
        assertEquals(0, empty.totalPages());
    }

    @Test
    void theElementsOfAPageAreACopy() {
        List<String> elements = new java.util.ArrayList<>(List.of("a"));
        PageResponse<String> page = PageResponse.ofAll(elements);

        elements.add("b");

        assertEquals(List.of("a"), page.content());
    }

    /**
     * Sends the request, and checks that the answer is a problem of the given
     * status with a title and a detail. When a detail is given, it must be
     * that one. Returns the body.
     */
    private JsonNode assertProblem(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
            int status, String title, String detail) throws Exception {
        MvcResult result = mvc.perform(request).andExpect(status().is(status)).andReturn();
        return problem(result, status, title, detail);
    }

    private JsonNode problem(MvcResult result, int status, String title) throws Exception {
        return problem(result, status, title, null);
    }

    private JsonNode problem(MvcResult result, int status, String title, String detail) throws Exception {
        String contentType = result.getResponse().getContentType();
        assertTrue(contentType != null && contentType.startsWith("application/problem+json"), contentType);

        JsonNode body = mapper.readTree(result.getResponse().getContentAsString());
        assertEquals(status, body.get("status").asInt(), body.toString());
        assertEquals(title, body.get("title").asText(), body.toString());
        assertTrue(body.hasNonNull("detail") && !body.get("detail").asText().isBlank(), body.toString());
        if (detail != null) {
            assertEquals(detail, body.get("detail").asText(), body.toString());
        }
        return body;
    }
}
