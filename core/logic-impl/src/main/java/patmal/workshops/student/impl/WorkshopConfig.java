package patmal.workshops.student.impl;

import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;

/**
 * Tells the Spring container how the system is built: the beans are found by
 * scanning the logic package.
 *
 * The settings of the system belong to the application that uses the logic,
 * and not to this module: the server keeps them in its application.properties,
 * which Spring Boot loads. A container that is started without Spring Boot,
 * as the bridge does, reads the same file here when there is one on the
 * classpath. When there is none the defaults of the @Value expressions are
 * used, so the logic works without the file.
 */
@Configuration
@ComponentScan("patmal.workshops.student.impl.logic")
@PropertySource(value = "classpath:application.properties", ignoreResourceNotFound = true)
public class WorkshopConfig {
}
