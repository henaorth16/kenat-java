package io.github.henaorth16.kenat;

import io.github.henaorth16.kenat.internal.Json;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks Kenat against {@code reference-data.json}, the expected values shared by
 * every Kenat port (generated from independent sources by the Python port's
 * {@code tools/generate_reference_data.py}).
 *
 * <p>The fixture is read with the library's own dependency-free
 * {@link Json} reader, so no JSON library is needed even for tests.
 */
class SharedReferenceDataTest {

    private static final Map<String, Object> DATA = load();

    private static Map<String, Object> load() {
        try (InputStream in = SharedReferenceDataTest.class.getResourceAsStream("/reference-data.json")) {
            assertNotNull(in, "reference-data.json not found on the test classpath");
            return Json.parseObject(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> obj(Object o) {
        return (Map<String, Object>) o;
    }

    @SuppressWarnings("unchecked")
    private static List<Object> list(Object o) {
        return (List<Object>) o;
    }

    private static int num(Object o) {
        return ((Number) o).intValue();
    }

    private static EthiopianDate eth(Object o) {
        List<Object> l = list(o);
        return new EthiopianDate(num(l.get(0)), num(l.get(1)), num(l.get(2)));
    }

    private static GregorianDate greg(Object iso) {
        LocalDate d = LocalDate.parse((String) iso);
        return new GregorianDate(d.getYear(), d.getMonthValue(), d.getDayOfMonth());
    }

    private static List<String> sortedKeys(List<Holiday> holidays) {
        List<String> keys = new ArrayList<>(holidays.stream().map(Holiday::key).toList());
        Collections.sort(keys);
        return keys;
    }

    @Test
    void conversions() {
        for (Object c : list(DATA.get("conversions"))) {
            Map<String, Object> m = obj(c);
            LocalDate g = LocalDate.parse((String) m.get("gregorian"));
            EthiopianDate e = eth(m.get("ethiopian"));
            assertEquals(e, Conversions.toEC(g), m.toString());
            assertEquals(greg(m.get("gregorian")), Conversions.toGC(e), m.toString());
        }
    }

    @Test
    void movableFeasts() {
        for (Map.Entry<String, Object> year : obj(DATA.get("movableFeasts")).entrySet()) {
            Map<String, Holiday> feasts =
                    BahireHasab.getBahireHasab(Integer.parseInt(year.getKey()), "english").movableFeasts();
            for (Map.Entry<String, Object> f : obj(year.getValue()).entrySet()) {
                Holiday h = feasts.get(f.getKey());
                assertNotNull(h, year.getKey() + " " + f.getKey());
                assertEquals(greg(f.getValue()), h.gregorian(), year.getKey() + " " + f.getKey());
            }
        }
    }

    @Test
    void fixedHolidays() {
        for (Map.Entry<String, Object> year : obj(DATA.get("fixedHolidays")).entrySet()) {
            int y = Integer.parseInt(year.getKey());
            for (Map.Entry<String, Object> h : obj(year.getValue()).entrySet()) {
                Map<String, Object> expected = obj(h.getValue());
                Holiday holiday = Holidays.getHoliday(h.getKey(), y, "english");
                String msg = y + " " + h.getKey();
                assertNotNull(holiday, msg);
                assertEquals(eth(expected.get("ethiopian")), holiday.ethiopian(), msg);
                assertEquals(greg(expected.get("gregorian")), Conversions.toGC(holiday.ethiopian()), msg);
            }
        }
    }

    @Test
    void publicAndMemorialTags() {
        assertEquals(DATA.get("publicHolidayKeys2018"),
                sortedKeys(Holidays.getHolidaysForYear(2018, "english", List.of(HolidayTags.PUBLIC))));
        assertEquals(DATA.get("memorialHolidayKeys"),
                sortedKeys(Holidays.getHolidaysForYear(2018, "english", List.of(HolidayTags.MEMORIAL))));
    }

    @Test
    void confirmedIslamicHolidays() {
        for (Map.Entry<String, Object> e : obj(DATA.get("confirmedIslamicHolidays")).entrySet()) {
            for (Object iso : list(e.getValue())) {
                GregorianDate g = greg(iso);
                int year = Conversions.toEC(g.year(), g.month(), g.day()).year();
                List<GregorianDate> found = Holidays.getHolidaysForYear(year, "english").stream()
                        .filter(h -> h.key().equals(e.getKey()))
                        .map(Holiday::gregorian)
                        .toList();
                assertTrue(found.contains(g), e.getKey() + " " + iso + " not in " + found);
            }
        }
    }

    @Test
    void fasts() {
        for (Map.Entry<String, Object> year : obj(DATA.get("fasts")).entrySet()) {
            int y = Integer.parseInt(year.getKey());
            Map<String, Object> f = obj(year.getValue());
            String msg = year.getKey();

            DateRange abiy = Fasting.getFastingPeriod(FastingKeys.ABIY_TSOME, y).orElseThrow();
            assertEquals(List.of(greg(list(f.get("abiyTsome")).get(0)), greg(list(f.get("abiyTsome")).get(1))),
                    List.of(Conversions.toGC(abiy.start()), Conversions.toGC(abiy.end())), msg);

            DateRange nineveh = Fasting.getFastingPeriod(FastingKeys.NINEVEH, y).orElseThrow();
            assertEquals(List.of(greg(list(f.get("nineveh")).get(0)), greg(list(f.get("nineveh")).get(1))),
                    List.of(Conversions.toGC(nineveh.start()), Conversions.toGC(nineveh.end())), msg);

            DateRange nebiyat = Fasting.getFastingPeriod(FastingKeys.TSOME_NEBIYAT, y).orElseThrow();
            assertEquals(eth(list(f.get("tsomeNebiyat")).get(0)), nebiyat.start(), msg);
            assertEquals(eth(list(f.get("tsomeNebiyat")).get(1)), nebiyat.end(), msg);

            assertEquals(eth(f.get("tsomeHawaryatEnd")),
                    Fasting.getFastingPeriod(FastingKeys.TSOME_HAWARYAT, y).orElseThrow().end(), msg);

            for (String[] k : new String[][]{
                    {FastingKeys.TSOME_HIRKAL, "tsomeHirkal"},
                    {FastingKeys.TSOME_ARBA, "tsomeArba"},
                    {FastingKeys.HIMAMAT, "himamat"}}) {
                DateRange p = Fasting.getFastingPeriod(k[0], y).orElseThrow();
                List<Object> exp = list(f.get(k[1]));
                assertEquals(List.of(greg(exp.get(0)), greg(exp.get(1))),
                        List.of(Conversions.toGC(p.start()), Conversions.toGC(p.end())), msg + " " + k[1]);
            }
            for (String[] k : new String[][]{
                    {FastingKeys.FILSETA, "filseta"},
                    {FastingKeys.TSOME_TSIGE, "tsomeTsige"}}) {
                DateRange p = Fasting.getFastingPeriod(k[0], y).orElseThrow();
                List<Object> exp = list(f.get(k[1]));
                assertEquals(eth(exp.get(0)), p.start(), msg + " " + k[1]);
                assertEquals(eth(exp.get(1)), p.end(), msg + " " + k[1]);
            }
            assertEquals(eth(f.get("gahad")),
                    Fasting.getFastingPeriod(FastingKeys.GAHAD, y).orElseThrow().start(), msg);
            assertEquals(eth(f.get("gahadGenna")),
                    Fasting.getFastingPeriod(FastingKeys.GAHAD_GENNA, y).orElseThrow().start(), msg);
        }
    }

    @Test
    void hijriDates() {
        for (Object c : list(DATA.get("hijri"))) {
            Map<String, Object> m = obj(c);
            LocalDate g = LocalDate.parse((String) m.get("gregorian"));
            List<Object> h = list(m.get("hijri"));
            HijriDate expected = new HijriDate(num(h.get(0)), num(h.get(1)), num(h.get(2)));
            assertEquals(expected, Hijri.gregorianToHijri(g), m.toString());
            assertEquals(g, Hijri.hijriToGregorian(expected), m.toString());
        }
    }

    @Test
    void ramadanStartObservance() {
        int checked = 0;
        for (Map.Entry<String, Object> e : obj(DATA.get("ramadanStarts")).entrySet()) {
            int hijriYear = Integer.parseInt(e.getKey());
            if (hijriYear < 1424 || hijriYear > 1495) continue;
            GregorianDate g = greg(e.getValue());
            int year = Conversions.toEC(g.year(), g.month(), g.day()).year();
            List<GregorianDate> starts = Observances.getIslamicObservances(year, null, "english", 0).stream()
                    .filter(o -> o.key().equals("ramadanStart"))
                    .map(Observances.IslamicObservance::gregorian)
                    .toList();
            assertTrue(starts.contains(g), e.getKey() + " " + e.getValue() + " not in " + starts);
            checked++;
        }
        assertEquals(72, checked);
    }

    @Test
    void geez() {
        for (Object o : list(DATA.get("geez"))) {
            List<Object> pair = list(o);
            int n = num(pair.get(0));
            String geez = (String) pair.get(1);
            assertEquals(geez, GeezConverter.toGeez(n), "toGeez " + n);
            assertEquals(n, GeezConverter.toArabic(geez), "toArabic " + geez);
        }
    }

    @Test
    void ethiopianTime() {
        for (Object o : list(DATA.get("ethiopianTime"))) {
            List<Object> row = list(o);
            int gregHour = num(row.get(0));
            EthiopianTime t = EthiopianTime.fromGregorian(gregHour, 0);
            assertEquals(num(row.get(1)), t.hour(), "hour for " + gregHour);
            assertEquals(row.get(2), t.period().key(), "period for " + gregHour);
            assertEquals(gregHour, t.toGregorian()[0], "round trip " + gregHour);
        }
    }
}
