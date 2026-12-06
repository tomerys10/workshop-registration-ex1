package patmal.workshops.student.impl;

import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;

/**
 * Tells the Spring container how the system is built: the beans are found by
 * scanning the logic package, and the settings of the system are loaded from
 * application.properties.
 */
@Configuration
@ComponentScan("patmal.workshops.student.impl.logic")
@PropertySource("classpath:application.properties")
public class WorkshopConfig {
}
