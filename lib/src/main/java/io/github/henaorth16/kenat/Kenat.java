package io.github.henaorth16.kenat;

import io.github.henaorth16.kenat.exception.InvalidDateFormatException;
import io.github.henaorth16.kenat.exception.InvalidEthiopianDateException;
import io.github.henaorth16.kenat.exception.KenatException;
import io.github.henaorth16.kenat.exception.UnknownHolidayException;
import io.github.henaorth16.kenat.exception.UnrecognizedInputException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

/**
 * Main entry point for the Kenat Ethiopian calendar library.
 * Mirrors the {@code Kenat} class in {@code Kenat.ts}.
 *
 * <p>A {@code Kenat} instance wraps an Ethiopian date and an optional
 * {@link EthiopianTime}.  It is immutable — all arithmetic methods return
 * new instances.
 *
 * <h2>Creating instances</h2>
 * <pre>{@code
 * Kenat k = Kenat.now();                         // current date/time
 * Kenat k = new Kenat("2016/1/1");               // from string
 * Kenat k = new Kenat(new EthiopianDate(2016,1,1));
 * Kenat k = new Kenat(LocalDate.of(2023, 9, 12));// from Gregorian
 * }</pre>
 *
 * <h2>Method chaining</h2>
 * <pre>{@code
 * String s = Kenat.now()
 *                 .add(1, "months")
 *                 .format("amharic");
 * }</pre>
 */
public final class Kenat {

    private final EthiopianDate ethiopian;
    private final EthiopianTime time;

    // -----------------------------------------------------------------------
    // Constructors
    // -----------------------------------------------------------------------

    /**
     * Creates a {@code Kenat} for today's date (converted from system clock).
     */
    public Kenat() {
        LocalDate today = LocalDate.now();
        LocalTime now   = LocalTime.now();
        this.ethiopian  = Conversions.toEC(today);
        this.time       = EthiopianTime.fromGregorian(now.getHour(), now.getMinute());
    }

    /**
     * Creates a {@code Kenat} from an Ethiopian date string.
     * Accepted formats: {@code "yyyy/mm/dd"} or {@code "yyyy-mm-dd"}.
     *
     * @param input date string
     * @throws InvalidDateFormatException if the string is malformed
     * @throws InvalidEthiopianDateException if the date is out of range
     */
    public Kenat(String input) {
        this(parse(input), defaultTime());
    }

    /**
     * Creates a {@code Kenat} from an Ethiopian date.
     *
     * @param date Ethiopian date
     */
    public Kenat(EthiopianDate date) {
        this(date, defaultTime());
    }

    /**
     * Creates a {@code Kenat} from an Ethiopian date with a specific time.
     *
     * @param date Ethiopian date
     * @param time Ethiopian time
     */
    public Kenat(EthiopianDate date, EthiopianTime time) {
        Objects.requireNonNull(date, "date must not be null");
        if (!EthiopianCalendarUtils.isValidEthiopianDate(date.year(), date.month(), date.day())) {
            throw new InvalidEthiopianDateException(date.year(), date.month(), date.day());
        }
        this.ethiopian = date;
        this.time      = time != null ? time : defaultTime();
    }

    /**
     * Creates a {@code Kenat} from a Gregorian {@link LocalDate}.
     *
     * @param date Gregorian date
     */
    public Kenat(LocalDate date) {
        this(Conversions.toEC(date), defaultTime());
    }

    // -----------------------------------------------------------------------
    // Static factories
    // -----------------------------------------------------------------------

    /** Returns a new {@code Kenat} representing the current date and time. */
    public static Kenat now() {
        return new Kenat();
    }

    /**
     * Coerces a loosely-typed date input into a {@code Kenat}.
     * Mirrors {@code Kenat._coerceToKenat} in {@code Kenat.ts}, which accepts a
     * {@code Kenat}, an Ethiopian date object, a {@code 'yyyy/mm/dd'} string, or
     * a native {@code Date}.
     *
     * @param input a {@code Kenat}, {@link EthiopianDate}, {@link GregorianDate},
     *              {@link LocalDate}, or Ethiopian date {@link String}
     * @return the equivalent {@code Kenat}
     * @throws UnrecognizedInputException if the input is null or of an unsupported type
     */
    public static Kenat of(Object input) {
        return switch (input) {
            case Kenat k          -> k;
            case EthiopianDate d  -> new Kenat(d);
            case LocalDate d      -> new Kenat(d);
            case GregorianDate d  -> new Kenat(d.toLocalDate());
            case String s         -> new Kenat(s);
            case null, default    -> throw UnrecognizedInputException.forInput(input);
        };
    }

    // -----------------------------------------------------------------------
    // Getters
    // -----------------------------------------------------------------------

    /** Returns the Ethiopian date. */
    public EthiopianDate getEthiopian() {
        return ethiopian;
    }

    /** Returns the corresponding Gregorian date. */
    public GregorianDate getGregorian() {
        return Conversions.toGC(ethiopian);
    }

    /** Returns the time component. */
    public EthiopianTime getTime() {
        return time;
    }

    /**
     * Returns the current wall-clock time as an Ethiopian time, independent of
     * this instance's own time component.
     *
     * @return the system clock converted to the Ethiopian 12-hour clock
     */
    public EthiopianTime getCurrentTime() {
        LocalTime now = LocalTime.now();
        return EthiopianTime.fromGregorian(now.getHour(), now.getMinute());
    }

    /**
     * Returns the date in the specified calendar system.
     *
     * @param calendar {@code "ethiopian"} (default) or {@code "gregorian"}
     */
    public Object getDate(String calendar) {
        return "gregorian".equalsIgnoreCase(calendar) ? getGregorian() : getEthiopian();
    }

    // -----------------------------------------------------------------------
    // Time setter
    // -----------------------------------------------------------------------

    /**
     * Returns a new {@code Kenat} with the given time set.
     *
     * @param hour   Ethiopian hour (1–12)
     * @param minute minute (0–59)
     * @param period {@link TimePeriod#DAY} or {@link TimePeriod#NIGHT}
     * @return new instance with updated time
     */
    public Kenat setTime(int hour, int minute, TimePeriod period) {
        return new Kenat(ethiopian, new EthiopianTime(hour, minute, period));
    }

    // -----------------------------------------------------------------------
    // Bahire Hasab
    // -----------------------------------------------------------------------

    /**
     * Calculates Bahire Hasab values for this instance's year.
     *
     * @return full {@link BahireHasab.BahireHasabResult}
     */
    public BahireHasab.BahireHasabResult getBahireHasab() {
        return BahireHasab.getBahireHasab(ethiopian.year());
    }

    // -----------------------------------------------------------------------
    // Formatting
    // -----------------------------------------------------------------------

    /**
     * Returns a string like {@code "መስከረም 1 2016 12:00 ጠዋት"}.
     * Pass {@code "gregorian"} to get the Gregorian equivalent.
     *
     * @param calendar {@code "ethiopian"} (default) or {@code "gregorian"}
     * @return formatted string
     */
    public String toString(String calendar) {
        if ("gregorian".equalsIgnoreCase(calendar)) {
            return Formatting.formatGregorianWithTime(getGregorian(), time, "amharic");
        }
        return Formatting.formatWithTime(ethiopian, time, "amharic");
    }

    @Override
    public String toString() {
        return toString("ethiopian");
    }

    /**
     * Flexible date formatter.
     *
     * @param calendar    {@code "ethiopian"} or {@code "gregorian"}
     * @param lang        {@code "amharic"} or {@code "english"}
     * @param showWeekday prepend weekday name
     * @param useGeez     display numerals in Ge'ez
     * @param includeTime append time string
     * @return formatted string
     */
    public String format(String calendar, String lang, boolean showWeekday,
                         boolean useGeez, boolean includeTime) {
        if ("gregorian".equalsIgnoreCase(calendar)) {
            GregorianDate g = getGregorian();
            if (showWeekday && includeTime) {
                return Formatting.formatGregorianWithWeekday(g, lang)
                        + " " + time.format(lang, false, true, false);
            }
            if (showWeekday)   return Formatting.formatGregorianWithWeekday(g, lang);
            if (includeTime)   return Formatting.formatGregorianWithTime(g, time, lang);
            return Formatting.formatGregorianStandard(g);
        }

        // Ethiopian
        if (showWeekday && includeTime) {
            return Formatting.formatWithWeekday(ethiopian, lang, useGeez)
                    + " " + time.format(lang, useGeez, true, false);
        }
        if (showWeekday)   return Formatting.formatWithWeekday(ethiopian, lang, useGeez);
        if (includeTime)   return Formatting.formatWithTime(ethiopian, time, lang);
        if (useGeez && "amharic".equalsIgnoreCase(lang))
            return Formatting.formatInGeezAmharic(ethiopian);
        return Formatting.formatStandard(ethiopian, lang);
    }

    /** Formats with default Amharic, no weekday, no Ge'ez numerals, no time. */
    public String format() {
        return format("ethiopian", "amharic", false, false, false);
    }

    /** Formats with the given language, other options defaulting to false. */
    public String format(String lang) {
        return format("ethiopian", lang, false, false, false);
    }

    /** Formats in Ge'ez numerals with Amharic month name. */
    public String formatInGeezAmharic() {
        return Formatting.formatInGeezAmharic(ethiopian);
    }

    /** Formats with weekday name. */
    public String formatWithWeekday(String lang, boolean useGeez) {
        return Formatting.formatWithWeekday(ethiopian, lang, useGeez);
    }

    /** Returns {@code "yyyy/mm/dd"} short format. */
    public String formatShort() {
        return Formatting.formatShort(ethiopian);
    }

    /**
     * Returns an ISO-style date string.
     *
     * @param calendar {@code "ethiopian"} (custom ISO-like) or {@code "gregorian"} (true ISO 8601)
     * @return ISO string
     */
    public String toISOString(String calendar) {
        if ("gregorian".equalsIgnoreCase(calendar)) {
            return Formatting.toGregorianISODateString(getGregorian(), time);
        }
        return Formatting.toISODateString(ethiopian, time);
    }

    /** Returns the Ethiopian ISO-like date string without time. */
    public String toISOString() {
        return toISOString("ethiopian");
    }

    // -----------------------------------------------------------------------
    // Holiday check
    // -----------------------------------------------------------------------

    /**
     * Checks whether this date is a holiday.
     *
     * @param lang language for names
     * @return list of holidays on this date (empty if none)
     */
    public List<Holiday> isHoliday(String lang) {
        List<Holiday> all = Holidays.getHolidaysInMonth(
                ethiopian.year(), ethiopian.month(), lang, null);
        List<Holiday> today = new ArrayList<>();
        for (Holiday h : all) {
            if (h.ethiopian().day() == ethiopian.day()) today.add(h);
        }
        return today;
    }

    /** Checks holidays with Amharic names. */
    public List<Holiday> isHoliday() {
        return isHoliday("amharic");
    }

    // -----------------------------------------------------------------------
    // Calendar grid
    // -----------------------------------------------------------------------

    /**
     * Generates the calendar for this instance's month.
     *
     * @param useGeez display in Ge'ez numerals
     * @return list of day entries
     */
    public List<CalendarDay> getMonthCalendar(boolean useGeez) {
        return buildMonthCalendar(ethiopian.year(), ethiopian.month(), useGeez);
    }

    /** Generates the calendar for this instance's month, in Arabic numerals. */
    public List<CalendarDay> getMonthCalendar() {
        return getMonthCalendar(false);
    }

    /**
     * Generates the calendar for an arbitrary Ethiopian month.
     *
     * @param year    Ethiopian year
     * @param month   Ethiopian month (1–13)
     * @param useGeez display in Ge'ez numerals
     * @return list of day entries
     */
    public List<CalendarDay> getMonthCalendar(int year, int month, boolean useGeez) {
        return buildMonthCalendar(year, month, useGeez);
    }

    /** Generates calendar for an arbitrary Ethiopian month. */
    public static List<CalendarDay> getMonthCalendarStatic(int year, int month, boolean useGeez) {
        return buildMonthCalendar(year, month, useGeez);
    }

    /**
     * Prints this instance's month as a text grid to {@link System#out}.
     *
     * @param useGeez display the year and day numbers in Ge'ez numerals
     */
    public void printThisMonth(boolean useGeez) {
        MonthCalendarPrinter.print(ethiopian.year(), ethiopian.month(),
                getMonthCalendar(useGeez), useGeez);
    }

    /** Prints this instance's month as a text grid, in Arabic numerals. */
    public void printThisMonth() {
        printThisMonth(false);
    }

    /**
     * Generates a full-grid MonthGridResult for the given year/month.
     *
     * @param year   Ethiopian year
     * @param month  Ethiopian month
     * @param config optional grid config (weekStart, lang, mode, filter, geez)
     * @return {@link MonthGrid.MonthGridResult}
     */
    public static MonthGrid.MonthGridResult getMonthGrid(int year, int month,
                                                          MonthGrid.MonthGridConfig config) {
        if (config == null) config = new MonthGrid.MonthGridConfig(year, month);
        return MonthGrid.create(config);
    }

    /** Convenience with default config. */
    public static MonthGrid.MonthGridResult getMonthGrid(int year, int month) {
        return MonthGrid.create(year, month);
    }

    /**
     * Generates a full-year grid (13 months).
     *
     * @param year   Ethiopian year
     * @param config optional grid config (applied per month)
     * @return list of 13 {@link MonthGrid.MonthGridResult} objects
     */
    public static List<MonthGrid.MonthGridResult> getYearCalendar(int year,
                                                                    MonthGrid.MonthGridConfig config) {
        MonthGrid.MonthGridConfig base = (config != null)
                ? config
                : new MonthGrid.MonthGridConfig(year, 1);
        List<MonthGrid.MonthGridResult> fullYear = new ArrayList<>(13);
        for (int m = 1; m <= 13; m++) {
            fullYear.add(MonthGrid.create(base.withYearMonth(year, m)));
        }
        return fullYear;
    }

    /** Convenience with default config. */
    public static List<MonthGrid.MonthGridResult> getYearCalendar(int year) {
        return getYearCalendar(year, null);
    }

    /**
     * Generates a range of Kenat instances from start to end (inclusive).
     *
     * @param start range start
     * @param end   range end
     * @return ordered list of Kenat instances; empty if start is after end
     */
    public static List<Kenat> generateDateRange(Kenat start, Kenat end) {
        Objects.requireNonNull(start, "start must not be null");
        Objects.requireNonNull(end,   "end must not be null");

        if (start.isAfter(end)) return List.of();

        List<Kenat> range = new ArrayList<>();
        Kenat current = start;
        while (!current.isAfter(end)) {
            range.add(current);
            current = current.addDays(1);
        }
        return range;
    }

    // -----------------------------------------------------------------------
    // Arithmetic
    // -----------------------------------------------------------------------

    /**
     * Adds an amount to this date and returns a new {@code Kenat}.
     *
     * @param amount amount to add (may be negative)
     * @param unit   {@code "days"}, {@code "months"}, or {@code "years"}
     * @return new {@code Kenat}
     */
    public Kenat add(int amount, String unit) {
        EthiopianDate newDate = switch (unit) {
            case "days"   -> DayArithmetic.addDays(ethiopian, amount);
            case "months" -> DayArithmetic.addMonths(ethiopian, amount);
            case "years"  -> DayArithmetic.addYears(ethiopian, amount);
            default -> throw new IllegalArgumentException(
                    "Invalid unit: " + unit + ". Use 'days', 'months', or 'years'.");
        };
        return new Kenat(newDate, time);
    }

    /** Subtracts an amount from this date. */
    public Kenat subtract(int amount, String unit) {
        return add(-amount, unit);
    }

    /** Adds {@code days} to this date. */
    public Kenat addDays(int days) {
        return add(days, "days");
    }

    /** Adds {@code months} to this date. */
    public Kenat addMonths(int months) {
        return add(months, "months");
    }

    /** Adds {@code years} to this date. */
    public Kenat addYears(int years) {
        return add(years, "years");
    }

    /** Returns the signed difference in days between this and another Kenat. */
    public int diffInDays(Kenat other) {
        return DayArithmetic.diffInDays(ethiopian, other.getEthiopian());
    }

    /** Returns the signed difference in months between this and another Kenat. */
    public int diffInMonths(Kenat other) {
        return DayArithmetic.diffInMonths(ethiopian, other.getEthiopian());
    }

    /** Returns the signed difference in years between this and another Kenat. */
    public int diffInYears(Kenat other) {
        return DayArithmetic.diffInYears(ethiopian, other.getEthiopian());
    }

    // -----------------------------------------------------------------------
    // Comparison
    // -----------------------------------------------------------------------

    /** Returns {@code true} if this date is before {@code other}. */
    public boolean isBefore(Kenat other) {
        return diffInDays(other) < 0;
    }

    /** Returns {@code true} if this date is after {@code other}. */
    public boolean isAfter(Kenat other) {
        return diffInDays(other) > 0;
    }

    /** Returns {@code true} if this date is the same day as {@code other}. */
    public boolean isSameDay(Kenat other) {
        EthiopianDate o = other.getEthiopian();
        return ethiopian.year() == o.year()
                && ethiopian.month() == o.month()
                && ethiopian.day() == o.day();
    }

    /** Returns {@code true} if this date is in the same month and year as {@code other}. */
    public boolean isSameMonth(Kenat other) {
        EthiopianDate o = other.getEthiopian();
        return ethiopian.year() == o.year() && ethiopian.month() == o.month();
    }

    /** Returns {@code true} if this date is in the same year as {@code other}. */
    public boolean isSameYear(Kenat other) {
        return ethiopian.year() == other.getEthiopian().year();
    }

    // -----------------------------------------------------------------------
    // Start/end of period
    // -----------------------------------------------------------------------

    /**
     * Returns a new {@code Kenat} set to the start of the specified unit.
     *
     * @param unit {@code "day"}, {@code "month"}, or {@code "year"}
     * @return new instance
     */
    public Kenat startOf(String unit) {
        return switch (unit) {
            case "day"   -> new Kenat(ethiopian, new EthiopianTime(12, 0, TimePeriod.DAY));
            case "month" -> new Kenat(new EthiopianDate(ethiopian.year(), ethiopian.month(), 1), time);
            case "year"  -> new Kenat(new EthiopianDate(ethiopian.year(), 1, 1), time);
            default -> throw new IllegalArgumentException("Invalid unit: " + unit);
        };
    }

    /**
     * Returns a new {@code Kenat} set to the end of the specified unit.
     *
     * @param unit {@code "day"}, {@code "month"}, or {@code "year"}
     * @return new instance
     */
    public Kenat endOf(String unit) {
        return switch (unit) {
            case "day"   -> new Kenat(ethiopian, new EthiopianTime(12, 0, TimePeriod.NIGHT));
            case "month" -> {
                int last = EthiopianCalendarUtils.getEthiopianDaysInMonth(ethiopian.year(), ethiopian.month());
                yield new Kenat(new EthiopianDate(ethiopian.year(), ethiopian.month(), last), time);
            }
            case "year"  -> {
                int last = EthiopianCalendarUtils.getEthiopianDaysInMonth(ethiopian.year(), 13);
                yield new Kenat(new EthiopianDate(ethiopian.year(), 13, last), time);
            }
            default -> throw new IllegalArgumentException("Invalid unit: " + unit);
        };
    }

    /** Returns a new {@code Kenat} set to the first day of this month. */
    public Kenat startOfMonth() {
        return startOf("month");
    }

    /** Returns a new {@code Kenat} set to the last day of this month. */
    public Kenat endOfMonth() {
        return endOf("month");
    }

    // -----------------------------------------------------------------------
    // Calendar queries
    // -----------------------------------------------------------------------

    /**
     * Returns {@code true} if this instance's Ethiopian year is a leap year
     * (Pagume has 6 days).
     */
    public boolean isLeapYear() {
        return EthiopianCalendarUtils.isEthiopianLeapYear(ethiopian.year());
    }

    /**
     * Returns the day of the week for this date.
     *
     * @return 0 for Sunday through 6 for Saturday
     */
    public int weekday() {
        return EthiopianCalendarUtils.getWeekday(ethiopian);
    }

    // -----------------------------------------------------------------------
    // Distance helpers
    // -----------------------------------------------------------------------

    /**
     * Which occurrence of a recurring holiday {@link #distanceToHoliday} should
     * measure against.
     */
    public enum HolidayDirection {
        /** Whichever of the previous/next occurrence is closer to today. */
        AUTO,
        /** The next occurrence on or after today. */
        FUTURE,
        /** The most recent occurrence on or before today. */
        PAST
    }

    /**
     * Returns the distance from this date to another, broken down into the
     * requested units.
     *
     * <p>The breakdown's {@code sign} is {@code 1} when {@code other} is on or
     * after this date and {@code -1} when it is before.
     *
     * @param other target date
     * @param units units to include; {@code null} for years, months and days
     * @return the breakdown
     */
    public DiffBreakdown distanceTo(Kenat other, Set<DiffUnit> units) {
        Objects.requireNonNull(other, "other must not be null");
        return DayArithmetic.diffBreakdown(other.getEthiopian(), ethiopian, units);
    }

    /** Returns the distance from this date to another, in years, months and days. */
    public DiffBreakdown distanceTo(Kenat other) {
        return distanceTo(other, null);
    }

    /**
     * Returns the distance from this date to a loosely-typed target.
     *
     * @param other a {@code Kenat}, {@link EthiopianDate}, {@link LocalDate}, or
     *              Ethiopian date {@link String}
     * @param units units to include; {@code null} for all three
     * @return the breakdown
     */
    public DiffBreakdown distanceTo(Object other, Set<DiffUnit> units) {
        return distanceTo(Kenat.of(other), units);
    }

    /**
     * Returns the distance from today to this date.
     *
     * @param units units to include; {@code null} for all three
     * @return the breakdown
     */
    public DiffBreakdown distanceFromToday(Set<DiffUnit> units) {
        return Kenat.now().distanceTo(this, units);
    }

    /** Returns the distance from today to this date, in years, months and days. */
    public DiffBreakdown distanceFromToday() {
        return distanceFromToday(null);
    }

    /**
     * Returns the distance from today to an occurrence of the given holiday.
     *
     * @param holidayKey camelCase holiday key, e.g. {@code "fasika"}
     * @param direction  which occurrence to measure against
     * @param units      units to include; {@code null} for all three
     * @return the breakdown
     * @throws UnknownHolidayException if the key is not a known holiday
     * @throws KenatException if the holiday has no occurrence in the requested
     *         direction within {@value #HOLIDAY_SEARCH_YEARS} years (e.g.
     *         {@code dergDownfall}, which only exists in 1984–2016, has no
     *         upcoming occurrence)
     */
    public static DiffBreakdown distanceToHoliday(String holidayKey,
                                                   HolidayDirection direction,
                                                   Set<DiffUnit> units) {
        return distanceToHoliday(holidayKey, direction, units, Kenat.now());
    }

    /**
     * {@link #distanceToHoliday(String, HolidayDirection, Set)} measured from
     * {@code today} instead of the system clock (used by tests).
     */
    static DiffBreakdown distanceToHoliday(String holidayKey, HolidayDirection direction,
                                           Set<DiffUnit> units, Kenat today) {
        if (holidayKey == null || !KenatConstants.HOLIDAY_INFO.containsKey(holidayKey)) {
            throw new UnknownHolidayException(holidayKey);
        }
        EthiopianDate ref = today.getEthiopian();
        Kenat next = holidayOccurrence(holidayKey, ref, true);
        Kenat prev = holidayOccurrence(holidayKey, ref, false);

        HolidayDirection dir = direction == null ? HolidayDirection.AUTO : direction;
        Kenat target = switch (dir) {
            case PAST   -> prev;
            case FUTURE -> next;
            case AUTO   -> {
                // Whichever existing occurrence is closer (ties go to the next one).
                if (next == null) yield prev;
                if (prev == null) yield next;
                int dNext = Math.abs(DayArithmetic.diffInDays(next.getEthiopian(), ref));
                int dPrev = Math.abs(DayArithmetic.diffInDays(prev.getEthiopian(), ref));
                yield dNext <= dPrev ? next : prev;
            }
        };
        if (target == null) {
            String when = switch (dir) {
                case PAST   -> "past ";
                case FUTURE -> "upcoming ";
                case AUTO   -> "";
            };
            throw new KenatException("No " + when + "occurrence of holiday '" + holidayKey
                    + "' within " + HOLIDAY_SEARCH_YEARS + " years of today.");
        }
        return today.distanceTo(target, units);
    }

    /** Returns the distance from today to the nearest occurrence of the holiday. */
    public static DiffBreakdown distanceToHoliday(String holidayKey) {
        return distanceToHoliday(holidayKey, HolidayDirection.AUTO, null);
    }

    /**
     * Renders a breakdown as a human-readable string, e.g.
     * {@code "1 year 2 months 5 days"} or {@code "1 ዓመት 2 ወር 5 ቀን"}.
     *
     * @param breakdown the breakdown to render
     * @param units     units to include, in order; {@code null} for all three
     * @param lang      {@code "english"} (default) or {@code "amharic"}
     * @return the formatted string
     */
    public static String formatDistance(DiffBreakdown breakdown, Set<DiffUnit> units, String lang) {
        Objects.requireNonNull(breakdown, "breakdown must not be null");
        Set<DiffUnit> requested = (units == null) ? EnumSet.allOf(DiffUnit.class) : units;
        boolean amharic = "amharic".equalsIgnoreCase(lang);

        List<String> parts = new ArrayList<>(3);
        if (requested.contains(DiffUnit.YEARS) && breakdown.years() != null) {
            parts.add(breakdown.years() + " " + unitLabel(DiffUnit.YEARS, breakdown.years(), amharic));
        }
        if (requested.contains(DiffUnit.MONTHS) && breakdown.months() != null) {
            parts.add(breakdown.months() + " " + unitLabel(DiffUnit.MONTHS, breakdown.months(), amharic));
        }
        if (requested.contains(DiffUnit.DAYS) && breakdown.days() != null) {
            parts.add(breakdown.days() + " " + unitLabel(DiffUnit.DAYS, breakdown.days(), amharic));
        }
        if (!parts.isEmpty()) return String.join(" ", parts);

        // Nothing was rendered — fall back to a zero of the smallest requested unit.
        DiffUnit last = DiffUnit.DAYS;
        for (DiffUnit u : DiffUnit.values()) {
            if (requested.contains(u)) last = u;
        }
        return "0 " + unitLabel(last, 0, amharic);
    }

    /** Renders a breakdown in English, including years, months and days. */
    public static String formatDistance(DiffBreakdown breakdown) {
        return formatDistance(breakdown, null, "english");
    }

    private static String unitLabel(DiffUnit unit, int amount, boolean amharic) {
        if (amharic) {
            return switch (unit) {
                case YEARS  -> "ዓመት";
                case MONTHS -> "ወር";
                case DAYS   -> "ቀን";
            };
        }
        String singular = switch (unit) {
            case YEARS  -> "year";
            case MONTHS -> "month";
            case DAYS   -> "day";
        };
        return amount == 1 ? singular : singular + "s";
    }

    /** How many years {@link #holidayOccurrence} searches beyond the neighbouring years. */
    private static final int HOLIDAY_SEARCH_YEARS = 200;

    /**
     * Finds the nearest occurrence of a holiday on or after ({@code future}) or
     * on or before {@code ref}, or {@code null} if there is none.
     *
     * <p>Looks at the previous, current and next Ethiopian year first, then
     * further out one year at a time in the requested direction (up to
     * {@value #HOLIDAY_SEARCH_YEARS} years), so holidays that only existed in
     * some years (e.g. {@code dergDownfall}, 1984–2016) are still found.
     */
    private static Kenat holidayOccurrence(String holidayKey, EthiopianDate ref, boolean future) {
        Comparator<Kenat> byDistance = Comparator.comparingInt(
                k -> Math.abs(DayArithmetic.diffInDays(k.getEthiopian(), ref)));
        int step = future ? 1 : -1;

        for (int offset = 0; offset <= HOLIDAY_SEARCH_YEARS; offset++) {
            int[] years = offset == 0
                    ? new int[]{ref.year() - 1, ref.year(), ref.year() + 1}
                    : new int[]{ref.year() + step * (offset + 1)};
            List<Kenat> matches = new ArrayList<>(3);
            for (int year : years) {
                Holiday h = Holidays.getHoliday(holidayKey, year);
                if (h == null) continue;
                Kenat candidate = new Kenat(h.ethiopian());
                int dist = DayArithmetic.diffInDays(candidate.getEthiopian(), ref);
                if (future ? dist >= 0 : dist <= 0) matches.add(candidate);
            }
            if (!matches.isEmpty()) return matches.stream().min(byDistance).orElseThrow();
        }
        return null;
    }

    // -----------------------------------------------------------------------
    // JSON / serialization
    // -----------------------------------------------------------------------

    /**
     * Returns a map representation suitable for JSON serialization.
     *
     * @return map with {@code "ethiopian"}, {@code "gregorian"}, and {@code "time"} keys
     */
    public Map<String, Object> toJSON() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("ethiopian", Map.of(
                "year", ethiopian.year(),
                "month", ethiopian.month(),
                "day", ethiopian.day()));
        GregorianDate g = getGregorian();
        map.put("gregorian", Map.of(
                "year", g.year(),
                "month", g.month(),
                "day", g.day()));
        if (time != null) {
            map.put("time", Map.of(
                    "hour", time.hour(),
                    "minute", time.minute(),
                    "period", time.period().key()));
        } else {
            map.put("time", null);
        }
        return Collections.unmodifiableMap(map);
    }

    // -----------------------------------------------------------------------
    // Internal helpers
    // -----------------------------------------------------------------------

    private static EthiopianDate parse(String input) {
        if (input == null || input.isBlank())
            throw new InvalidDateFormatException(input);
        String[] parts = input.split("[/\\-]");
        if (parts.length != 3) throw new InvalidDateFormatException(input);
        try {
            int year  = Integer.parseInt(parts[0].trim());
            int month = Integer.parseInt(parts[1].trim());
            int day   = Integer.parseInt(parts[2].trim());
            return new EthiopianDate(year, month, day);
        } catch (NumberFormatException e) {
            throw new InvalidDateFormatException(input);
        }
    }

    private static EthiopianTime defaultTime() {
        return new EthiopianTime(12, 0, TimePeriod.DAY);
    }

    private static List<CalendarDay> buildMonthCalendar(int year, int month, boolean useGeez) {
        int daysInMonth = EthiopianCalendarUtils.getEthiopianDaysInMonth(year, month);
        List<CalendarDay> calendar = new ArrayList<>(daysInMonth);
        String amMonthName = KenatConstants.MONTH_NAMES_AMHARIC.get(month - 1);
        for (int day = 1; day <= daysInMonth; day++) {
            EthiopianDate eth = new EthiopianDate(year, month, day);
            GregorianDate greg = Conversions.toGC(eth);
            String ethDisplay = useGeez
                    ? amMonthName + " " + GeezConverter.toGeez(day) + " " + GeezConverter.toGeez(year)
                    : amMonthName + " " + day + " " + year;
            String gregDisplay = String.format("%d-%02d-%02d", greg.year(), greg.month(), greg.day());
            calendar.add(new CalendarDay(eth, ethDisplay, greg, gregDisplay));
        }
        return calendar;
    }

    // -----------------------------------------------------------------------
    // CalendarDay result type
    // -----------------------------------------------------------------------

    /**
     * A single day entry in an instance-level calendar listing.
     *
     * @param ethiopian     Ethiopian date
     * @param ethDisplay    formatted Ethiopian display string
     * @param gregorian     Gregorian date
     * @param gregDisplay   formatted Gregorian display string
     */
    public record CalendarDay(
            EthiopianDate ethiopian,
            String ethDisplay,
            GregorianDate gregorian,
            String gregDisplay
    ) {}
}
