package io.github.henaorth16.kenat;

/**
 * A Hijri (Islamic, Umm al-Qura) date. See {@link Hijri}.
 *
 * @param year  Hijri year (AH)
 * @param month Hijri month (1 = Muharram … 12 = Dhu al-Hijjah)
 * @param day   day of month (1–30)
 */
public record HijriDate(int year, int month, int day) {

    /** Formats this date with {@link Hijri#formatHijri(HijriDate, String)}. */
    public String format(String lang) {
        return Hijri.formatHijri(this, lang);
    }

    /** Localized month name; see {@link Hijri#hijriMonthName(int, String)}. */
    public String monthName(String lang) {
        return Hijri.hijriMonthName(month, lang);
    }
}
