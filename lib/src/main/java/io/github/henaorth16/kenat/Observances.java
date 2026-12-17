package io.github.henaorth16.kenat;

import io.github.henaorth16.kenat.exception.InvalidInputTypeException;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.*;

/**
 * Islamic observances for Muslim mode: notable days and nights, Ramadan's start
 * and end, the first ten days of Dhul Hijjah, and Sunnah (voluntary) fast days.
 *
 * <p>Hijri dates come from the Umm al-Qura calendar ({@link Hijri}), shifted by
 * the optional {@code hijriAdjustment} (-2..2). Days tied to an Eid (end of
 * Ramadan, six days of Shawwal, Day of Arafah, first ten of Dhul Hijjah) follow
 * the Eid date Kenat reports, so they use Ethiopia's observed Eid when it is
 * known; an unconfirmed Eid moves by {@code -hijriAdjustment} days.
 *
 * <p>All methods are static; the class is not instantiable.
 */
public final class Observances {

    private Observances() {}

    /** A notable day. */
    public static final String KIND_DAY   = "day";
    /** A notable night (observed from the evening before). */
    public static final String KIND_NIGHT = "night";
    /** A Sunnah fast day. */
    public static final String KIND_FAST  = "fast";
    /** The start of a period (e.g. Ramadan). */
    public static final String KIND_START = "start";
    /** The end of a period. */
    public static final String KIND_END   = "end";

    /**
     * One Islamic observance.
     *
     * @param key         observance key (see {@link KenatConstants#ISLAMIC_OBSERVANCE_INFO})
     * @param kind        {@code day}, {@code night}, {@code fast}, {@code start} or {@code end}
     * @param name        localized name
     * @param description localized description
     * @param tags        tags: {@code muslim}, {@code religious} and {@code observance}
     *                    and/or {@code sunnah-fast}
     * @param ethiopian   Ethiopian date
     * @param gregorian   Gregorian date
     * @param hijri       Hijri date (with the adjustment applied)
     */
    public record IslamicObservance(
            String key,
            String kind,
            String name,
            String description,
            List<String> tags,
            EthiopianDate ethiopian,
            GregorianDate gregorian,
            HijriDate hijri
    ) {
        /** Canonical constructor — makes the tags list immutable. */
        public IslamicObservance {
            tags = tags == null ? List.of() : List.copyOf(tags);
        }

        /** This observance as a {@link Holiday} (as shown in a Muslim-mode month grid). */
        public Holiday toHoliday() {
            return new Holiday(key, tags, true, name, description, ethiopian, gregorian);
        }
    }

    private static final List<String> OBSERVANCE = List.of(
            HolidayTags.MUSLIM, HolidayTags.RELIGIOUS, HolidayTags.OBSERVANCE);
    private static final List<String> SUNNAH = List.of(
            HolidayTags.MUSLIM, HolidayTags.RELIGIOUS, HolidayTags.SUNNAH_FAST);
    private static final List<String> BOTH = List.of(
            HolidayTags.MUSLIM, HolidayTags.RELIGIOUS, HolidayTags.OBSERVANCE, HolidayTags.SUNNAH_FAST);

    private record Fixed(String key, String kind, List<String> tags) {}

    /** (hijri month * 100 + hijri day) → observance on that Hijri date. */
    private static final Map<Integer, Fixed> BY_HIJRI_DATE = Map.of(
            101,  new Fixed("islamicNewYear", KIND_DAY,   OBSERVANCE),
            109,  new Fixed("tasua",          KIND_FAST,  SUNNAH),
            110,  new Fixed("ashura",         KIND_DAY,   BOTH),
            727,  new Fixed("israMiraj",      KIND_NIGHT, OBSERVANCE),
            815,  new Fixed("midShaban",      KIND_NIGHT, OBSERVANCE),
            901,  new Fixed("ramadanStart",   KIND_START, OBSERVANCE),
            927,  new Fixed("laylatAlQadr",   KIND_NIGHT, OBSERVANCE)
    );

    /** Islamic observances in an Ethiopian year, in Amharic, with no adjustment. */
    public static List<IslamicObservance> getIslamicObservances(int ethYear) {
        return getIslamicObservances(ethYear, null, "amharic", 0);
    }

    /**
     * Islamic observances in an Ethiopian year, or in one month of it.
     *
     * @param ethYear         Ethiopian year
     * @param ethMonth        Ethiopian month (1–13), or {@code null} for the whole year
     * @param lang            {@code "amharic"} or {@code "english"} for names and descriptions
     * @param hijriAdjustment Hijri day adjustment, -2..2 (see {@link Hijri})
     * @return observances sorted by date, then key
     */
    public static List<IslamicObservance> getIslamicObservances(int ethYear, Integer ethMonth,
                                                                 String lang, int hijriAdjustment) {
        LocalDate start;
        LocalDate end;
        if (ethMonth == null) {
            start = EthiopianCalendarUtils.ethiopianNewYearDate(ethYear);
            end   = EthiopianCalendarUtils.ethiopianNewYearDate(ethYear + 1).minusDays(1);
        } else {
            if (ethMonth < 1 || ethMonth > 13) {
                throw InvalidInputTypeException.forValue(
                        "getIslamicObservances", "ethMonth", "number between 1 and 13", ethMonth);
            }
            start = Conversions.toGCDate(ethYear, ethMonth, 1);
            end   = start.plusDays(EthiopianCalendarUtils.getEthiopianDaysInMonth(ethYear, ethMonth) - 1);
        }
        Hijri.validateAdjustment(hijriAdjustment);

        // (date, key) → entry, ordered by date then key
        TreeMap<String, IslamicObservance> found = new TreeMap<>();
        final LocalDate from = start, to = end;
        Adder add = (key, kind, tags, date) -> {
            if (date.isBefore(from) || date.isAfter(to)) return;
            found.put(String.format("%012d|%s", date.toEpochDay() + 1_000_000_000L, key),
                    entry(key, kind, tags, date, lang, hijriAdjustment));
        };

        // Days that depend on an Eid follow Kenat's Eid dates.
        Set<LocalDate> noSunnahFast = new HashSet<>();
        for (LocalDate eid : eidDates("eidFitr", ethYear - 1, ethYear + 1, hijriAdjustment)) {
            add.add("ramadanEnd", KIND_END, OBSERVANCE, eid.minusDays(1));
            add.add("shawwalSixStart", KIND_START, SUNNAH, eid.plusDays(1));
            add.add("shawwalSixEnd", KIND_END, SUNNAH, eid.plusDays(6));
            noSunnahFast.add(eid);
        }
        for (LocalDate eid : eidDates("eidAdha", ethYear - 1, ethYear + 1, hijriAdjustment)) {
            add.add("dhulHijjahStart", KIND_START, OBSERVANCE, eid.minusDays(9));
            add.add("arafah", KIND_DAY, BOTH, eid.minusDays(1));
            add.add("dhulHijjahEnd", KIND_END, OBSERVANCE, eid);
            // Eid al-Adha and the three days of Tashriq are not fast days.
            for (int i = 0; i < 4; i++) noSunnahFast.add(eid.plusDays(i));
        }

        for (LocalDate day = start; !day.isAfter(end); day = day.plusDays(1)) {
            HijriDate h = Hijri.gregorianToHijri(day, hijriAdjustment);
            Fixed fixed = BY_HIJRI_DATE.get(h.month() * 100 + h.day());
            if (fixed != null) add.add(fixed.key(), fixed.kind(), fixed.tags(), day);
            // Ramadan is an obligatory fast, so Sunnah fasts are not marked in it.
            if (h.month() != 9 && !noSunnahFast.contains(day)) {
                if (h.day() >= 13 && h.day() <= 15) add.add("ayyamAlBid", KIND_FAST, SUNNAH, day);
                DayOfWeek dow = day.getDayOfWeek();
                if (dow == DayOfWeek.MONDAY || dow == DayOfWeek.THURSDAY) {
                    add.add("mondayThursdayFast", KIND_FAST, SUNNAH, day);
                }
            }
        }
        return List.copyOf(found.values());
    }

    @FunctionalInterface
    private interface Adder {
        void add(String key, String kind, List<String> tags, LocalDate date);
    }

    /**
     * Gregorian dates of an Eid for Ethiopian years {@code firstYear..lastYear}.
     * A calculated (unconfirmed) date moves with the Hijri adjustment.
     */
    private static SortedSet<LocalDate> eidDates(String key, int firstYear, int lastYear, int adjustment) {
        SortedSet<LocalDate> dates = new TreeSet<>();
        for (int year = firstYear; year <= lastYear; year++) {
            for (Holidays.IslamicOccurrence occ : Holidays.findIslamicOccurrences(year, key)) {
                GregorianDate g = occ.gregorian();
                LocalDate d = LocalDate.of(g.year(), g.month(), g.day());
                if (!occ.confirmed()) d = d.minusDays(adjustment);
                dates.add(d);
            }
        }
        return dates;
    }

    private static IslamicObservance entry(String key, String kind, List<String> tags,
                                           LocalDate date, String lang, int adjustment) {
        KenatConstants.HolidayInfo info = KenatConstants.ISLAMIC_OBSERVANCE_INFO.get(key);
        boolean english = "english".equalsIgnoreCase(lang);
        return new IslamicObservance(
                key, kind,
                english ? info.name().english() : info.name().amharic(),
                english ? info.description().english() : info.description().amharic(),
                tags,
                Conversions.toEC(date),
                new GregorianDate(date.getYear(), date.getMonthValue(), date.getDayOfMonth()),
                Hijri.gregorianToHijri(date, adjustment));
    }
}
