package com.nectarexchange.model;

import jakarta.persistence.*;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

@Entity
@Table(name = "learning_progress")
public class LearningProgress {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String userEmail;

    @Column(length = 500)
    private String completedDaysCsv = "";

    private int xpPoints = 0;

    public LearningProgress() {}

    public LearningProgress(String userEmail) {
        this.userEmail = userEmail;
    }

    public Set<Integer> getCompletedDays() {
        if (completedDaysCsv == null || completedDaysCsv.isBlank()) return new LinkedHashSet<>();
        return Arrays.stream(completedDaysCsv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(Integer::parseInt)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    public void markDayCompleted(int day) {
        Set<Integer> days = getCompletedDays();
        if (days.add(day)) {
            this.xpPoints += 100;
        }
        this.completedDaysCsv = days.stream().sorted().map(String::valueOf).collect(Collectors.joining(","));
    }

    public int getMasteryPercent() {
        int count = getCompletedDays().size();
        return Math.min(85, (int) Math.round((count / 30.0) * 85.0));
    }

    public Long getId() { return id; }
    public String getUserEmail() { return userEmail; }
    public void setUserEmail(String userEmail) { this.userEmail = userEmail; }
    public int getXpPoints() { return xpPoints; }
    public void setXpPoints(int xpPoints) { this.xpPoints = xpPoints; }
}