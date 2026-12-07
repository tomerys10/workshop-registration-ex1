package patmal.workshops.student.impl;

import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import patmal.workshops.api.logic.WorkshopSystem;

/**
 * The bridge between Spring and code that knows nothing about Spring, such as
 * the course tester. The caller asks for a system and receives an ordinary
 * WorkshopSystem, with no Spring type in sight.
 *
 * Every call starts a new container from WorkshopConfig, so every system has
 * a repository of its own and two systems never see each other's data.
 * Nothing is kept in a static field.
 */
public final class WorkshopSystemFactory {

    private WorkshopSystemFactory() {
    }

    public static WorkshopSystem create() {
        AnnotationConfigApplicationContext context =
                new AnnotationConfigApplicationContext(WorkshopConfig.class);
        return context.getBean(WorkshopSystem.class);
    }
}
