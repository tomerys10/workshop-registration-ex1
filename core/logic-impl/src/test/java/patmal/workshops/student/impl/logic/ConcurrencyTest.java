package patmal.workshops.student.impl.logic;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import patmal.workshops.api.logic.WorkshopSystem;
import patmal.workshops.api.model.Instructor;
import patmal.workshops.api.model.Workshop;
import patmal.workshops.student.impl.WorkshopConfig;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.IntConsumer;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Several threads use one system at the same time, as the requests of a web
 * server do. The operations of the system run one at a time, so the result
 * is the same as if the calls had come one after the other.
 */
class ConcurrencyTest {

    private static final int THREADS = 8;

    private AnnotationConfigApplicationContext context;
    private WorkshopSystem system;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigApplicationContext(WorkshopConfig.class);
        system = context.getBean(WorkshopSystem.class);
    }

    @AfterEach
    void tearDown() {
        context.close();
    }

    @Test
    void workshopsCreatedInParallelAllGetAnIdOfTheirOwn() throws Exception {
        int perThread = 500;

        inParallel(thread -> {
            for (int i = 0; i < perThread; i++) {
                system.createWorkshop("Workshop " + thread + "-" + i, null);
            }
        });

        List<Workshop> workshops = system.getWorkshops();
        Set<Integer> ids = new HashSet<>();
        for (Workshop workshop : workshops) {
            ids.add(workshop.getId());
        }
        assertEquals(THREADS * perThread, workshops.size());
        assertEquals(THREADS * perThread, ids.size());
    }

    @Test
    void theLimitOfAnInstructorHoldsWhenTeamsAreCreatedInParallel() throws Exception {
        int perThread = 25;
        Instructor dana = system.createInstructor("i1", "Dana", "dana@univ.edu");
        Workshop java = system.createWorkshop("Java", "basics");
        system.associateWorkshopWithInstructor(dana, java);
        for (int thread = 0; thread < THREADS; thread++) {
            for (int i = 0; i < perThread; i++) {
                String id = "s" + thread + "-" + i;
                system.createStudent(id, "Student " + id, id + "@students.edu");
            }
        }

        // every thread tries to put its own students, one by one, in teams of the same instructor
        inParallel(thread -> {
            for (int i = 0; i < perThread; i++) {
                try {
                    system.createTeam("Team " + thread + "-" + i, java, List.of("s" + thread + "-" + i));
                } catch (IllegalArgumentException expected) {
                    // the instructor is full
                }
            }
        });

        // exactly five got in, whichever threads they came from
        assertEquals(5, system.getTeams().size());
        assertEquals(5, system.getStudentsOfInstructor("i1").size());
        assertEquals(THREADS * perThread - 5, system.getFreeStudents().size());
    }

    /**
     * Runs the task on every thread at the same moment, and waits for all of
     * them. An exception of a task fails the test.
     */
    private static void inParallel(IntConsumer task) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<?>> running = new ArrayList<>();
            for (int thread = 0; thread < THREADS; thread++) {
                int number = thread;
                running.add(pool.submit(() -> {
                    start.await();
                    task.accept(number);
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> future : running) {
                future.get(30, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }
    }
}
