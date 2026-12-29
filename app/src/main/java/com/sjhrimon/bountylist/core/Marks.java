package com.sjhrimon.bountylist.core;

import java.util.List;

/** Course marks, grade points and SGPA. */
public final class Marks {
    private Marks() {}
    private static final double EPS = 1e-9;

    /** Quizzes are averaged, using the best {@code count}; 0 counts all of them. */
    public static double quizAverage(List<Double> quizzes, int count) {
        if (quizzes.isEmpty()) return 0;
        return quizzes.stream().sorted(java.util.Comparator.reverseOrder())
                .limit(count <= 0 ? quizzes.size() : count).mapToDouble(d -> d).average().orElse(0);
    }

    /** Marks needed in the final, rounded up to 0.1. Above finalMax: out of reach. 0: already safe. */
    public static double neededInFinal(double beforeFinal, double targetTotal) {
        return Math.max(0, Math.ceil((targetTotal - beforeFinal) * 10 - 1e-6) / 10);
    }

    private static final double[][] SCALE = {{80, 4.00}, {75, 3.75}, {70, 3.50}, {65, 3.25}, {60, 3.00},
            {55, 2.75}, {50, 2.50}, {45, 2.00}, {40, 1.00}};

    public static double gradePoint(double totalOutOf100) {
        for (double[] row : SCALE) if (totalOutOf100 + EPS >= row[0]) return row[1];
        return 0;
    }

    /** Lowest total that gives at least this grade point. */
    public static double totalFor(double goal) {
        double best = SCALE[0][0];
        for (double[] row : SCALE) if (row[1] + EPS >= goal) best = row[0];
        return best;
    }

    public record CourseTotal(double credits, double totalOutOf100) {}

    /** Credit-weighted: a 1.5 credit lab counts half as much as a 3 credit course. */
    public static double sgpa(List<CourseTotal> courses) {
        double credits = 0, points = 0;
        for (CourseTotal c : courses) { credits += c.credits(); points += c.credits() * gradePoint(c.totalOutOf100()); }
        return credits == 0 ? 0 : points / credits;
    }
}
