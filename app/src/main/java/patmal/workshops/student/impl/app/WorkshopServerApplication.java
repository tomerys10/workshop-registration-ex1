package patmal.workshops.student.impl.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * workshop-server: the main class of the server. It starts Spring Boot, which
 * builds the container, configures what it finds on the classpath and starts
 * the embedded web server, so the application keeps running until it is
 * stopped.
 *
 * The scan starts at the base package of the project and not at the package
 * of this class, so that the facade, the managers and the repository, which
 * live in the logic module, are found as well.
 */
@SpringBootApplication(scanBasePackages = "patmal.workshops.student.impl")
public class WorkshopServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(WorkshopServerApplication.class, args);
    }
}
