package io.github.henaorth16.kenat;

import io.github.henaorth16.kenat.exception.InvalidInputTypeException;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.chrono.HijrahChronology;
import java.time.chrono.HijrahDate;
import java.time.temporal.ChronoField;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Holiday lookup for Ethiopian calendar.
 * Mirrors {@code holidays.ts} from the TypeScript implementation.
 *
 * <p>Fixed (non-movable) holidays have a constant month/day each Ethiopian year.
 * Movable Christian feasts are derived from Bahire Hasab.
 * Islamic holidays are calculated with the Umm al-Qura calendar, replaced by
 * the date Ethiopia observed where it is known (2018–2025 Gregorian); other
 * occurrences are tagged {@link HolidayTags#ESTIMATED}.
 *
 * <p>All methods are static; the class is not instantiable.
 */
public final class Holidays {

    private Holidays() {}

    // -----------------------------------------------------------------------
    // Fixed holiday registry (mirrors fixedHolidays in holidays.ts)
    // -----------------------------------------------------------------------

    /**
     * A fixed holiday. {@code fromYear}/{@code toYear} (inclusive, Ethiopian)
     * limit the years in which it exists; {@code null} means no limit.
     */
    private record FixedEntry(int month, int day, List<String> tags, Integer fromYear, Integer toYear) {
        FixedEntry(int month, int day, List<String> tags) {
            this(month, day, tags, null, null);
        }

        boolean observedIn(int ethYear) {
            return (fromYear == null || ethYear >= fromYear) && (toYear == null || ethYear <= toYear);
        }
    }

    private static final Map<String, FixedEntry> FIXED = Map.ofEntries(
            Map.entry("enkutatash",    new FixedEntry(1,  1,  List.of(HolidayTags.PUBLIC, HolidayTags.CULTURAL))),
            Map.entry("meskel",        new FixedEntry(1,  17, List.of(HolidayTags.PUBLIC, HolidayTags.RELIGIOUS, HolidayTags.CHRISTIAN))),
            Map.entry("beherbehereseb",new FixedEntry(3,  29, List.of(HolidayTags.STATE, HolidayTags.MEMORIAL))),
            Map.entry("gena",          new FixedEntry(4,  29, List.of(HolidayTags.PUBLIC, HolidayTags.RELIGIOUS, HolidayTags.CHRISTIAN))),
            Map.entry("timket",        new FixedEntry(5,  11, List.of(HolidayTags.PUBLIC, HolidayTags.RELIGIOUS, HolidayTags.CHRISTIAN))),
            Map.entry("martyrsDay",    new FixedEntry(6,  12, List.of(HolidayTags.STATE, HolidayTags.MEMORIAL))),
            Map.entry("adwa",          new FixedEntry(6,  23, List.of(HolidayTags.PUBLIC, HolidayTags.STATE))),
            Map.entry("labour",        new FixedEntry(8,  23, List.of(HolidayTags.PUBLIC, HolidayTags.STATE))),
            Map.entry("patriots",      new FixedEntry(8,  27, List.of(HolidayTags.PUBLIC, HolidayTags.STATE))),
            // Ginbot 20 (May 28). A public holiday from 1992 until Proclamation
            // No. 1334/2024, so only Ethiopian years 1984-2016 have it.
            Map.entry("dergDownfall",  new FixedEntry(9,  20, List.of(HolidayTags.PUBLIC, HolidayTags.STATE), 1984, 2016))
    );

    /** Hijri month and day of each Islamic holiday. */
    private static final Map<String, int[]> ISLAMIC_HIJRI_DATES = Map.of(
            "moulid",  new int[]{3, 12},
            "eidFitr", new int[]{10, 1},
            "eidAdha", new int[]{12, 10}
    );

    /** A confirmed date replaces a calculated one at most this many days away. */
    private static final int CONFIRMED_DATE_TOLERANCE_DAYS = 3;

    // -----------------------------------------------------------------------
    // Public API
    // -----------------------------------------------------------------------

    /**
     * Returns the holiday for the given key and Ethiopian year, or {@code null}.
     *
     * @param holidayKey camelCase holiday key (e.g. {@code "fasika"})
     * @param ethYear    Ethiopian year
     * @param lang       {@code "amharic"} or {@code "english"}
     * @return {@link Holiday} or {@code null} if the key is not recognised or the
     *         holiday does not exist in that year (e.g. {@code dergDownfall}
     *         outside 1984–2016)
     */
    public static Holiday getHoliday(String holidayKey, int ethYear, String lang) {
        KenatConstants.HolidayInfo info = KenatConstants.HOLIDAY_INFO.get(holidayKey);
        if (info == null) return null;

        String name = resolve(info.name(), lang);
        String desc = resolve(info.description(), lang);

        // Fixed holiday?
        FixedEntry fixed = FIXED.get(holidayKey);
        if (fixed != null) {
            if (!fixed.observedIn(ethYear)) return null;
            return new Holiday(holidayKey, fixed.tags(), false, name, desc,
                    new EthiopianDate(ethYear, fixed.month(), fixedHolidayDay(holidayKey, ethYear, fixed.day())), null);
        }

        // Movable Christian feast?
        String tewsakKey = KenatConstants.KEY_TO_TEWSAK_MAP.get(holidayKey);
        if (tewsakKey != null) {
            EthiopianDate date = BahireHasab.getMovableHoliday(tewsakKey, ethYear);
            List<String> tags  = KenatConstants.MOVABLE_HOLIDAYS.getOrDefault(holidayKey, List.of());
            GregorianDate greg = Conversions.toGC(date);
            return new Holiday(holidayKey, tags, true, name, desc, date, greg);
        }

        // Islamic holidays?
        if (ISLAMIC_HIJRI_DATES.containsKey(holidayKey)) {
            List<IslamicOccurrence> occurrences = findIslamicOccurrences(ethYear, holidayKey);
            if (!occurrences.isEmpty()) {
                return islamicHoliday(holidayKey, occurrences.get(0), lang);
            }
        }

        return null;
    }

    /** Convenience overload defaulting to Amharic. */
    public static Holiday getHoliday(String holidayKey, int ethYear) {
        return getHoliday(holidayKey, ethYear, "amharic");
    }

    /**
     * Returns all holidays that fall in the given Ethiopian month, sorted by day.
     *
     * @param ethYear  Ethiopian year
     * @param ethMonth Ethiopian month (1–13)
     * @param lang     language for names
     * @param filter   optional tag filter ({@code null} = no filter)
     * @return sorted list of holidays
     */
    public static List<Holiday> getHolidaysInMonth(int ethYear, int ethMonth,
                                                    String lang, List<String> filter) {
        if (ethMonth < 1 || ethMonth > 13) {
            throw InvalidInputTypeException.forValue(
                    "getHolidaysInMonth", "ethMonth", "number between 1 and 13", ethMonth);
        }
        List<Holiday> result = new ArrayList<>();

        // Fixed + movable Christian
        for (String key : KenatConstants.HOLIDAY_INFO.keySet()) {
            Holiday h = getHoliday(key, ethYear, lang);
            if (h != null && h.ethiopian().month() == ethMonth) {
                result.add(h);
            }
        }

        // Islamic — may occur twice per Ethiopian year
        addIslamicToList(result, ethYear, ethMonth, lang, "moulid");
        addIslamicToList(result, ethYear, ethMonth, lang, "eidFitr");
        addIslamicToList(result, ethYear, ethMonth, lang, "eidAdha");

        // Deduplicate by Ethiopian date
        result = deduplicate(result);

        if (filter != null && !filter.isEmpty()) {
            final List<String> f = filter;
            result = result.stream()
                    .filter(h -> h.tags().stream().anyMatch(f::contains))
                    .collect(Collectors.toList());
        }

        result.sort(Comparator.comparingInt(h -> h.ethiopian().day()));
        return result;
    }

    /** Convenience overload with no filter. */
    public static List<Holiday> getHolidaysInMonth(int ethYear, int ethMonth, String lang) {
        return getHolidaysInMonth(ethYear, ethMonth, lang, null);
    }

    /**
     * Returns all holidays in the given Ethiopian year, sorted by month then day.
     *
     * @param ethYear Ethiopian year
     * @param lang    language for names
     * @param filter  optional tag filter ({@code null} = no filter)
     * @return sorted list of holidays
     */
    public static List<Holiday> getHolidaysForYear(int ethYear, String lang, List<String> filter) {
        List<Holiday> result = new ArrayList<>();

        // Fixed holidays
        for (String key : FIXED.keySet()) {
            Holiday h = getHoliday(key, ethYear, lang);
            if (h != null) result.add(h);
        }

        // Movable Christian
        for (String key : KenatConstants.KEY_TO_TEWSAK_MAP.keySet()) {
            Holiday h = getHoliday(key, ethYear, lang);
            if (h != null) result.add(h);
        }

        // Islamic — all occurrences
        addAllIslamicToList(result, ethYear, lang, "moulid");
        addAllIslamicToList(result, ethYear, lang, "eidFitr");
        addAllIslamicToList(result, ethYear, lang, "eidAdha");

        if (filter != null && !filter.isEmpty()) {
            final List<String> f = filter;
            result = result.stream()
                    .filter(h -> h.tags().stream().anyMatch(f::contains))
                    .collect(Collectors.toList());
        }

        result.sort(Comparator
                .comparingInt((Holiday h) -> h.ethiopian().month())
                .thenComparingInt(h -> h.ethiopian().day()));
        return result;
    }

    /** Convenience overload with no filter. */
    public static List<Holiday> getHolidaysForYear(int ethYear, String lang) {
        return getHolidaysForYear(ethYear, lang, null);
    }

    // -----------------------------------------------------------------------
    // Islamic date conversion helpers
    // -----------------------------------------------------------------------

    /**
     * Converts a Hijri date to its Gregorian equivalent using the JDK's built-in
     * {@link HijrahChronology} (the Umm al-Qura calendar).
     *
     * <p><strong>Deviation from the TypeScript library:</strong> {@code holidays.ts}
     * derives Hijri dates from {@code Intl.DateTimeFormat} with the
     * {@code islamic} calendar, which in ICU is the <em>astronomical</em> variant
     * and can land one day earlier than Umm al-Qura (e.g. 1 Shawwal 1445 —
     * Eid al-Fitr — is 9 April 2024 under ICU but 10 April 2024 under Umm al-Qura,
     * which is the date actually observed). The JDK calendar is used here because
     * it is the tabulated civil calendar, needs no external dependency, and is
     * deterministic across JVMs.
     *
     * @param hYear  Hijri year
     * @param hMonth Hijri month (1–12)
     * @param hDay   Hijri day (1–30)
     * @return Gregorian equivalent, or {@code null} if the date is not
     *         representable (outside the supported 1300–1600 AH range)
     */
    static LocalDate hijriToGregorian(int hYear, int hMonth, int hDay) {
        try {
            return LocalDate.from(HijrahChronology.INSTANCE.date(hYear, hMonth, hDay));
        } catch (DateTimeException e) {
            return null;
        }
    }

    /**
     * Returns the Hijri year, month, and day for a Gregorian date.
     * Needed to find the Hijri year that overlaps a given Ethiopian year.
     *
     * @param date Gregorian date
     * @return {@code int[3]}: {@code {hYear, hMonth, hDay}}, or {@code null} if the
     *         date is outside the supported Hijri range
     */
    static int[] gregorianToHijri(LocalDate date) {
        try {
            HijrahDate hd = HijrahDate.from(date);
            return new int[]{
                    hd.get(ChronoField.YEAR),
                    hd.get(ChronoField.MONTH_OF_YEAR),
                    hd.get(ChronoField.DAY_OF_MONTH)
            };
        } catch (DateTimeException e) {
            return null;
        }
    }

    // -----------------------------------------------------------------------
    // Internal helpers
    // -----------------------------------------------------------------------

    /**
     * One occurrence of an Islamic holiday. {@code confirmed} is {@code true} when
     * the date comes from {@link KenatConstants#CONFIRMED_ISLAMIC_HOLIDAYS}
     * rather than from the calculation.
     */
    private record IslamicOccurrence(EthiopianDate ethiopian, GregorianDate gregorian, boolean confirmed) {}

    /**
     * Genna stays on Julian December 25 (Gregorian January 7). After a leap
     * year (Pagume 6), the new year starts a day later, so Genna moves to
     * Tahsas 28.
     */
    private static int fixedHolidayDay(String holidayKey, int ethYear, int day) {
        if ("gena".equals(holidayKey) && EthiopianCalendarUtils.isEthiopianLeapYear(ethYear - 1)) {
            return day - 1;
        }
        return day;
    }

    /**
     * Finds every occurrence of an Islamic holiday in an Ethiopian year.
     *
     * <p>Dates come from the Umm al-Qura calendar ({@link HijrahChronology}).
     * When Ethiopia's observed date for that occurrence is known
     * ({@link KenatConstants#CONFIRMED_ISLAMIC_HOLIDAYS}) and lies within three
     * days of the calculated one, it replaces it; otherwise the occurrence is
     * unconfirmed (tagged {@link HolidayTags#ESTIMATED}).
     */
    private static List<IslamicOccurrence> findIslamicOccurrences(int ethYear, String holidayKey) {
        int[] hijri = ISLAMIC_HIJRI_DATES.get(holidayKey);
        List<LocalDate> confirmedDates =
                KenatConstants.CONFIRMED_ISLAMIC_HOLIDAYS.getOrDefault(holidayKey, List.of());

        // Search a few days past the year's edges: a confirmed date can move an
        // occurrence across the Ethiopian new year.
        LocalDate windowStart = EthiopianCalendarUtils.ethiopianNewYearDate(ethYear).minusDays(5);
        LocalDate windowEnd   = EthiopianCalendarUtils.ethiopianNewYearDate(ethYear + 1).plusDays(4);

        Set<EthiopianDate> seen = new LinkedHashSet<>();
        List<IslamicOccurrence> result = new ArrayList<>();
        for (LocalDate calculated : calculatedIslamicDates(windowStart, windowEnd, hijri[0], hijri[1])) {
            LocalDate observed = null;
            for (LocalDate c : confirmedDates) {
                if (Math.abs(c.toEpochDay() - calculated.toEpochDay()) <= CONFIRMED_DATE_TOLERANCE_DAYS) {
                    observed = c;
                    break;
                }
            }
            LocalDate greg = observed != null ? observed : calculated;
            EthiopianDate eth = Conversions.toEC(greg);
            if (eth.year() != ethYear || !seen.add(eth)) continue;
            result.add(new IslamicOccurrence(eth,
                    new GregorianDate(greg.getYear(), greg.getMonthValue(), greg.getDayOfMonth()),
                    observed != null));
        }
        return result;
    }

    /**
     * Gregorian dates between {@code from} and {@code to} (inclusive), in order,
     * whose Umm al-Qura Hijri date is {@code hijriMonth}/{@code hijriDay}.
     */
    private static List<LocalDate> calculatedIslamicDates(LocalDate from, LocalDate to,
                                                          int hijriMonth, int hijriDay) {
        int[] hFrom = gregorianToHijri(from);
        int[] hTo   = gregorianToHijri(to);
        if (hFrom == null || hTo == null) return List.of();

        List<LocalDate> found = new ArrayList<>();
        for (int hYear = hFrom[0]; hYear <= hTo[0]; hYear++) {
            LocalDate greg = hijriToGregorian(hYear, hijriMonth, hijriDay);
            if (greg != null && !greg.isBefore(from) && !greg.isAfter(to)) {
                found.add(greg);
            }
        }
        return found;
    }

    private static Holiday islamicHoliday(String key, IslamicOccurrence occ, String lang) {
        KenatConstants.HolidayInfo info = KenatConstants.HOLIDAY_INFO.get(key);
        List<String> tags = new ArrayList<>(KenatConstants.MOVABLE_HOLIDAYS.getOrDefault(key, List.of()));
        if (!occ.confirmed()) tags.add(HolidayTags.ESTIMATED);
        String name = info != null ? resolve(info.name(), lang) : key;
        String desc = info != null ? resolve(info.description(), lang) : "";
        return new Holiday(key, tags, true, name, desc, occ.ethiopian(), occ.gregorian());
    }

    private static void addIslamicToList(List<Holiday> list, int ethYear, int ethMonth,
                                          String lang, String key) {
        for (IslamicOccurrence occ : findIslamicOccurrences(ethYear, key)) {
            if (occ.ethiopian().month() != ethMonth) continue;
            // only add if not already present at same date
            if (list.stream().noneMatch(x -> x.ethiopian().equals(occ.ethiopian()) && x.key().equals(key))) {
                list.add(islamicHoliday(key, occ, lang));
            }
        }
    }

    private static void addAllIslamicToList(List<Holiday> list, int ethYear, String lang, String key) {
        for (IslamicOccurrence occ : findIslamicOccurrences(ethYear, key)) {
            list.add(islamicHoliday(key, occ, lang));
        }
    }

    private static List<Holiday> deduplicate(List<Holiday> list) {
        Map<String, Holiday> seen = new LinkedHashMap<>();
        for (Holiday h : list) {
            String k = h.ethiopian().year() + "/" + h.ethiopian().month() + "/" + h.ethiopian().day() + ":" + h.key();
            seen.putIfAbsent(k, h);
        }
        return new ArrayList<>(seen.values());
    }

    /**
     * Finds the start and end dates of a specific Hijri month that overlaps with
     * the given Ethiopian year.
     * Mirrors {@code findHijriMonthRanges} in {@code holidays.ts}.
     *
     * @param ethYear    Ethiopian year
     * @param hijriMonth Hijri month (1–12), e.g. 9 = Ramadan
     * @return list of {@link DateRange} records (usually 1–2 entries)
     */
    public static List<DateRange> findHijriMonthRanges(int ethYear, int hijriMonth) {
        GregorianDate ethStart = Conversions.toGC(ethYear, 1, 1);
        GregorianDate ethEnd   = Conversions.toGC(ethYear, 13,
                EthiopianCalendarUtils.getEthiopianDaysInMonth(ethYear, 13));

        List<DateRange> ranges = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();

        for (int gYear = ethStart.year(); gYear <= ethEnd.year(); gYear++) {
            int[] hNow = gregorianToHijri(LocalDate.of(gYear, 1, 1));
            if (hNow == null) continue;
            for (int hYear = hNow[0] - 1; hYear <= hNow[0] + 1; hYear++) {
                LocalDate startGrg = hijriToGregorian(hYear, hijriMonth, 1);
                if (startGrg == null) continue;

                int nextMonth = (hijriMonth == 12) ? 1 : hijriMonth + 1;
                int nextYear  = (hijriMonth == 12) ? hYear + 1 : hYear;
                LocalDate nextMonthFirst = hijriToGregorian(nextYear, nextMonth, 1);
                if (nextMonthFirst == null) continue;
                LocalDate endGrg = nextMonthFirst.minusDays(1);

                EthiopianDate startEC, endEC;
                try {
                    startEC = Conversions.toEC(startGrg);
                    endEC   = Conversions.toEC(endGrg);
                } catch (Exception e) {
                    continue;
                }

                if (startEC.year() != ethYear && endEC.year() != ethYear) continue;

                String key = startEC.year() + "/" + startEC.month() + "/" + startEC.day();
                if (!seen.contains(key)) {
                    seen.add(key);
                    ranges.add(new DateRange(startEC, endEC));
                }
            }
        }
        return ranges;
    }

    private static String resolve(LocalizedText text, String lang) {
        if ("english".equalsIgnoreCase(lang)) return text.english();
        return text.amharic();
    }
}
