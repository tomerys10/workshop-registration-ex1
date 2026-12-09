# Workshop Registration System

![Workshop Registration System](docs/workshop-diagram.jpg)

A registry for university workshops: instructors teach workshops, students
form teams, and every team takes part in one workshop. The system lives
entirely in memory and is used through a single Java entry point,
`WorkshopSystem`.

The project grows over a series of exercises. It started as a plain Java
implementation of a given API, became a multi-module Maven build with
external libraries, JSON export, CSV import and a runnable command line
application, and is now put together by the Spring container. Each stage is
marked by a git tag: `EX1-Vanilla` for the first, `EX2-Maven-Evolution` for
the second and `EX3-Spring-Evolution` for the current one.

---

## Part 1 – The core system

The first exercise defined the domain through a set of interfaces that were
given as jars and could not be changed: `Person`, `Instructor`, `Student`,
`Workshop`, `Team`, and the `WorkshopSystem` that creates and queries all of
them. The task was to implement those interfaces with nothing but plain Java:
no build tool, no frameworks and no external libraries.

### The domain

Four kinds of objects take part in the system. An **instructor** teaches
workshops; one instructor may teach several, or none yet. A **workshop** is a
course given by an instructor, and teams register to it. A **team** is a group
of students who take one workshop together. A **student** belongs to at most
one team; a student who is not in any team is called a *free student*.

```text
Instructor 1 ---- * Workshop 1 ---- * Team 1 ---- 1..* Student
```

Because a team belongs to a workshop and a workshop belongs to an instructor,
the system can answer, for any student, which team they are in, who their
team mates are and who their instructor is, without ever storing those facts
twice.

### How it was designed

The guiding idea was that every fact lives in exactly one place. A student
stores only a reference to its team; its team name, its instructor and its
team mates are computed from that team each time they are asked for. If a
workshop gets an instructor after its teams were formed, its students
immediately report the right instructor, because there is no copy that could
fall out of date.

The second idea was that a rejected operation must leave no trace. Every
request is validated completely before anything changes. When a team is
created, all of its members are checked first: each one has to exist, appear
only once in the request and still be free. Only when every member passes is
the team created and are the students moved into it. A request such as
`createTeam("Alpha", workshop, ["s7", "s99"])`, where `s99` does not exist, is
rejected and `s7` stays exactly as it was. The same rule protects the running
ids of workshops and teams: a counter moves forward only after an operation
has fully succeeded, so a failed call never consumes an id.

Relations are kept consistent from both sides. Associating a workshop with an
instructor updates the workshop and the instructor's list of workshops
together, and if the workshop already had another instructor, it is first
removed from that instructor's list. Workshops compare by their id
(`equals` and `hashCode` are based on it), so associating the same workshop
twice does not duplicate it, and looking up the students of a workshop finds
every team whose workshop has that id.

Everything handed out to callers is a copy. Lists returned by the system
cannot be used to change its state, are never `null`, and never contain the
same object twice. Lookups by an unknown key return `null` for a single object
and an empty list for a collection.

### What the system offers

| Method | What it does |
|---|---|
| `createInstructor(id, name, email)` | Registers an instructor with a caller-supplied id |
| `createStudent(id, name, email)` | Registers a student with a caller-supplied id; the student starts free |
| `createWorkshop(name, description)` | Creates a workshop with the next workshop id (1, 2, 3, ...) |
| `associateWorkshopWithInstructor(instructor, workshop)` | Makes the instructor the teacher of the workshop |
| `createTeam(name, workshop, memberIds)` | Creates a team with the next team id and puts the listed students in it |
| `getInstructors()` / `getInstructor(id)` | All instructors / one instructor |
| `getStudents()` / `getStudent(id)` | All students / one student |
| `getWorkshops()` / `getWorkshop(id)` | All workshops / one workshop |
| `getTeams()` / `getTeam(id)` | All teams / one team |
| `getFreeStudents()` | The students that are not in any team |
| `getStudentsOfInstructor(id)` | The students in any team of any workshop taught by that instructor |
| `getStudentsOfWorkshop(id)` | The students in any team of that workshop |

A student can also describe itself: `getTeamName()`, `getInstructor()` and
`getTeamMates()`, which never includes the student. For a free student these
return `null`, `null` and an empty list.

---

## Part 2 – Evolving into a Maven project

The second exercise kept the same system and changed everything around it.
The plain project became a professional multi-module Maven build, the system
gained capabilities that call for real libraries, and the whole thing is now
packaged as one jar that runs with `java -jar`. A second version of the given
API added four methods for getting data in and out of the system through
files, and a new rule: a person can no longer be created with an invalid
e-mail address.

### The module structure

The build has two levels of aggregation and a three-level inheritance chain.
The root pom lists `core` and `app` as its modules and is the parent of both.
`core` is itself both an aggregator and a parent: it lists the two
implementation modules and passes the shared configuration down to them. One
command in the root folder builds every module, in the order their
dependencies require.

```mermaid
flowchart TD
    subgraph root["root - workshop-registration (aggregator + parent)"]
        subgraph core["core (aggregator + parent)"]
            MI["model-impl<br/>model classes"]
            LI["logic-impl<br/>WorkshopSystemImpl + managers"]
        end
        APP["app<br/>Main + uber jar workshop-cli.jar"]
    end

    MODEL_API(["model 2.0 (given API)"])
    LOGIC_API(["logic 2.0 (given API)"])
    TESTER(["workshop-tester 3.0 (given)"])

    MI --> MODEL_API
    LI --> MI
    LI --> MODEL_API
    LI --> LOGIC_API
    APP --> LI
    APP -. "test scope (verify phase)" .-> TESTER
```

`model-impl` holds the implementations of the model interfaces and depends
only on the model API. `logic-impl` holds the `WorkshopSystem` implementation;
it needs both API jars, because the logic interfaces are written in terms of
the model interfaces, and it depends on `model-impl`. `app` holds the command
line application and builds the final jar.

Every version is written exactly once. Library versions, the API version and
the tester version are properties in the root pom, and the root
`dependencyManagement` declares every third-party library, the API jars and
the project's own modules. A child pom names the dependencies it uses and
never repeats a version, so upgrading a library is a one-line change. The
Java level (25) and the source encoding (UTF-8) are set in the same place and
inherited by every module.

### A thinner entry point

As the system grew, a single class holding all of the logic would have become
hard to follow. `WorkshopSystemImpl` became a thin facade that delegates every
call to the class that owns that area: `InstructorManager`, `StudentManager`,
`WorkshopManager` and `TeamManager` for the rules of each area, and
`JsonExporter` and `CsvImporter` for the file formats. At this stage the
facade still created the managers itself and each manager kept its own
objects; Part 3 changes both.

### New capabilities and the libraries behind them

Every new capability is implemented with a library chosen for it, declared in
the root pom and added only to the module that needs it.

```mermaid
flowchart LR
    LI["logic-impl"]
    APP["app"]

    CV(["commons-validator<br/>e-mail validation"])
    L4JAPI(["log4j-api<br/>logging calls"])
    JACKSON(["jackson-databind<br/>JSON export"])
    CSV(["commons-csv<br/>CSV import"])
    L4JCORE(["log4j-core<br/>runtime only + log4j2.xml"])

    LI --> CV
    LI --> L4JAPI
    LI --> JACKSON
    LI --> CSV
    APP --> L4JCORE
```

**E-mail validation.** Instructors and students are now created only with a
valid e-mail address. Instead of a hand-written regular expression, the check
uses the e-mail validator of Apache Commons Validator. An invalid or missing
address is rejected with an `IllegalArgumentException` before anything is
stored, so the same id can be used again with a valid address.

**Logging.** The system logs what happens to it with Log4j 2: every creation
at `info` level and every rejected operation at `warn` level, with the reason.
The logic module depends only on the Log4j API; the implementation and its
configuration file, `log4j2.xml`, belong to the application, which decides
how and where messages are written.

**JSON export.** Three methods write the state of the system as JSON, each
starting from a different point of view: from the instructors down to their
workshops, teams and students; from every student up to its team, workshop
and instructor; and from every team to its students and its workshop. The
documents are built with Jackson as trees, in creation order and in UTF-8.
The model itself is full of cycles (a student knows its team and a team knows
its students), so each document is shaped by hand to avoid them: inside a
team, students appear with their own details only, never with their team
again. A relation that does not exist is written as `null`.

```json
[ {
  "id": "s1", "name": "Alice Cohen", "email": "alice@students.edu",
  "team": {
    "id": 1, "name": "Alpha", "studentIds": [ "s1", "s2", "s3" ],
    "workshop": {
      "id": 1, "name": "Java Workshop", "description": "From objects to streams",
      "instructor": { "id": "i1", "name": "Dana Levi", "email": "dana.levi@univ.edu" }
    }
  }
},
{ "id": "s4", "name": "David Peretz", "email": "david@students.edu", "team": null } ]
```

**CSV import.** Students can be registered from a UTF-8 CSV file with the
header `id,name,email`, read with Apache Commons CSV so that quoted values,
such as a name containing a comma, are handled correctly. Each line is
registered exactly as if `createStudent` had been called, in file order; the
import stops at the first rejected line and keeps the students registered
before it.

| Library | Module | Scope | Role |
|---|---|---|---|
| commons-validator | `logic-impl` | compile | E-mail validation |
| log4j-api | `logic-impl` | compile | Logging calls |
| log4j-core | `app` | runtime | Logging implementation, configured by `log4j2.xml` |
| jackson-databind | `logic-impl` | compile | Building and writing the JSON documents |
| commons-csv | `logic-impl` | compile | Reading the CSV import |
| JUnit Jupiter | `model-impl`, `logic-impl` | test | Unit tests |
| workshop-tester | `app` | test | The course tester, run by the build |

### The application and the runnable jar

The `app` module is a small command line application, `workshop-cli`. It
creates an instructor with two workshops, loads the demo students from a CSV
file, forms a team and leaves one student free, then writes
`instructors.json`, `students.json` and `teams.json` to the current folder and
logs what it did.

The module builds a single jar, `workshop-cli.jar`, with the Maven Shade
plugin. It holds the application, the project's modules, the API classes and
every runtime library, and its manifest names the main class, so it runs with
`java -jar`. Test-only dependencies, the course tester among them, are left
out of it.

### Quality checks built into the build

The build checks itself on every run. Unit tests cover the model and the
logic: workshop equality by id, team mates that never include the student
himself, defensive copies, rejected operations that leave the system
untouched, atomic team creation and moving a workshop between instructors.
After the jar is packaged, the course tester runs against it in the `verify`
phase with the exec plugin, and a failing scenario fails the whole build. At
this stage the result was 15 of 15 scenarios and 201 of 201 checks.

---

## Part 3 – Moving to the Spring container

The third exercise changed how the system is put together, not what it does.
Until now the facade created its managers with `new` and wired them by hand.
Now the objects of the system are created, configured and connected by the
Spring container. Only Spring core is used: no Spring Boot and no database.
The exercise also added limits on teams, and these are settings of the
system rather than numbers written in the code.

### Three layers

```mermaid
flowchart TD
    FACADE["WorkshopSystemImpl<br/>facade: only delegates"]

    subgraph managers["managers: the rules"]
        IM["InstructorManager"]
        SM["StudentManager"]
        WM["WorkshopManager"]
        TM["TeamManager"]
        JE["JsonExporter"]
        CI["CsvImporter"]
    end

    REPO["RepositoryManager (interface)<br/>InMemoryRepositoryManager"]
    PROPS(["application.properties"])

    FACADE --> managers
    IM --> REPO
    SM --> REPO
    WM --> REPO
    TM --> REPO
    PROPS -. "@Value" .-> TM
```

The logic is organised in three layers, and each has one job.
`WorkshopSystemImpl` is the facade: it holds no rules and no data, and passes
every call to the manager that owns the area. The managers hold the rules:
validation, the limits and building the objects. There is one for
instructors, one for students, one for workshops and one for teams, and the
JSON export and the CSV import are managers as well. Below them is the
repository, the only place that stores and finds data, and the one that hands
out the ids of workshops and teams.

The repository is an interface, `RepositoryManager`, with one implementation
that keeps the data in maps in memory. The managers know only the interface,
so a later stage can replace the in-memory implementation with a database
without changing them.

### Beans and injection

The facade, the managers and the repository are Spring beans. The facade and
the managers are marked `@Component` and the repository `@Repository`, and
each one declares what it needs as constructor parameters, on a constructor
marked `@Autowired`. The container reads these constructors, creates the
beans in the right order and passes every one its dependencies, so none of
them is created with `new` anywhere in the code. The model classes
(`StudentImpl`, `TeamImpl` and the others) are not beans: they are plain
objects that the managers create when they are needed.

One configuration class, `WorkshopConfig`, tells the container how the system
is built. It is marked `@Configuration`, finds the beans by scanning the logic
package with `@ComponentScan`, and loads the settings file with
`@PropertySource`.

Spring joined the build the same way as every other library. The Spring
Framework BOM is imported into the root `dependencyManagement` with its
version in a property, so every Spring module has the same version, and
`logic-impl` names `spring-context` without a version. The
`jakarta.annotation-api` library supplies `@PostConstruct` and `@PreDestroy`.

### New rules and their settings

`createTeam` checks four new rules. A team has at least one student and at
most three. The students of one instructor, counted over all of that
instructor's workshops, are at most five; the limit is on students, not on
teams. And a team can register only to a workshop that already has an
instructor. As with every earlier rule, a team that breaks one of them is
rejected with an `IllegalArgumentException`, changes nothing and does not use
up a team id.

The three numbers are not written in the code. They are kept in
`application.properties`, in the resources of `logic-impl`:

```properties
team.min-students=1
team.max-students=3
instructor.max-students=5
```

`TeamManager` receives them through its constructor with `@Value`, for
example `@Value("${team.max-students:3}")`. Right after the bean is built, a
`@PostConstruct` method logs the settings that were read and checks that they
make sense. A minimum that is larger than the maximum, for example, stops the
container from starting, so the system never runs with limits that cannot be
kept. The rule that a workshop needs an instructor is fixed and is not a
setting.

### The bridge

Not every program that uses the system is a Spring program. The course tester
works with the API only, and it cannot create a bean with `new`, because the
dependencies of a bean are supplied by the container. `WorkshopSystemFactory`
is the bridge for such code: its static `create()` method starts a container
from `WorkshopConfig` and returns the `WorkshopSystem` bean as an ordinary API
object. Every call starts a new container, so every system has a repository
of its own and two systems never see each other's data. Nothing is kept in a
static field.

### The application

`Main` does not use the bridge. It starts the container itself with
`AnnotationConfigApplicationContext`, asks it for the `WorkshopSystem` bean
and runs the same demo as before. The container is opened in a
try-with-resources block, so it is closed when the demo ends. The log shows
the whole life of the container: the beans being created, the settings being
read and, from a `@PreDestroy` method in the repository, what the system held
at the moment the container closed.

```text
INFO  InMemoryRepositoryManager - Bean created: InMemoryRepositoryManager (empty in-memory repository)
INFO  TeamManager - Bean created: TeamManager
INFO  TeamManager - Settings read: team.min-students=1, team.max-students=3, instructor.max-students=5
INFO  WorkshopSystemImpl - Bean created: WorkshopSystemImpl (facade)
INFO  Main - Spring container started
...
INFO  TeamManager - Created team 1 ('Alpha') with 3 students
...
INFO  InMemoryRepositoryManager - Container closing: the repository held 4 students, 1 teams, 2 workshops and 1 instructors
INFO  Main - Spring container closed
```

### Overriding a setting from the command line

A setting can be changed for a single run without touching any file:

```
java -Dteam.max-students=2 -jar app/target/workshop-cli.jar
```

The team of the demo has three students, so with a maximum of two it is
rejected, and the run stops there with the exception of the rejected call:

```text
INFO  TeamManager - Settings read: team.min-students=1, team.max-students=2, instructor.max-students=5
WARN  TeamManager - Rejected team 'Alpha': A team has at most 2 students, but 3 were given
```

This works because Spring does not read a value straight from the file. It
asks its environment, which is an ordered list of property sources. The JVM
system properties, which is where every `-D` argument goes, and the
environment variables of the operating system are in that list from the
start, and `@PropertySource` adds `application.properties` after them. When
`${team.max-students:3}` is resolved, the sources are asked in order and the
first one that has the key wins. A `-D` value is therefore found before the
file, and the file before the default that is written in `@Value`.

### Quality checks

The unit tests now get their system from the container, and new ones cover
this stage: the size limits of a team, the limit of an instructor over
several workshops, a workshop without an instructor, settings that do not
make sense, and the independence of two systems created by the bridge. The
build runs version 3.0 of the course tester, which reaches the system only
through the bridge, and the result is 19 of 19 scenarios and 238 of 238
checks. Changing `team.max-students` to 4 in the properties file fails the
build, as it should.

---

## Building and running

### Installing the given API jars

The API jars are not published on Maven Central, so they have to be installed
into the local Maven repository (`~/.m2`) once on every computer, before the
first build. Run these commands from the folder that holds the jars:

```
mvn install:install-file -Dfile=model-2.0.jar -DgroupId=patmal.workshops -DartifactId=model -Dversion=2.0 -Dpackaging=jar
mvn install:install-file -Dfile=logic-2.0.jar -DgroupId=patmal.workshops -DartifactId=logic -Dversion=2.0 -Dpackaging=jar
mvn install:install-file -Dfile=workshop-tester-3.0.jar -DgroupId=patmal.workshops -DartifactId=workshop-tester -Dversion=3.0 -Dpackaging=jar
```

In PowerShell, wrap each `-D...` argument in quotes, for example
`"-DgroupId=patmal.workshops"`; otherwise PowerShell splits it at the dot.

### Building

From the root of the repository:

```
mvn clean install
```

This compiles every module, runs the unit tests, packages
`app/target/workshop-cli.jar` and runs the tester. A successful build ends
with `RESULT: ALL OK` followed by `BUILD SUCCESS`.

### Running the application

```
java -jar app/target/workshop-cli.jar
```

By default the demo students come from the `students.csv` bundled in the jar;
the path of another CSV file can be passed as an argument.

### Running the tester by hand

From a folder that holds both jars (on Linux and macOS use `:` instead of `;`):

```
java -cp "workshop-tester-3.0.jar;workshop-cli.jar" patmal.workshops.main.Main
```

---

## Project layout

| Module | Content |
|---|---|
| `core/model-impl` | `PersonBase`, `InstructorImpl`, `StudentImpl`, `WorkshopImpl`, `TeamImpl` |
| `core/logic-impl` | `WorkshopConfig`, `WorkshopSystemFactory`, `WorkshopSystemImpl`, the managers, `RepositoryManager` and its in-memory implementation, `Emails`, `application.properties` |
| `app` | `Main`, `log4j2.xml`, `students.csv`, and the `workshop-cli.jar` build |
| `docs` | Images used by this README |
