package patmal.workshops.student.impl.model;

import patmal.workshops.api.model.Instructor;
import patmal.workshops.api.model.Student;
import patmal.workshops.api.model.Team;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * A student in the system. A student belongs to at most one team, and the
 * team name, instructor and team mates are all derived from that team.
 *
 * A student also has preferences: the ids of the workshops he or she would
 * like to join. They are a set, they are independent of the team, and they
 * are kept only here; the students that prefer a workshop are found by
 * asking the students.
 */
public class StudentImpl extends PersonBase implements Student {

    private Team team;
    private final Set<Integer> preferredWorkshopIds = new LinkedHashSet<>();

    public StudentImpl(String id, String name, String email) {
        super(id, name, email);
    }

    @Override
    public String getTeamName() {
        return team == null ? null : team.getName();
    }

    @Override
    public Instructor getInstructor() {
        if (team == null || team.getWorkshop() == null) {
            return null;
        }
        return team.getWorkshop().getInstructor();
    }

    @Override
    public List<Student> getTeamMates() {
        if (team == null) {
            return new ArrayList<>();
        }
        List<Student> mates = new ArrayList<>(team.getStudents());
        mates.remove(this);
        return mates;
    }

    /**
     * The workshops the student would like to join. The list is a copy, so
     * changing it does not change the student.
     */
    @Override
    public List<Integer> getPreferredWorkshopIds() {
        return new ArrayList<>(preferredWorkshopIds);
    }

    /** Replaces all the preferences of the student with the given ones. */
    public void setPreferredWorkshopIds(Collection<Integer> workshopIds) {
        preferredWorkshopIds.clear();
        preferredWorkshopIds.addAll(workshopIds);
    }

    public boolean prefersWorkshop(Integer workshopId) {
        return preferredWorkshopIds.contains(workshopId);
    }

    /**
     * Takes one workshop out of the preferences, and tells whether it was
     * among them.
     */
    public boolean removePreferredWorkshop(Integer workshopId) {
        return preferredWorkshopIds.remove(workshopId);
    }

    public Team getTeam() {
        return team;
    }

    public void setTeam(Team team) {
        this.team = team;
    }

    @Override
    public String toString() {
        return getId();
    }
}
