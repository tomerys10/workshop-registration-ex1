package patmal.workshops.student.impl.app.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The instructor and workshop entry points, against a running server. The
 * tests share one server and one system, so every test uses ids of its own.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class InstructorAndWorkshopApiTest {

    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper mapper;

    @Test
    void anInstructorIsCreatedWith201AndALocationAndCanBeReadBack() throws Exception {
        String id = newId("i");

        HttpResponse<String> created = post("/api/instructors", instructorJson(id, "Dana Levi", id + "@univ.edu"));

        assertEquals(201, created.statusCode(), created.body());
        assertEquals("/api/instructors/" + id, URI.create(created.headers().firstValue("Location").orElseThrow()).getPath());
        JsonNode body = json(created);
        assertEquals(id, body.get("id").asText());
        assertEquals("Dana Levi", body.get("name").asText());
        assertTrue(body.get("workshopIds").isArray());
        assertEquals(0, body.get("workshopIds").size());

        HttpResponse<String> read = get("/api/instructors/" + id);
        assertEquals(200, read.statusCode());
        assertEquals(id, json(read).get("id").asText());
    }

    @Test
    void aWorkshopIsCreatedWithoutAnInstructorAndGetsTheNextId() throws Exception {
        HttpResponse<String> created = post("/api/workshops", "{\"name\":\"Java\",\"description\":\"basics\"}");

        assertEquals(201, created.statusCode(), created.body());
        JsonNode body = json(created);
        int id = body.get("id").asInt();
        assertTrue(created.headers().firstValue("Location").orElse("").endsWith("/api/workshops/" + id));
        assertEquals("Java", body.get("name").asText());
        assertEquals("basics", body.get("description").asText());
        assertTrue(body.get("instructorId").isNull());
    }

    @Test
    void aWorkshopWithoutADescriptionIsAcceptedAndTheDescriptionIsNull() throws Exception {
        JsonNode body = json(post("/api/workshops", "{\"name\":\"Cloud\"}"));

        assertTrue(body.get("description").isNull());
        assertTrue(body.get("instructorId").isNull());
    }

    @Test
    void anInstructorCanBeSetOnAWorkshopAndCannotBeReplaced() throws Exception {
        String first = newId("i");
        String second = newId("i");
        post("/api/instructors", instructorJson(first, "Dana", first + "@univ.edu"));
        post("/api/instructors", instructorJson(second, "Noa", second + "@univ.edu"));
        int workshopId = json(post("/api/workshops", "{\"name\":\"Java\"}")).get("id").asInt();

        HttpResponse<String> associated = put("/api/workshops/" + workshopId + "/instructor",
                "{\"instructorId\":\"" + first + "\"}");
        assertEquals(200, associated.statusCode(), associated.body());
        assertEquals(first, json(associated).get("instructorId").asText());
        assertEquals(workshopId, json(get("/api/instructors/" + first)).get("workshopIds").get(0).asInt());

        HttpResponse<String> replaced = put("/api/workshops/" + workshopId + "/instructor",
                "{\"instructorId\":\"" + second + "\"}");
        assertProblem(replaced, 409);
        assertEquals(first, json(get("/api/workshops/" + workshopId)).get("instructorId").asText());
    }

    @Test
    void theStudentsOfAnInstructorAndOfAWorkshopStartEmpty() throws Exception {
        String instructorId = newId("i");
        post("/api/instructors", instructorJson(instructorId, "Dana", instructorId + "@univ.edu"));
        int workshopId = json(post("/api/workshops", "{\"name\":\"Java\"}")).get("id").asInt();

        assertEmptyPage(get("/api/instructors/" + instructorId + "/students"));
        assertEmptyPage(get("/api/workshops/" + workshopId + "/students"));
        assertEmptyPage(get("/api/workshops/" + workshopId + "/interested-students"));
    }

    @Test
    void listsAreAnsweredInThePageEnvelope() throws Exception {
        post("/api/instructors", instructorJson(newId("i"), "Dana", "dana-" + newId("m") + "@univ.edu"));

        JsonNode page = json(get("/api/instructors"));
        assertTrue(page.get("content").isArray());
        assertEquals(0, page.get("page").asInt());
        assertEquals(page.get("content").size(), page.get("size").asInt());
        assertEquals(page.get("content").size(), page.get("totalElements").asInt());
        assertEquals(page.get("content").isEmpty() ? 0 : 1, page.get("totalPages").asInt());

        JsonNode workshops = json(get("/api/workshops"));
        assertTrue(workshops.get("content").isArray());
        assertEquals(0, workshops.get("page").asInt());
    }

    @Test
    void aWorkshopIsDeletedWith204AndIsGoneAfterwards() throws Exception {
        int id = json(post("/api/workshops", "{\"name\":\"Temp\"}")).get("id").asInt();

        HttpResponse<String> deleted = delete("/api/workshops/" + id);
        assertEquals(204, deleted.statusCode());
        assertTrue(deleted.body() == null || deleted.body().isEmpty());

        assertProblem(get("/api/workshops/" + id), 404);
        assertProblem(delete("/api/workshops/" + id), 404);
    }

    @Test
    void unknownIdsAre404() throws Exception {
        assertProblem(get("/api/instructors/nobody"), 404);
        assertProblem(get("/api/instructors/nobody/students"), 404);
        assertProblem(get("/api/workshops/999999"), 404);
        assertProblem(get("/api/workshops/999999/students"), 404);
        assertProblem(get("/api/workshops/999999/interested-students"), 404);
        assertProblem(delete("/api/workshops/999999"), 404);

        int workshopId = json(post("/api/workshops", "{\"name\":\"Java\"}")).get("id").asInt();
        assertProblem(put("/api/workshops/" + workshopId + "/instructor", "{\"instructorId\":\"nobody\"}"), 404);
        assertProblem(put("/api/workshops/999999/instructor", "{\"instructorId\":\"nobody\"}"), 404);
    }

    @Test
    void aTakenInstructorIdIs409AndTheFirstInstructorStays() throws Exception {
        String id = newId("i");
        post("/api/instructors", instructorJson(id, "Dana", id + "@univ.edu"));

        assertProblem(post("/api/instructors", instructorJson(id, "Other", "other-" + id + "@univ.edu")), 409);
        assertEquals("Dana", json(get("/api/instructors/" + id)).get("name").asText());
    }

    @Test
    void wrongRequestsAre400() throws Exception {
        assertProblem(post("/api/instructors", "{ this is not json"), 400);
        assertProblem(post("/api/instructors", "{\"name\":\"Dana\",\"email\":\"dana@univ.edu\"}"), 400);
        assertProblem(post("/api/instructors", instructorJson(newId("i"), "  ", "dana@univ.edu")), 400);
        assertProblem(post("/api/instructors", instructorJson("bad id", "Dana", "dana@univ.edu")), 400);
        assertProblem(post("/api/instructors", instructorJson(newId("i"), "Dana", "not-an-email")), 400);
        assertProblem(post("/api/instructors",
                "{\"id\":\"" + newId("i") + "\",\"name\":\"Dana\",\"email\":\"dana@univ.edu\",\"colour\":\"red\"}"), 400);
        assertProblem(post("/api/workshops", "{\"name\":\"\"}"), 400);
        assertProblem(get("/api/workshops/abc"), 400);

        int workshopId = json(post("/api/workshops", "{\"name\":\"Java\"}")).get("id").asInt();
        assertProblem(put("/api/workshops/" + workshopId + "/instructor", "{}"), 400);
    }

    @Test
    void aFailedCreationDoesNotUseUpAWorkshopId() throws Exception {
        int before = json(post("/api/workshops", "{\"name\":\"Before\"}")).get("id").asInt();
        assertProblem(post("/api/workshops", "{\"name\":\"\"}"), 400);
        int after = json(post("/api/workshops", "{\"name\":\"After\"}")).get("id").asInt();
        assertEquals(before + 1, after);
    }

    private void assertEmptyPage(HttpResponse<String> response) throws Exception {
        assertEquals(200, response.statusCode(), response.body());
        JsonNode page = json(response);
        assertEquals(0, page.get("content").size());
        assertEquals(0, page.get("page").asInt());
        assertEquals(0, page.get("totalElements").asInt());
        assertEquals(0, page.get("totalPages").asInt());
    }

    private void assertProblem(HttpResponse<String> response, int status) throws Exception {
        assertEquals(status, response.statusCode(), response.body());
        assertTrue(response.headers().firstValue("Content-Type").orElse("").startsWith("application/problem+json"),
                response.headers().toString());
        JsonNode body = json(response);
        assertEquals(status, body.get("status").asInt(), response.body());
        assertFalse(body.get("title").asText().isBlank());
        assertFalse(body.get("detail").asText().isBlank());
    }

    private JsonNode json(HttpResponse<String> response) throws Exception {
        return mapper.readTree(response.body());
    }

    private HttpResponse<String> get(String path) throws Exception {
        return send(HttpRequest.newBuilder(uri(path)).GET());
    }

    private HttpResponse<String> delete(String path) throws Exception {
        return send(HttpRequest.newBuilder(uri(path)).DELETE());
    }

    private HttpResponse<String> post(String path, String body) throws Exception {
        return send(HttpRequest.newBuilder(uri(path))
                .header("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                .POST(HttpRequest.BodyPublishers.ofString(body)));
    }

    private HttpResponse<String> put(String path, String body) throws Exception {
        return send(HttpRequest.newBuilder(uri(path))
                .header("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                .PUT(HttpRequest.BodyPublishers.ofString(body)));
    }

    private HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private static String instructorJson(String id, String name, String email) {
        return "{\"id\":\"" + id + "\",\"name\":\"" + name + "\",\"email\":\"" + email + "\"}";
    }

    /** An id that no other test uses, made only of characters the API allows. */
    private static String newId(String prefix) {
        return prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }
}
