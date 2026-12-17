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
    void timketOnWednesdayOrFridayIsNotAWeeklyFastDay() {
        List<Integer> years = yearsWhere(5, 11, Set.of(3, 5));
        assertFalse(years.isEmpty());
        for (int year : years) {
            assertFalse(Fasting.isTsomeDihnetFastDay(new EthiopianDate(year, 5, 11)), "Timket " + year);
        }
    }

    @Test
    void meskelOnWednesdayOrFridayIsNotAWeeklyFastDay() {
        List<Integer> years = yearsWhere(1, 17, Set.of(3, 5));
        assertFalse(years.isEmpty());
        for (int year : years) {
            assertFalse(Fasting.isTsomeDihnetFastDay(new EthiopianDate(year, 1, 17)), "Meskel " + year);
        }
    }

    @Test
    void gahadIsTheEveOfTimketAndGennaEveryYear() {
        for (int year = 1990; year < 2060; year++) {
            DateRange period = Fasting.getFastingPeriod(FastingKeys.GAHAD, year).orElseThrow();
            assertEquals(new EthiopianDate(year, 5, 10), period.start());
            assertEquals(new EthiopianDate(year, 5, 10), period.end());
            assertEquals(List.of(10), Fasting.getFastingDays(FastingKeys.GAHAD, year, 5));
            int gennaEve = year % 4 == 0 ? 27 : 28;
            assertEquals(new EthiopianDate(year, 4, gennaEve),
                    Fasting.getFastingPeriod(FastingKeys.GAHAD_GENNA, year).orElseThrow().start(), "Genna eve " + year);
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
        Fasting.FastingInfoResult info = Fasting.getFastingInfo(FastingKeys.GAHAD, 2018, "english").orElseThrow();
        assertTrue(info.name().startsWith("Gahad"));
        assertEquals(new EthiopianDate(2018, 5, 10), info.period().start());
        assertTrue(Fasting.getFastingInfo(FastingKeys.GAHAD_GENNA, 2018, "english").orElseThrow()
                .name().startsWith("Gahad"));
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

    // --- Hijri calendar, observances and Muslim mode ---------------------------

    private static LocalDate local(GregorianDate g) {
        return LocalDate.of(g.year(), g.month(), g.day());
    }

    @Test
    void toHijriAndFromHijri() {
        // 17 December 2026 = Tahsas 8, 2019 = 8 Rajab 1448 (Umm al-Qura).
        assertEquals(new HijriDate(1448, 7, 8), Hijri.toHijri(2019, 4, 8));
        assertEquals(new EthiopianDate(2019, 4, 8), Hijri.fromHijri(1448, 7, 8));
        assertEquals(new HijriDate(1448, 7, 7), Hijri.toHijri(2019, 4, 8, -1));
        assertEquals(new EthiopianDate(2019, 4, 8), Hijri.fromHijri(1448, 7, 7, -1));
        assertEquals("1 Ramadan 1447 AH", Hijri.formatHijri(new HijriDate(1447, 9, 1), "english"));
        assertEquals("ረመዳን 1 1447", Hijri.formatHijri(new HijriDate(1447, 9, 1), "amharic"));
        assertEquals("1 رمضان 1447 هـ", Hijri.formatHijri(new HijriDate(1447, 9, 1), "arabic"));
        assertEquals("Rajab", Hijri.hijriMonthName(7, "english"));
        assertEquals(new EthiopianDate(2018, 6, 11), Hijri.fromHijri(1447, 9, 1));
    }

    @ParameterizedTest
    @ValueSource(ints = {3, -3, 5})
    void hijriAdjustmentIsValidated(int adjustment) {
        assertThrows(io.github.henaorth16.kenat.exception.InvalidInputTypeException.class,
                () -> Hijri.toHijri(2019, 4, 8, adjustment));
        assertThrows(io.github.henaorth16.kenat.exception.InvalidInputTypeException.class,
                () -> Hijri.hijriToGregorian(1447, 9, 1, adjustment));
    }

    @Test
    void invalidHijriDate() {
        Class<io.github.henaorth16.kenat.exception.KenatException> kenatError =
                io.github.henaorth16.kenat.exception.KenatException.class;
        assertThrows(kenatError, () -> Hijri.hijriToGregorian(1447, 13, 1));
        assertThrows(kenatError, () -> Hijri.hijriToGregorian(1447, 9, 31));
        assertThrows(kenatError, () -> Hijri.hijriToGregorian(0, 1, 1));
    }

    @Test
    void hijriOutsideUmmAlQuraRangeRoundTrips() {
        for (int year : new int[]{1200, 1320, 1600}) {
            for (int month : new int[]{1, 6, 12}) {
                LocalDate g = Hijri.hijriToGregorian(year, month, 1);
                assertEquals(new HijriDate(year, month, 1), Hijri.gregorianToHijri(g), year + "/" + month);
            }
        }
    }

    @Test
    void islamicObservances2018() {
        java.util.Map<String, Observances.IslamicObservance> obs = new java.util.HashMap<>();
        for (Observances.IslamicObservance o : Observances.getIslamicObservances(2018, null, "english", 0)) {
            if (!o.kind().equals(Observances.KIND_FAST)) obs.put(o.key(), o);
        }
        java.util.function.Function<String, LocalDate> g = key -> local(obs.get(key).gregorian());
        assertEquals(LocalDate.of(2026, 2, 18), g.apply("ramadanStart"));
        // Ramadan ends the day before Eid al-Fitr; Arafah is the day before Eid al-Adha.
        LocalDate eidFitr = local(Holidays.getHoliday("eidFitr", 2018).gregorian());
        LocalDate eidAdha = local(Holidays.getHoliday("eidAdha", 2018).gregorian());
        assertEquals(eidFitr.minusDays(1), g.apply("ramadanEnd"));
        assertEquals(eidFitr.plusDays(1), g.apply("shawwalSixStart"));
        assertEquals(eidFitr.plusDays(6), g.apply("shawwalSixEnd"));
        assertEquals(eidAdha.minusDays(1), g.apply("arafah"));
        assertEquals(eidAdha.minusDays(9), g.apply("dhulHijjahStart"));
        assertEquals(eidAdha, g.apply("dhulHijjahEnd"));
        assertEquals(9, obs.get("laylatAlQadr").hijri().month());
        assertEquals(27, obs.get("laylatAlQadr").hijri().day());
        assertEquals(new HijriDate(1448, 1, 1), obs.get("islamicNewYear").hijri());
        assertEquals("Ramadan begins", obs.get("ramadanStart").name());
        assertEquals(Observances.KIND_START, obs.get("ramadanStart").kind());
        assertEquals(Observances.KIND_END, obs.get("ramadanEnd").kind());
    }

    @Test
    void sunnahFastsSkipRamadanEidAndTashriq() {
        List<Observances.IslamicObservance> fasts = Observances.getIslamicObservances(2018, null, "english", 0).stream()
                .filter(o -> o.key().equals("ayyamAlBid") || o.key().equals("mondayThursdayFast"))
                .toList();
        assertFalse(fasts.isEmpty());
        LocalDate eidFitr = local(Holidays.getHoliday("eidFitr", 2018).gregorian());
        LocalDate eidAdha = local(Holidays.getHoliday("eidAdha", 2018).gregorian());
        Set<LocalDate> blocked = Set.of(eidFitr, eidAdha, eidAdha.plusDays(1), eidAdha.plusDays(2), eidAdha.plusDays(3));
        for (Observances.IslamicObservance o : fasts) {
            assertNotEquals(9, o.hijri().month());
            assertFalse(blocked.contains(local(o.gregorian())), o.toString());
            assertTrue(o.tags().contains(HolidayTags.SUNNAH_FAST));
        }
    }

    @Test
    void observancesAreSortedByDateThenKey() {
        List<Observances.IslamicObservance> all = Observances.getIslamicObservances(2018, null, "english", 0);
        for (int i = 1; i < all.size(); i++) {
            LocalDate a = local(all.get(i - 1).gregorian());
            LocalDate b = local(all.get(i).gregorian());
            assertTrue(a.isBefore(b) || (a.equals(b) && all.get(i - 1).key().compareTo(all.get(i).key()) < 0));
        }
    }

    private static MonthGrid.MonthGridConfig muslimConfig(int year, int month) {
        return new MonthGrid.MonthGridConfig(year, month, 1, false, "english", null, "muslim", false);
    }

    private static java.util.Map<Integer, MonthGrid.MonthGridDay> byDay(MonthGrid.MonthGridResult grid) {
        java.util.Map<Integer, MonthGrid.MonthGridDay> map = new java.util.HashMap<>();
        for (MonthGrid.MonthGridDay d : grid.days()) {
            if (d != null) map.put(Integer.parseInt(d.ethiopian().day()), d);
        }
        return map;
    }

    @Test
    void muslimModeGridShowsHijriAndObservances() {
        MonthGrid.MonthGridResult grid = MonthGrid.create(muslimConfig(2018, 7));
        assertEquals(List.of(9, 10), grid.hijriMonths().stream().map(MonthGrid.HijriMonth::month).toList());
        java.util.Map<Integer, MonthGrid.MonthGridDay> days = byDay(grid);
        assertTrue(days.values().stream().allMatch(d -> d.hijri() != null));
        assertEquals(1, days.get(11).hijri().day());
        assertEquals("Shawwal", days.get(11).hijri().monthName());
        List<String> keys11 = days.get(11).holidays().stream().map(Holiday::key).toList();
        assertTrue(keys11.containsAll(List.of("eidFitr", "jummah")), keys11.toString());
        assertTrue(days.get(10).holidays().stream().anyMatch(h -> h.key().equals("ramadanEnd")));
        // up()/down() keep the Muslim-mode settings
        assertNotNull(grid.up().hijriMonths());
        assertEquals(muslimConfig(2018, 7).withHijriAdjustment(1).withYearMonth(2018, 8),
                MonthGrid.create(muslimConfig(2018, 7).withHijriAdjustment(1)).up().config());
    }

    @Test
    void gridHijriAdjustmentMovesLabelsAndEstimatedEid() {
        MonthGrid.MonthGridResult base  = MonthGrid.create(muslimConfig(2018, 7));
        MonthGrid.MonthGridResult later = MonthGrid.create(muslimConfig(2018, 7).withHijriAdjustment(-1));
        java.util.function.Function<MonthGrid.MonthGridResult, List<Integer>> eidDay = grid -> grid.days().stream()
                .filter(d -> d != null && d.holidays().stream().anyMatch(h -> h.key().equals("eidFitr")))
                .map(d -> Integer.parseInt(d.ethiopian().day()))
                .toList();
        assertEquals(List.of(11), eidDay.apply(base));
        assertEquals(List.of(12), eidDay.apply(later)); // estimated (2026) Eid moves one day later
        assertEquals(byDay(base).get(1).hijri().day() - 1, byDay(later).get(1).hijri().day());
    }

    @Test
    void otherModesHaveNoHijriUnlessAsked() {
        MonthGrid.MonthGridResult christian = MonthGrid.create(
                new MonthGrid.MonthGridConfig(2018, 7, 1, false, "english", null, "christian", false));
        assertNull(christian.hijriMonths());
        assertTrue(christian.days().stream().allMatch(d -> d == null || d.hijri() == null));
        MonthGrid.MonthGridResult shown = MonthGrid.create(new MonthGrid.MonthGridConfig(2018, 7).withShowHijri(true));
        assertNotNull(shown.hijriMonths());
        MonthGrid.MonthGridResult hidden = MonthGrid.create(muslimConfig(2018, 7).withShowHijri(false));
        assertNull(hidden.hijriMonths());
    }

    @Test
    void invalidHijriAdjustmentInGrid() {
        assertThrows(io.github.henaorth16.kenat.exception.InvalidGridConfigException.class,
                () -> MonthGrid.create(muslimConfig(2018, 7).withHijriAdjustment(5)));
    }

    @Test
    void islamicHolidaysUseUmmAlQura() {
        // Unconfirmed years use the Umm al-Qura date: 1 Shawwal 1451 and 10 Dhu al-Hijjah 1451.
        LocalDate fitr = Hijri.hijriToGregorian(1451, 10, 1);
        Holiday h = Holidays.getHolidaysForYear(Conversions.toEC(fitr).year(), "english").stream()
                .filter(x -> x.key().equals("eidFitr") && local(x.gregorian()).equals(fitr))
                .findFirst().orElseThrow();
        assertTrue(h.hasTag(HolidayTags.ESTIMATED));
        DateRange ramadan = Fasting.getFastingPeriod(FastingKeys.RAMADAN, 2018).orElseThrow();
        assertEquals(Conversions.toEC(LocalDate.of(2026, 2, 18)), ramadan.start());
    }

    // --- New Orthodox fasts ------------------------------------------------------

    @Test
    void lentPartsCoverGreatLent() {
        DateRange lent    = Fasting.getFastingPeriod(FastingKeys.ABIY_TSOME, 2018).orElseThrow();
        DateRange hirkal  = Fasting.getFastingPeriod(FastingKeys.TSOME_HIRKAL, 2018).orElseThrow();
        DateRange arba    = Fasting.getFastingPeriod(FastingKeys.TSOME_ARBA, 2018).orElseThrow();
        DateRange himamat = Fasting.getFastingPeriod(FastingKeys.HIMAMAT, 2018).orElseThrow();
        assertEquals(lent.start(), hirkal.start());
        assertEquals(lent.end(), himamat.end());
        assertEquals(List.of(8, 40, 7), java.util.stream.Stream.of(hirkal, arba, himamat)
                .map(p -> DayArithmetic.diffInDays(p.end(), p.start()) + 1).toList());
        assertEquals(arba.start(), DayArithmetic.addDays(hirkal.end(), 1));
        assertEquals(himamat.start(), DayArithmetic.addDays(arba.end(), 1));
        assertEquals(BahireHasab.getBahireHasab(2018).movableFeasts().get("hosanna").ethiopian(), himamat.start());
    }

    @Test
    void filsetaAndTsomeTsige() {
        assertEquals(new EthiopianDate(2018, 12, 15),
                Fasting.getFastingPeriod(FastingKeys.FILSETA, 2018).orElseThrow().end());
        DateRange tsige = Fasting.getFastingPeriod(FastingKeys.TSOME_TSIGE, 2018).orElseThrow();
        assertEquals(new DateRange(new EthiopianDate(2018, 1, 26), new EthiopianDate(2018, 3, 6)), tsige);
        assertEquals(IntStream.rangeClosed(1, 30).boxed().toList(),
                Fasting.getFastingDays(FastingKeys.TSOME_TSIGE, 2018, 2));
        assertEquals(List.of(26, 27, 28, 29, 30), Fasting.getFastingDays(FastingKeys.TSOME_TSIGE, 2018, 1));
        assertTrue(Fasting.getFastingInfo(FastingKeys.TSOME_TSIGE, 2018, "english").orElseThrow()
                .tags().contains(HolidayTags.OPTIONAL));
    }
}
