package patmal.workshops.student.impl.app.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import patmal.workshops.api.logic.WorkshopSystem;
import patmal.workshops.api.model.Instructor;
import patmal.workshops.api.model.Workshop;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The student entry points, against a running server. The tests share one
 * server and one system, so every test uses ids of its own. A team is made
 * through the system itself, because the team entry points come later.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class StudentApiTest {

    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper mapper;

    @Autowired
    private WorkshopSystem system;

    @Test
    void aStudentIsCreatedFreeAndWithoutPreferences() throws Exception {
        String id = newId("s");

        HttpResponse<String> created = post("/api/students", studentJson(id, "Alice Cohen", id + "@students.edu"));

        assertEquals(201, created.statusCode(), created.body());
        assertEquals("/api/students/" + id,
                URI.create(created.headers().firstValue("Location").orElseThrow()).getPath());
        JsonNode body = json(created);
        assertEquals(id, body.get("id").asText());
        assertTrue(body.get("teamId").isNull());
        assertTrue(body.get("teamName").isNull());
        assertTrue(body.get("instructorId").isNull());
        assertEquals(0, body.get("teamMateIds").size());
        assertEquals(0, body.get("preferredWorkshopIds").size());

        JsonNode read = json(get("/api/students/" + id));
        assertEquals(id, read.get("id").asText());
        assertTrue(read.get("teamId").isNull());
    }

    @Test
    void theFreeFilterSplitsTheStudentsInATeamFromTheFreeOnes() throws Exception {
        String freeId = newId("s");
        String takenId = newId("s");
        post("/api/students", studentJson(freeId, "Free", freeId + "@students.edu"));
        post("/api/students", studentJson(takenId, "Taken", takenId + "@students.edu"));

        Instructor instructor = system.createInstructor(newId("i"), "Dana", "dana-" + newId("m") + "@univ.edu");
        Workshop workshop = system.createWorkshop("Java", "basics");
        system.associateWorkshopWithInstructor(instructor, workshop);
        var team = system.createTeam("Alpha", workshop, java.util.List.of(takenId));

        JsonNode taken = json(get("/api/students/" + takenId));
        assertEquals(team.getId(), taken.get("teamId").asInt());
        assertEquals("Alpha", taken.get("teamName").asText());
        assertEquals(instructor.getId(), taken.get("instructorId").asText());

        assertTrue(contains(json(get("/api/students?free=true")).get("content"), freeId));
        assertFalse(contains(json(get("/api/students?free=true")).get("content"), takenId));
        assertTrue(contains(json(get("/api/students?free=false")).get("content"), takenId));
        assertFalse(contains(json(get("/api/students?free=false")).get("content"), freeId));
        assertTrue(contains(json(get("/api/students")).get("content"), freeId));
        assertTrue(contains(json(get("/api/students")).get("content"), takenId));
    }

    @Test
    void preferencesAreReplacedAndAnEmptyListClearsThem() throws Exception {
        String id = newId("s");
        post("/api/students", studentJson(id, "Alice", id + "@students.edu"));
        int first = json(post("/api/workshops", "{\"name\":\"Java\"}")).get("id").asInt();
        int second = json(post("/api/workshops", "{\"name\":\"Spring\"}")).get("id").asInt();

        HttpResponse<String> updated = put("/api/students/" + id + "/preferences",
                "{\"workshopIds\":[" + first + "," + second + "]}");
        assertEquals(200, updated.statusCode(), updated.body());
        assertEquals(2, json(updated).get("preferredWorkshopIds").size());

        JsonNode interested = json(get("/api/workshops/" + first + "/interested-students"));
        assertTrue(contains(interested.get("content"), id));

        HttpResponse<String> cleared = put("/api/students/" + id + "/preferences", "{\"workshopIds\":[]}");
        assertEquals(200, cleared.statusCode(), cleared.body());
        assertEquals(0, json(cleared).get("preferredWorkshopIds").size());
    }

    @Test
    void aRejectedPreferenceChangeLeavesTheOldPreferences() throws Exception {
        String id = newId("s");
        post("/api/students", studentJson(id, "Alice", id + "@students.edu"));
        int workshopId = json(post("/api/workshops", "{\"name\":\"Java\"}")).get("id").asInt();
        put("/api/students/" + id + "/preferences", "{\"workshopIds\":[" + workshopId + "]}");

        assertProblem(put("/api/students/" + id + "/preferences",
                "{\"workshopIds\":[" + workshopId + "," + workshopId + "]}"), 400);
        assertProblem(put("/api/students/" + id + "/preferences", "{\"workshopIds\":[999999]}"), 404);
        assertProblem(put("/api/students/nobody/preferences", "{\"workshopIds\":[]}"), 404);
        assertProblem(put("/api/students/" + id + "/preferences", "{}"), 400);

        JsonNode student = json(get("/api/students/" + id));
        assertEquals(1, student.get("preferredWorkshopIds").size());
        assertEquals(workshopId, student.get("preferredWorkshopIds").get(0).asInt());
    }

    @Test
    void theImportEntryPointAnswers501() throws Exception {
        assertProblem(post("/api/students/import", "{}"), 501);
    }

    @Test
    void unknownStudentsAre404AndWrongRequestsAre400Or409() throws Exception {
        assertProblem(get("/api/students/nobody"), 404);

        String id = newId("s");
        post("/api/students", studentJson(id, "Alice", id + "@students.edu"));
        assertProblem(post("/api/students", studentJson(id, "Other", "other-" + id + "@students.edu")), 409);
        assertEquals("Alice", json(get("/api/students/" + id)).get("name").asText());

        assertProblem(post("/api/students", "{ this is not json"), 400);
        assertProblem(post("/api/students", "{\"id\":\"" + newId("s") + "\",\"name\":\"Alice\"}"), 400);
        assertProblem(post("/api/students", studentJson(newId("s"), "  ", "alice@students.edu")), 400);
        assertProblem(post("/api/students", studentJson("bad id", "Alice", "alice@students.edu")), 400);
        assertProblem(post("/api/students", studentJson(newId("s"), "Alice", "not-an-email")), 400);
        assertProblem(post("/api/students",
                "{\"id\":\"" + newId("s") + "\",\"name\":\"Alice\",\"email\":\"alice@students.edu\",\"age\":20}"), 400);
        assertProblem(get("/api/students?free=maybe"), 400);
    }

    private static boolean contains(JsonNode students, String id) {
        for (JsonNode student : students) {
            if (id.equals(student.get("id").asText())) {
                return true;
            }
        }
        return false;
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

    private static String studentJson(String id, String name, String email) {
        return "{\"id\":\"" + id + "\",\"name\":\"" + name + "\",\"email\":\"" + email + "\"}";
    }

    private static String newId(String prefix) {
        return prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }
}
