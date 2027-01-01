package patmal.workshops.student.impl.app;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.core.env.Environment;
import patmal.workshops.api.logic.WorkshopSystem;
import patmal.workshops.api.model.Workshop;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The server starts: Spring Boot builds the container, finds the system of
 * the logic module in it, and the embedded web server answers. The test uses
 * a free port that the operating system chooses, so it does not disturb a
 * server that runs on port 8080.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class WorkshopServerApplicationTest {

    @Autowired
    private ApplicationContext context;

    @Autowired
    private WorkshopSystem system;

    @Autowired
    private Environment environment;

    @LocalServerPort
    private int port;

    @Test
    void theScanFindsExactlyOneSystemAndItWorks() {
        assertEquals(1, context.getBeansOfType(WorkshopSystem.class).size());

        Workshop workshop = system.createWorkshop("Java", "basics");

        assertSame(workshop, system.getWorkshop(workshop.getId()));
    }

    @Test
    void theSettingsOfTheRulesComeFromApplicationProperties() {
        // the environment knows nothing of the defaults in the code, so these come from the file
        assertEquals("1", environment.getProperty("team.min-students"));
        assertEquals("3", environment.getProperty("team.max-students"));
        assertEquals("5", environment.getProperty("instructor.max-students"));
        assertEquals("workshop-server", environment.getProperty("spring.application.name"));
        assertEquals(0, environment.getActiveProfiles().length);
    }

    @Test
    void anUnknownPathIsAProblemAnswer() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(
                URI.create("http://localhost:" + port + "/api/nothing-here")).GET().build();

        HttpResponse<String> response = HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(404, response.statusCode());
        assertTrue(response.headers().firstValue("Content-Type").orElse("")
                .startsWith("application/problem+json"), response.headers().toString());
        assertTrue(response.body().contains("\"status\":404"), response.body());
        assertTrue(response.body().contains("\"detail\""), response.body());
    }

    @Test
    void theWebServerAnswers() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(
                URI.create("http://localhost:" + port + "/actuator/health")).GET().build();

        HttpResponse<String> response = HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("\"status\":\"UP\""), response.body());
    }
}
