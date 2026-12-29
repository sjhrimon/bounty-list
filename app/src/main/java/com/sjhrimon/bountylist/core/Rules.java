package com.sjhrimon.bountylist.core;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;

/** Date, reminder and money rules, kept free of Android so they can be checked on any computer. */
public final class Rules {
    private Rules() {}
    /** Special reminder value: 8 AM on the day of the deadline. */
    public static final int MORNING = -1;

    /** Next date of a repeating task that is after both its old deadline and now. Counts from the first date, so the 31st stays the 31st. */
    public static LocalDateTime nextOccurrence(LocalDateTime due, String repeat, LocalDateTime now) {
        for (int i = 1; i < 20000; i++) {
            LocalDateTime t = switch (repeat) {
                case "DAILY" -> due.plusDays(i);
                case "WEEKLY" -> due.plusWeeks(i);
                case "MONTHLY" -> due.plusMonths(i);
                case "YEARLY" -> due.plusYears(i);
                default -> null;
            };
            if (t == null) return null;
            if (t.isAfter(now)) return t;
        }
        return null;
    }

    public static LocalDateTime reminderAt(LocalDateTime due, int minutesBefore) {
        if (minutesBefore != MORNING) return due.minusMinutes(minutesBefore);
        LocalDateTime m = due.toLocalDate().atTime(8, 0);
        return m.isBefore(due) ? m : due;
    }

    /** Was this reminder due in the time since we last looked? */
    public static boolean fires(LocalDateTime at, LocalDateTime lastLook, LocalDateTime now) {
        return at.isAfter(lastLook) && !at.isAfter(now);
    }

    /** The board shows late and today's tasks; birthdays appear a day early. */
    public static boolean onBoard(LocalDate due, boolean birthday, LocalDate today) {
        return !due.isAfter(birthday ? today.plusDays(1) : today);
    }

    public static boolean inClass(int day, int startMin, int endMin, LocalDateTime now) {
        int m = now.getHour() * 60 + now.getMinute();
        return now.getDayOfWeek().getValue() == day && m >= startMin && m < endMin;
    }

    /** "rahim", " Rahim " and "RAHIM" are one person. */
    public static String personKey(String name) { return name.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT); }

    /** Taka text to poisha, or -1 when it is not a positive amount. */
    public static long poisha(String text) {
        try {
            BigDecimal b = new BigDecimal(text.trim().replace(",", ""));
            if (b.signum() <= 0 || b.compareTo(new BigDecimal("1000000000")) > 0) return -1;
            return b.setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact();
        } catch (ArithmeticException | NumberFormatException e) { return -1; }
    }
    public static String taka(long poisha) {
        long a = Math.abs(poisha);
        String whole = String.format(Locale.US, "%,d", a / 100);
        return "Tk " + whole + (a % 100 == 0 ? "" : String.format(Locale.US, ".%02d", a % 100));
    }

    public static LocalDateTime at(LocalDate d, int minuteOfDay) { return d.atTime(LocalTime.ofSecondOfDay(minuteOfDay * 60L)); }
}
