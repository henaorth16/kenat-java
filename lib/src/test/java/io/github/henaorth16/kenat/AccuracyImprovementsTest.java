package io.github.henaorth16.kenat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.JulianFields;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Confirmed Islamic dates, year-limited holidays, fasting exceptions and the
 * unrestricted {@code toEC} range. Mirrors the Python port's
 * {@code tests/test_accuracy_improvements.py}.
 */
class AccuracyImprovementsTest {

    private static final Set<String> ISLAMIC = Set.of("eidFitr", "eidAdha", "moulid");

    // --- Islamic holidays ----------------------------------------------------

    @ParameterizedTest
    @ValueSource(strings = {"eidFitr", "eidAdha", "moulid"})
    void everyConfirmedDateIsUsedAndNotEstimated(String key) {
        for (LocalDate d : KenatConstants.CONFIRMED_ISLAMIC_HOLIDAYS.get(key)) {
            int ethYear = Conversions.toEC(d).year();
            GregorianDate g = new GregorianDate(d.getYear(), d.getMonthValue(), d.getDayOfMonth());
            Holiday match = Holidays.getHolidaysForYear(ethYear, "english").stream()
                    .filter(h -> h.key().equals(key) && g.equals(h.gregorian()))
                    .findFirst().orElse(null);
            assertNotNull(match, key + " " + d);
            assertFalse(match.hasTag(HolidayTags.ESTIMATED), key + " " + d);
        }
    }

    @Test
    void unconfirmedIslamicDatesAreTaggedEstimated() {
        // Ethiopian year 2022 (September 2029 - September 2030) is outside the confirmed table.
        List<Holiday> all = Holidays.getHolidaysForYear(2022, "english");
        List<Holiday> islamic = all.stream().filter(h -> ISLAMIC.contains(h.key())).toList();
        assertFalse(islamic.isEmpty());
        assertTrue(islamic.stream().allMatch(h -> h.hasTag(HolidayTags.ESTIMATED)));
        // Christian and state holidays are never estimated.
        assertTrue(all.stream().filter(h -> !ISLAMIC.contains(h.key()))
                .noneMatch(h -> h.hasTag(HolidayTags.ESTIMATED)));
    }

    @Test
    void estimatedFilterReturnsOnlyIslamicHolidays() {
        List<Holiday> estimated = Holidays.getHolidaysForYear(2022, "english", List.of(HolidayTags.ESTIMATED));
        assertFalse(estimated.isEmpty());
        assertTrue(estimated.stream().allMatch(h -> ISLAMIC.contains(h.key())));
    }

    @Test
    void confirmedDatesApplyToSingleLookupMonthListAndIsHoliday() {
        // Eid al-Fitr was observed on 10 April 2024 = Miazia 2, 2016.
        Holiday eid = Holidays.getHoliday("eidFitr", 2016, "english");
        assertEquals(new EthiopianDate(2016, 8, 2), eid.ethiopian());
        assertFalse(eid.hasTag(HolidayTags.ESTIMATED));

        Holiday inMonth = Holidays.getHolidaysInMonth(2016, 8, "english").stream()
                .filter(h -> h.key().equals("eidFitr")).findFirst().orElseThrow();
        assertEquals(2, inMonth.ethiopian().day());
        assertFalse(inMonth.hasTag(HolidayTags.ESTIMATED));

        assertTrue(new Kenat(new EthiopianDate(2016, 8, 2)).isHoliday("english").stream()
                .anyMatch(h -> h.key().equals("eidFitr")));
    }

    @Test
    void ramadan2024EndsTheDayBeforeConfirmedEid() {
        DateRange period = Fasting.getFastingPeriod(FastingKeys.RAMADAN, 2016).orElseThrow();
        assertEquals(new GregorianDate(2024, 4, 9), Conversions.toGC(period.end()));
    }

    // --- Downfall of the Derg ------------------------------------------------

    @ParameterizedTest
    @CsvSource({"1983,false", "1984,true", "2000,true", "2016,true", "2017,false"})
    void dergDownfallOnlyBetween1992And2024(int ethYear, boolean expected) {
        Holiday holiday = Holidays.getHoliday("dergDownfall", ethYear, "english");
        assertEquals(expected, holiday != null);
        if (holiday != null) {
            assertEquals(new EthiopianDate(ethYear, 9, 20), holiday.ethiopian());
            GregorianDate g = Conversions.toGC(ethYear, 9, 20);
            assertEquals(5, g.month());
            assertEquals(28, g.day());
            assertTrue(holiday.hasTag(HolidayTags.PUBLIC));
            assertEquals("Downfall of the Derg", holiday.name());
        }
    }

    @Test
    void dergDownfallInYearAndMonthLists() {
        assertTrue(Holidays.getHolidaysForYear(2010, "english").stream()
                .anyMatch(h -> h.key().equals("dergDownfall")));
        assertTrue(Holidays.getHolidaysForYear(2018, "english").stream()
                .noneMatch(h -> h.key().equals("dergDownfall")));
        assertTrue(Holidays.getHolidaysInMonth(2010, 9, "english").stream()
                .anyMatch(h -> h.key().equals("dergDownfall")));
        assertTrue(Holidays.getHolidaysInMonth(2018, 9, "english").stream()
                .noneMatch(h -> h.key().equals("dergDownfall")));
        assertEquals("dergDownfall", KenatConstants.HOLIDAY_NAMES.get("dergDownfall"));
    }

    // --- Fasting exceptions --------------------------------------------------

    private static List<Integer> yearsWhere(int month, int day, Set<Integer> weekdays) {
        return IntStream.range(1990, 2060)
                .filter(y -> weekdays.contains(EthiopianCalendarUtils.getWeekday(new EthiopianDate(y, month, day))))
                .boxed().toList();
    }

    @Test
    void gennaOnWednesdayOrFridayIsNotAWeeklyFastDay() {
        for (int year : yearsWhere(4, 29, Set.of(3, 5))) {
            if (year % 4 == 0) continue; // year after a leap year: Genna is on Tahsas 28
            assertFalse(Fasting.isTsomeDihnetFastDay(new EthiopianDate(year, 4, 29)), "Genna " + year);
            assertFalse(Fasting.getFastingDays(FastingKeys.TSOME_DIHENET, year, 4).contains(29), "Genna " + year);
        }
        // Genna 2018 (7 January 2026) was a Wednesday.
        assertEquals(DayOfWeek.WEDNESDAY, Conversions.toGCDate(2018, 4, 29).getDayOfWeek());
        assertFalse(Fasting.isTsomeDihnetFastDay(new EthiopianDate(2018, 4, 29)));
    }

    @Test
    void timketOnWednesdayOrFridayMovesTheFastToGahad() {
        List<Integer> years = yearsWhere(5, 11, Set.of(3, 5));
        assertFalse(years.isEmpty());
        for (int year : years) {
            assertFalse(Fasting.isTsomeDihnetFastDay(new EthiopianDate(year, 5, 11)), "Timket " + year);
            DateRange period = Fasting.getFastingPeriod(FastingKeys.GAHAD, year).orElseThrow();
            assertEquals(new EthiopianDate(year, 5, 10), period.start());
            assertEquals(new EthiopianDate(year, 5, 10), period.end());
            assertEquals(List.of(10), Fasting.getFastingDays(FastingKeys.GAHAD, year, 5));
        }
    }

    @Test
    void noGahadWhenTimketIsNotOnWednesdayOrFriday() {
        for (int year : yearsWhere(5, 11, Set.of(0, 1, 2, 4, 6))) {
            assertTrue(Fasting.getFastingPeriod(FastingKeys.GAHAD, year).isEmpty(), "Gahad " + year);
            assertEquals(List.of(), Fasting.getFastingDays(FastingKeys.GAHAD, year, 5));
        }
    }

    @Test
    void otherWednesdaysAndFridaysAreStillFastDays() {
        // Tir 2018: Timket (Tir 11) is a Monday, so every Wednesday and Friday is a fast day.
        List<Integer> days = Fasting.getFastingDays(FastingKeys.TSOME_DIHENET, 2018, 5);
        List<Integer> allWedFri = IntStream.rangeClosed(1, 30)
                .filter(d -> {
                    int w = EthiopianCalendarUtils.getWeekday(new EthiopianDate(2018, 5, d));
                    return w == 3 || w == 5;
                })
                .boxed().toList();
        assertFalse(days.isEmpty());
        assertEquals(allWedFri, days);
    }

    @Test
    void gahadHasFastingInfo() {
        int year = yearsWhere(5, 11, Set.of(3, 5)).get(0);
        Fasting.FastingInfoResult info = Fasting.getFastingInfo(FastingKeys.GAHAD, year, "english").orElseThrow();
        assertTrue(info.name().startsWith("Gahad"));
        assertEquals(new EthiopianDate(year, 5, 10), info.period().start());
    }

    @Test
    void tsomeNebiyatDescriptionEndsOnTheEveOfGenna() {
        String en = KenatConstants.FASTING_INFO.get(FastingKeys.TSOME_NEBIYAT).description().english();
        assertTrue(en.contains("eve of Genna"));
    }

    // --- toEC range ------------------------------------------------------------

    /** JDN of an Ethiopian date. */
    private static long ethiopianJdn(EthiopianDate e) {
        return 1724220L + 365L * (e.year() - 1) + Math.floorDiv(e.year(), 4)
                + 30L * (e.month() - 1) + e.day();
    }

    @ParameterizedTest
    @ValueSource(ints = {1000, 1800, 2500})
    void toEcMatchesTheJdnFormulaFarFrom1900To2100(int gYear) {
        LocalDate start = LocalDate.of(gYear, 1, 1);
        for (int i = 0; i < 400; i++) {
            LocalDate g = start.plusDays(i);
            EthiopianDate e = Conversions.toEC(g);
            long gregJdn = g.getLong(JulianFields.JULIAN_DAY);
            assertEquals(gregJdn, ethiopianJdn(e), g.toString());
            assertEquals(new GregorianDate(g.getYear(), g.getMonthValue(), g.getDayOfMonth()), Conversions.toGC(e));
        }
    }

    @Test
    void jdnFormulaAnchor() {
        assertEquals(2451545L, LocalDate.of(2000, 1, 1).getLong(JulianFields.JULIAN_DAY));
    }

    @Test
    void ethiopianEraStartIsTheEarliestDate() {
        LocalDate eraStart = Conversions.toGCDate(1, 1, 1);
        assertEquals(new EthiopianDate(1, 1, 1), Conversions.toEC(eraStart));
        assertThrows(io.github.henaorth16.kenat.exception.InvalidGregorianDateException.class,
                () -> Conversions.toEC(eraStart.minusDays(1)));
    }

    // --- Distance to holidays that only existed in some years ----------------

    @Test
    void distanceToAHolidayOutsideItsYears() {
        // Pretend today is Tahsas 8, 2019 (17 December 2026): the last Downfall of
        // the Derg holiday was Ginbot 20, 2016 (28 May 2024), 933 days earlier.
        Kenat today = new Kenat(new EthiopianDate(2019, 4, 8));
        assertEquals(new GregorianDate(2026, 12, 17), today.getGregorian());
        Set<DiffUnit> days = java.util.EnumSet.of(DiffUnit.DAYS);

        assertEquals(933, Kenat.distanceToHoliday("dergDownfall", Kenat.HolidayDirection.PAST, days, today).totalDays());
        assertEquals(933, Kenat.distanceToHoliday("dergDownfall", Kenat.HolidayDirection.AUTO, days, today).totalDays());
        io.github.henaorth16.kenat.exception.KenatException e = assertThrows(
                io.github.henaorth16.kenat.exception.KenatException.class,
                () -> Kenat.distanceToHoliday("dergDownfall", Kenat.HolidayDirection.FUTURE, days, today));
        assertFalse(e instanceof io.github.henaorth16.kenat.exception.UnknownHolidayException);
        assertTrue(e.getMessage().contains("No upcoming occurrence of holiday 'dergDownfall' within 200 years"));
        assertThrows(io.github.henaorth16.kenat.exception.UnknownHolidayException.class,
                () -> Kenat.distanceToHoliday("notAHoliday", Kenat.HolidayDirection.AUTO, null, today));
    }

    @Test
    void distanceToNormalHolidaysIsUnchanged() {
        Kenat today = new Kenat(new EthiopianDate(2019, 4, 8));
        Set<DiffUnit> days = java.util.EnumSet.of(DiffUnit.DAYS);
        // Genna 2019 is Tahsas 29: 21 days ahead; Meskel 2019 (Meskerem 17) was 81 days ago.
        assertEquals(21, Kenat.distanceToHoliday("gena", Kenat.HolidayDirection.FUTURE, days, today).totalDays());
        assertEquals(21, Kenat.distanceToHoliday("gena", Kenat.HolidayDirection.AUTO, days, today).totalDays());
        assertEquals(81, Kenat.distanceToHoliday("meskel", Kenat.HolidayDirection.PAST, days, today).totalDays());
    }
}
