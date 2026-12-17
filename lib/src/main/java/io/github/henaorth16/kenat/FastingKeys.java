package io.github.henaorth16.kenat;

/**
 * Canonical string keys identifying each fasting period.
 * Mirrors {@code FastingKeys} in {@code constants.ts}.
 */
public final class FastingKeys {

    public static final String ABIY_TSOME     = "ABIY_TSOME";
    public static final String TSOME_HAWARYAT = "TSOME_HAWARYAT";
    public static final String TSOME_NEBIYAT  = "TSOME_NEBIYAT";
    public static final String NINEVEH        = "NINEVEH";
    public static final String FILSETA        = "FILSETA";
    public static final String RAMADAN        = "RAMADAN";
    public static final String TSOME_DIHENET  = "TSOME_DIHENET";
    /** Gahad: the eve of Timket (Tir 10), a fast day every year. */
    public static final String GAHAD          = "GAHAD";
    /** The eve of Genna (Tahsas 28, or 27 in the year after a leap year), every year. */
    public static final String GAHAD_GENNA    = "GAHAD_GENNA";
    /** Tsome Hirkal: the first 8 days of Great Lent. */
    public static final String TSOME_HIRKAL   = "TSOME_HIRKAL";
    /** Tsome Arba: the 40 days of Great Lent after Tsome Hirkal. */
    public static final String TSOME_ARBA     = "TSOME_ARBA";
    /** Himamat: Holy Week, the last 7 days of Great Lent. */
    public static final String HIMAMAT        = "HIMAMAT";
    /** Tsome Tsige: optional fast from Meskerem 26 to Hidar 6. */
    public static final String TSOME_TSIGE    = "TSOME_TSIGE";

    private FastingKeys() {}
}
