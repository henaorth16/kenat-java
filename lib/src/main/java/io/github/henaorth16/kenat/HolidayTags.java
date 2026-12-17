package io.github.henaorth16.kenat;

/**
 * Canonical tag constants for classifying holidays and fasting periods.
 * Mirrors {@code HolidayTags} in {@code constants.ts}.
 */
public final class HolidayTags {

    public static final String PUBLIC    = "public";
    public static final String RELIGIOUS = "religious";
    public static final String CHRISTIAN = "christian";
    public static final String MUSLIM    = "muslim";
    public static final String STATE     = "state";
    public static final String CULTURAL  = "cultural";
    /** Commemorated nationally but not a day off (Proclamation No. 1334/2024). */
    public static final String MEMORIAL  = "memorial";
    /**
     * A calculated Islamic holiday date that has not been confirmed against the
     * date Ethiopia actually observed; it may be off by a day.
     */
    public static final String ESTIMATED = "estimated";
    /**
     * An Islamic observance (not a holiday): a notable day or night, or a
     * period start/end marker such as the start of Ramadan.
     */
    public static final String OBSERVANCE  = "observance";
    /** A voluntary (Sunnah) fast day in Islam. */
    public static final String SUNNAH_FAST = "sunnah-fast";
    /** An optional fast, kept mainly by monastics and the devout (e.g. Tsome Tsige). */
    public static final String OPTIONAL    = "optional";
    public static final String OTHER     = "other";

    /**
     * Marks a monthly Orthodox commemoration that is a <em>nigs</em> (major
     * feast) in the month being rendered.  Applied by {@code MonthGrid} in
     * {@code "christian"} mode; mirrors the {@code 'NIGS'} tag in
     * {@code MonthGrid.ts}.
     */
    public static final String NIGS = "NIGS";

    /**
     * Marks a monthly Orthodox commemoration that is <em>not</em> a nigs in the
     * month being rendered.  Only surfaced when
     * {@code MonthGridConfig.showAllSaints} is enabled; mirrors the
     * {@code 'SAINT_DAY'} tag in {@code MonthGrid.ts}.
     */
    public static final String SAINT_DAY = "SAINT_DAY";

    private HolidayTags() {}
}
