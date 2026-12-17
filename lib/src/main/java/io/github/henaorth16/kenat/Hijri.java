package io.github.henaorth16.kenat;

import io.github.henaorth16.kenat.exception.InvalidInputTypeException;
import io.github.henaorth16.kenat.exception.KenatException;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Hijri (Islamic) calendar support based on the Umm al-Qura calendar.
 *
 * <p>The same month table is embedded in every Kenat port, so all of them show
 * the same Hijri date for a given day. It covers 1 Muharram 1343 AH (1 August
 * 1924) to the end of 1500 AH (October 2077). Outside that range the tabular
 * (arithmetic) Islamic calendar is used.
 *
 * <p>The real start of a Hijri month depends on moon sighting and can differ
 * from Umm al-Qura by a day or two locally. Every method has an overload taking
 * an {@code adjustment} (-2..2): the number of days to shift the Hijri calendar
 * by. With {@code adjustment = -1} the Hijri date shown for a day is the previous
 * day's Umm al-Qura date (the month starts one day later).
 *
 * <p>All methods are static; the class is not instantiable.
 */
public final class Hijri {

    private Hijri() {}

    /** First Hijri year covered by the Umm al-Qura table. */
    public static final int UMM_AL_QURA_FIRST_YEAR = 1343;
    /** Last Hijri year covered by the Umm al-Qura table. */
    public static final int UMM_AL_QURA_LAST_YEAR = 1500;
    /** Gregorian date of 1 Muharram 1343. */
    public static final LocalDate UMM_AL_QURA_FIRST_DAY = LocalDate.of(1924, 8, 1);

    /**
     * One digit per month from Muharram 1343 to Dhu al-Hijjah 1500: month length
     * minus 28 (so 1 = 29 days, 2 = 30 days; a few early months are 28 or 31 days).
     */
    static final String UMM_AL_QURA_MONTH_LENGTHS =
            "212212220222112121212121212131202212112212211221112212212211212121221130212121222032121211212212"
            + "212121112212212121212121212212122112121212212121212121212212112121221121212121212122221211211221"
            + "222121121121212121212122212121212121212121212121212121212122212121202221212121212122212121212121"
            + "212121212121212121212122212121221221212121212121212112121222121212112122121212121212212121221122"
            + "212121211221121122212121211212122122212121212121121212121212212121212121212212112121212212211212"
            + "121221212121212121212121212211212221221121212122112121212122122121212121212121212122212121221211"
            + "212121212122112121212122212111212122212121211221212212112121212221211212121221212121212121221212"
            + "121212121221221211212122121212112121222121211212122212121121122122212112112212212121212121212212"
            + "121212121212212121211212212212121121212221212112121221221211211221222121121122122122112112122212"
            + "121211212212212121211212212122121211212122212121121212212212121121222212112111222212211211122212"
            + "212121121212212212112121212212122121121212212212112121221221211211222122121121122122122112121212"
            + "122121212112122212121211212212212121121212212211212121212212121212121212212211212112212221121121"
            + "212221212112121222121211212122122121121212122121212121212122121221121212122212112112122212211211"
            + "212221212121121221221212112121221221212112121221221211212121222121121212122211212121122212121212"
            + "112212122121211212122212121121122122212112112212221211211221221212121122121221212121212121212212"
            + "121121221221212112121222121211211222212121121212212212112121212212121212112212212211211221212221"
            + "121121221221212121121221212212112121221221211212121222121121121222122112112122122211211212212212"
            + "121121212212122112121212122122121121212212212112112212221211211221221221121122121222112121212122"
            + "121212112122122121211212122212121121212212212112121212212122112121212212211212112212221121121212"
            + "221212112121222121211212122122112121212122121212121212121221221121121222";

    /**
     * Hijri month names by language ({@code english}, {@code amharic},
     * {@code arabic}), Muharram first.
     */
    public static final Map<String, List<String>> HIJRI_MONTH_NAMES = Map.of(
            "english", List.of(
                    "Muharram", "Safar", "Rabi' al-Awwal", "Rabi' al-Thani", "Jumada al-Ula", "Jumada al-Akhirah",
                    "Rajab", "Sha'ban", "Ramadan", "Shawwal", "Dhu al-Qa'dah", "Dhu al-Hijjah"),
            "amharic", List.of(
                    "ሙሐረም", "ሰፈር", "ረቢዑል አወል", "ረቢዑል አኺር", "ጁማደል ኡላ", "ጁማደል አኺራ",
                    "ረጀብ", "ሻዕባን", "ረመዳን", "ሸዋል", "ዙልቂዕዳ", "ዙልሒጃ"),
            "arabic", List.of(
                    "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
                    "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة")
    );

    /** Epoch day of the first day of each Umm al-Qura month, plus the day after the last. */
    private static final long[] MONTH_STARTS;

    static {
        MONTH_STARTS = new long[UMM_AL_QURA_MONTH_LENGTHS.length() + 1];
        long day = UMM_AL_QURA_FIRST_DAY.toEpochDay();
        for (int i = 0; i < UMM_AL_QURA_MONTH_LENGTHS.length(); i++) {
            MONTH_STARTS[i] = day;
            day += 28 + (UMM_AL_QURA_MONTH_LENGTHS.charAt(i) - '0');
        }
        MONTH_STARTS[MONTH_STARTS.length - 1] = day;
    }

    /** JDN of 1 Muharram 1 AH (16 July 622, Julian) in the tabular calendar. */
    private static final long TABULAR_EPOCH = 1948440L;
    /** JDN of the {@link LocalDate} epoch day 0 (1970-01-01). */
    private static final long EPOCH_DAY_JDN = 2440588L;

    // -----------------------------------------------------------------------
    // Public API
    // -----------------------------------------------------------------------

    /**
     * Number of days (29 or 30) in a Hijri month.
     *
     * @param year  Hijri year
     * @param month Hijri month (1–12)
     * @return month length in days
     */
    public static int hijriMonthLength(int year, int month) {
        if (month < 1 || month > 12) {
            throw new KenatException("Invalid Hijri month: " + month);
        }
        if (year >= UMM_AL_QURA_FIRST_YEAR && year <= UMM_AL_QURA_LAST_YEAR) {
            return 28 + (UMM_AL_QURA_MONTH_LENGTHS.charAt((year - UMM_AL_QURA_FIRST_YEAR) * 12 + month - 1) - '0');
        }
        int nextYear  = month == 12 ? year + 1 : year;
        int nextMonth = month == 12 ? 1 : month + 1;
        return (int) (tabularToJdn(nextYear, nextMonth, 1) - tabularToJdn(year, month, 1));
    }

    /** Hijri date of a Gregorian date. */
    public static HijriDate gregorianToHijri(LocalDate date) {
        return gregorianToHijri(date, 0);
    }

    /**
     * Hijri date of a Gregorian date, shifted by {@code adjustment} days.
     *
     * @param date       Gregorian date
     * @param adjustment Hijri day adjustment, -2..2
     * @return the Hijri date
     */
    public static HijriDate gregorianToHijri(LocalDate date, int adjustment) {
        validateAdjustment(adjustment);
        return fromEpochDay(date.toEpochDay() + adjustment);
    }

    /** Hijri date of a Gregorian date. */
    public static HijriDate gregorianToHijri(GregorianDate date) {
        return gregorianToHijri(date, 0);
    }

    /** Hijri date of a Gregorian date, shifted by {@code adjustment} days (-2..2). */
    public static HijriDate gregorianToHijri(GregorianDate date, int adjustment) {
        return gregorianToHijri(LocalDate.of(date.year(), date.month(), date.day()), adjustment);
    }

    /** Gregorian date of a Hijri date. */
    public static LocalDate hijriToGregorian(int year, int month, int day) {
        return hijriToGregorian(year, month, day, 0);
    }

    /**
     * Gregorian date of a Hijri date.
     *
     * @param year       Hijri year (1 or later)
     * @param month      Hijri month (1–12)
     * @param day        Hijri day (1 to the month's length)
     * @param adjustment Hijri day adjustment, -2..2
     * @return the Gregorian date
     * @throws KenatException if the Hijri date is invalid
     */
    public static LocalDate hijriToGregorian(int year, int month, int day, int adjustment) {
        validateAdjustment(adjustment);
        if (year < 1 || month < 1 || month > 12 || day < 1 || day > hijriMonthLength(year, month)) {
            throw new KenatException("Invalid Hijri date: " + year + "/" + month + "/" + day);
        }
        return LocalDate.ofEpochDay(toEpochDay(year, month, day) - adjustment);
    }

    /** Gregorian date of a Hijri date. */
    public static LocalDate hijriToGregorian(HijriDate date) {
        return hijriToGregorian(date.year(), date.month(), date.day(), 0);
    }

    /** Hijri date of an Ethiopian date. */
    public static HijriDate toHijri(int ethYear, int ethMonth, int ethDay) {
        return toHijri(ethYear, ethMonth, ethDay, 0);
    }

    /** Hijri date of an Ethiopian date, shifted by {@code adjustment} days (-2..2). */
    public static HijriDate toHijri(int ethYear, int ethMonth, int ethDay, int adjustment) {
        return gregorianToHijri(Conversions.toGCDate(ethYear, ethMonth, ethDay), adjustment);
    }

    /** Hijri date of an Ethiopian date. */
    public static HijriDate toHijri(EthiopianDate date) {
        return toHijri(date.year(), date.month(), date.day(), 0);
    }

    /** Ethiopian date of a Hijri date. */
    public static EthiopianDate fromHijri(int hYear, int hMonth, int hDay) {
        return fromHijri(hYear, hMonth, hDay, 0);
    }

    /** Ethiopian date of a Hijri date, with an adjustment of -2..2 days. */
    public static EthiopianDate fromHijri(int hYear, int hMonth, int hDay, int adjustment) {
        return Conversions.toEC(hijriToGregorian(hYear, hMonth, hDay, adjustment));
    }

    /**
     * Name of a Hijri month.
     *
     * @param month Hijri month (1–12)
     * @param lang  {@code english}, {@code amharic} or {@code arabic}; anything
     *              else falls back to English
     * @return the month name
     */
    public static String hijriMonthName(int month, String lang) {
        List<String> names = HIJRI_MONTH_NAMES.getOrDefault(
                lang == null ? "english" : lang.toLowerCase(java.util.Locale.ROOT),
                HIJRI_MONTH_NAMES.get("english"));
        return names.get(month - 1);
    }

    /**
     * Formats a Hijri date: {@code "1 Ramadan 1447 AH"} (english),
     * {@code "ረመዳን 1 1447"} (amharic) or {@code "1 رمضان 1447 هـ"} (arabic).
     *
     * @param hijri the Hijri date
     * @param lang  language
     * @return the formatted date
     */
    public static String formatHijri(HijriDate hijri, String lang) {
        String name = hijriMonthName(hijri.month(), lang);
        if ("amharic".equalsIgnoreCase(lang)) {
            return name + " " + hijri.day() + " " + hijri.year();
        }
        if ("arabic".equalsIgnoreCase(lang)) {
            return hijri.day() + " " + name + " " + hijri.year() + " هـ";
        }
        return hijri.day() + " " + name + " " + hijri.year() + " AH";
    }

    // -----------------------------------------------------------------------
    // Internals
    // -----------------------------------------------------------------------

    /** Throws {@link InvalidInputTypeException} unless {@code adjustment} is in -2..2. */
    static void validateAdjustment(int adjustment) {
        if (adjustment < -2 || adjustment > 2) {
            throw InvalidInputTypeException.forValue("hijri", "adjustment", "integer from -2 to 2", adjustment);
        }
    }

    private static HijriDate fromEpochDay(long epochDay) {
        if (epochDay >= MONTH_STARTS[0] && epochDay < MONTH_STARTS[MONTH_STARTS.length - 1]) {
            int lo = 0, hi = MONTH_STARTS.length - 2;
            while (lo < hi) { // last month start <= epochDay
                int mid = (lo + hi + 1) >>> 1;
                if (MONTH_STARTS[mid] <= epochDay) lo = mid; else hi = mid - 1;
            }
            return new HijriDate(UMM_AL_QURA_FIRST_YEAR + lo / 12, lo % 12 + 1,
                    (int) (epochDay - MONTH_STARTS[lo] + 1));
        }
        return tabularFromJdn(epochDay + EPOCH_DAY_JDN);
    }

    private static long toEpochDay(int year, int month, int day) {
        if (year >= UMM_AL_QURA_FIRST_YEAR && year <= UMM_AL_QURA_LAST_YEAR) {
            return MONTH_STARTS[(year - UMM_AL_QURA_FIRST_YEAR) * 12 + month - 1] + day - 1;
        }
        return tabularToJdn(year, month, day) - EPOCH_DAY_JDN;
    }

    private static long tabularToJdn(long year, long month, long day) {
        return day + Math.floorDiv(59 * (month - 1) + 1, 2) + 354 * (year - 1)
                + Math.floorDiv(3 + 11 * year, 30) + TABULAR_EPOCH - 1;
    }

    private static HijriDate tabularFromJdn(long jdn) {
        long year = Math.floorDiv(30 * (jdn - TABULAR_EPOCH) + 10646, 10631);
        // ceil(2 * (jdn - 29 - start of year) / 59) + 1, clamped to 1..12
        long month = -Math.floorDiv(-(jdn - 29 - tabularToJdn(year, 1, 1)) * 2, 59) + 1;
        month = Math.max(1, Math.min(12, month));
        long day = jdn - tabularToJdn(year, month, 1) + 1;
        return new HijriDate((int) year, (int) month, (int) day);
    }
}
