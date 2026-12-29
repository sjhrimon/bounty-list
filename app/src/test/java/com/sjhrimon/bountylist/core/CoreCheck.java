package com.sjhrimon.bountylist.core;

import java.time.*;
import java.util.List;

/** Plain checks, runnable without Android: java CoreCheck */
public final class CoreCheck {
    static int n = 0;
    static void eq(Object want, Object got) { n++; if (!java.util.Objects.equals(want, got)) throw new AssertionError("check " + n + ": want " + want + ", got " + got); }

    public static void main(String[] a) {
        eq(10.0, Marks.quizAverage(List.of(9.0, 10.0, 11.0), 0));
        eq(12.0, Marks.quizAverage(List.of(6.0, 11.0, 12.0, 13.0), 3));
        eq(2.0, Marks.quizAverage(List.of(6.0, 0.0, 0.0), 0));
        eq(0.0, Marks.quizAverage(List.of(), 3));
        eq(18.0, Marks.neededInFinal(42, 60));
        eq(29.2, Marks.neededInFinal(30 + 5 / 6.0, 60));
        eq(0.0, Marks.neededInFinal(63, 60));
        eq(3.0, Marks.gradePoint(60)); eq(2.75, Marks.gradePoint(59.9)); eq(4.0, Marks.gradePoint(80)); eq(0.0, Marks.gradePoint(39.9));
        eq(60.0, Marks.totalFor(3.0)); eq(65.0, Marks.totalFor(3.1)); eq(80.0, Marks.totalFor(4.0));
        eq(3.2, Marks.sgpa(List.of(new Marks.CourseTotal(3, 60), new Marks.CourseTotal(3, 60), new Marks.CourseTotal(1.5, 80))));

        LocalDateTime d = LocalDateTime.of(2027, 1, 31, 10, 0);
        eq(d.plusDays(1), Rules.nextOccurrence(d, "DAILY", d.minusHours(1)));
        eq(d.plusDays(4), Rules.nextOccurrence(d, "DAILY", d.plusDays(3)));
        eq(LocalDateTime.of(2027, 2, 28, 10, 0), Rules.nextOccurrence(d, "MONTHLY", d));
        eq(LocalDateTime.of(2027, 3, 31, 10, 0), Rules.nextOccurrence(d, "MONTHLY", d.plusDays(29)));
        eq(d.plusYears(1), Rules.nextOccurrence(d, "YEARLY", d));
        eq(null, Rules.nextOccurrence(d, "NEVER", d));
        eq(d.minusDays(3), Rules.reminderAt(d, 4320));
        eq(d.withHour(8), Rules.reminderAt(d, Rules.MORNING));
        eq(d.withHour(7), Rules.reminderAt(d.withHour(7), Rules.MORNING));
        eq(true, Rules.fires(d, d.minusMinutes(1), d)); eq(false, Rules.fires(d, d, d.plusHours(1))); eq(false, Rules.fires(d, d.minusDays(1), d.minusHours(1)));
        LocalDate t = LocalDate.of(2026, 12, 29);
        eq(true, Rules.onBoard(t, false, t)); eq(true, Rules.onBoard(t.minusDays(2), false, t));
        eq(false, Rules.onBoard(t.plusDays(1), false, t)); eq(true, Rules.onBoard(t.plusDays(1), true, t));
        LocalDateTime tue = t.atTime(11, 45);
        eq(true, Rules.inClass(2, 690, 780, tue)); eq(false, Rules.inClass(3, 690, 780, tue)); eq(false, Rules.inClass(2, 690, 705, tue));
        eq("abdur rahim", Rules.personKey("  Abdur   RAHIM "));
        eq(50050L, Rules.poisha("500.5")); eq(120000L, Rules.poisha("1,200")); eq(-1L, Rules.poisha("0")); eq(-1L, Rules.poisha("-5")); eq(-1L, Rules.poisha("abc")); eq(-1L, Rules.poisha(""));
        eq("Tk 1,200", Rules.taka(-120000)); eq("Tk 500.50", Rules.taka(50050));
        System.out.println(n + " checks passed");
    }
}
