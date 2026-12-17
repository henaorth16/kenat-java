# Kenat Java

[![Java](https://img.shields.io/badge/Java-21-blue.svg)](https://openjdk.org/projects/jdk/21/)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![Build](https://img.shields.io/badge/build-Gradle-green.svg)](lib/build.gradle.kts)

A modern **Java 21** library for Ethiopian calendar (Ge'ez / Ethiopic) arithmetic, formatting, holiday and fasting calculations.

> This is an independent Java rewrite of the original [**Kenat**](https://github.com/MelakuDemeke/kenat) TypeScript library by [Melaku Demeke](https://github.com/MelakuDemeke), built from scratch using idiomatic Java — not a line-by-line translation.

---

## Features

- 🗓 **Ethiopian ↔ Gregorian conversion** — accurate multi-century date math
- 📅 **Month & year grid generation** — 7-column calendar grid with holidays and padding
- 🕰 **Ethiopian time** — 12-hour Ethiopian clock ↔ 24h Gregorian; add/subtract/diff
- 🔢 **Ge'ez numerals** — integers ↔ Ethiopic script (supports 0–99,999,999)
- 📖 **Localized output** — Amharic and English month/weekday names
- 🎉 **Holiday lookup** — fixed, movable Christian, and Islamic holidays
- 🕌 **Orthodox commemorations** — the monthly saints/nigs calendar, overlaid on the month grid
- 🙏 **Fasting periods** — Abiy Tsome (and its parts Tsome Hirkal, Tsome Arba, Himamat), Tsome Hawaryat, Nineveh, Tsome Nebiyat, Filseta, Tsome Tsige, Gahad, Ramadan, Tsome Dihenet
- ☪️ **Hijri calendar & Muslim mode** — Umm al-Qura dates beside Ethiopian ones, Islamic observances and Sunnah fasts
- 📐 **Date arithmetic** — add/subtract days/months/years; full diff breakdown
- 📏 **Distance helpers** — human-readable "how far to Fasika?" breakdowns in Amharic or English
- ✅ **Bahire Hasab** — complete movable feast algorithm (Enkutatash, Timkat, Easter, Pentecost, etc.)
- 🧩 **Clean API** — Java 21 records, `java.time` integration, immutable types, no external dependencies

This release tracks the reference TypeScript library [`kenat` v4.x](https://github.com/MelakuDemeke/kenat)
feature-for-feature. See [Parity with the TypeScript library](#parity-with-the-typescript-library)
for the handful of places where the two deliberately differ.

---

## Installation

Available on [Maven Central](https://central.sonatype.com/artifact/io.github.henaorth16/kenat) as `io.github.henaorth16:kenat:1.1.0`. Requires **Java 21+**.

### Gradle (Kotlin DSL)

```kotlin
repositories {
    mavenCentral()
}

dependencies {
    implementation("io.github.henaorth16:kenat:1.1.0")
}
```

### Gradle (Groovy DSL)

```groovy
dependencies {
    implementation 'io.github.henaorth16:kenat:1.1.0'
}
```

### Maven

```xml
<dependency>
    <groupId>io.github.henaorth16</groupId>
    <artifactId>kenat</artifactId>
    <version>1.1.0</version>
</dependency>
```

### Local development

To build and install the current source into your local Maven repository:

```bash
git clone https://github.com/henaorth16/kenat-java.git
cd kenat-java
./gradlew publishToMavenLocal
```

Then add `mavenLocal()` to your `repositories` block (before `mavenCentral()`).

---

## Quick Start

```java
import io.github.henaorth16.kenat.*;

// Today's Ethiopian date
Kenat today = Kenat.now();
System.out.println(today.format());                      // "ሐምሌ 15 2016"
System.out.println(today.format("english"));             // "Hamle 15 2016"
System.out.println(today.formatShort());                 // "2016/07/15"
System.out.println(today.formatInGeezAmharic());         // "ሐምሌ ፲፭ ፳፻፲፮"

// Convert Ethiopian → Gregorian
EthiopianDate eth = new EthiopianDate(2016, 3, 15);      // Hidar 15, 2016 EC
GregorianDate  greg = Conversions.toGC(eth);
System.out.println(greg.toLocalDate());                  // 2023-11-25

// Convert Gregorian → Ethiopian
EthiopianDate back = Conversions.toEC(LocalDate.of(2023, 11, 25));
System.out.println(back);                                // 2016/03/15

// Date arithmetic — immutable, chainable
Kenat nextMonth = Kenat.now().add(1, "months");
Kenat lastWeek  = Kenat.now().subtract(7, "days");

// Diff
Kenat a = new Kenat("2016/1/1");
Kenat b = new Kenat("2017/3/15");
System.out.println(a.diffInDays(b));   // -434
System.out.println(a.diffInYears(b));  // -1
```

---

## API Overview

### `Kenat` — main facade

```java
// Constructors
new Kenat()                              // today
new Kenat("2016/1/1")                    // from Ethiopian date string (yyyy/mm/dd or yyyy-mm-dd)
new Kenat(new EthiopianDate(2016, 1, 1)) // from record
new Kenat(LocalDate.of(2023, 9, 12))     // from Gregorian LocalDate
Kenat.now()                              // static factory

// Getters
k.getEthiopian()    // EthiopianDate
k.getGregorian()    // GregorianDate
k.getTime()         // EthiopianTime

// Formatting
k.format()                                        // "መስከረም 1 2016" (Amharic)
k.format("english")                               // "Meskerem 1 2016"
k.format("ethiopian","amharic", true, true, true) // weekday + Geez + time
k.formatShort()                                   // "2016/01/01"
k.formatInGeezAmharic()                           // "መስከረም ፩ ፳፻፲፮"
k.formatWithWeekday("amharic", false)
k.toISOString()                                   // "2016-01-01T12:00" (Ethiopian)
k.toISOString("gregorian")                        // "2023-09-12T06:00" (true ISO 8601)
k.toString()                                      // "መስከረም 1 2016 12:00 ጠዋት"

// Arithmetic (all return new Kenat)
k.add(3, "days")   .add(1, "months").add(2, "years")
k.subtract(1, "months")
k.addDays(n)  .addMonths(n)  .addYears(n)

// Diff
k.diffInDays(other)    // int
k.diffInMonths(other)  // int
k.diffInYears(other)   // int

// Comparison
k.isBefore(other)  .isAfter(other)
k.isSameDay(other) .isSameMonth(other) .isSameYear(other)

// Boundaries
k.startOf("month")  .endOf("month")
k.startOf("year")   .endOf("year")
k.startOfMonth()    .endOfMonth()          // shorthand

// Calendar queries
k.isLeapYear()      // true when Pagume has 6 days
k.weekday()         // 0 = Sunday … 6 = Saturday
k.getCurrentTime()  // system clock as EthiopianTime

// Distance
k.distanceTo(other)                        // DiffBreakdown
k.distanceTo(other, EnumSet.of(DiffUnit.DAYS))
k.distanceFromToday()
Kenat.distanceToHoliday("fasika")          // nearest occurrence
Kenat.distanceToHoliday("fasika", Kenat.HolidayDirection.FUTURE, null);
Kenat.formatDistance(k.distanceFromToday());                    // "1 year 2 months 5 days"
Kenat.formatDistance(k.distanceFromToday(), null, "amharic");   // "1 ዓመት 2 ወር 5 ቀን"

// Bahire Hasab
BahireHasab.BahireHasabResult bh = k.getBahireHasab();
bh.movableFeasts().get("fasika");    // Easter this year

// Holiday check
List<Holiday> holidays = k.isHoliday();  // empty if not a holiday

// Calendar grids (static)
Kenat.getMonthGrid(2016, 1)              // MonthGridResult
Kenat.getYearCalendar(2016)              // List<MonthGridResult> (13 months)
Kenat.generateDateRange(start, end)      // List<Kenat>

// Day listings and text rendering
k.getMonthCalendar()                     // List<CalendarDay> for this month
k.getMonthCalendar(2016, 1, true)        // arbitrary month, Ge'ez numerals
k.printThisMonth()                       // ASCII grid to System.out
```

### Conversions

```java
GregorianDate g = Conversions.toGC(2016, 1, 1);
EthiopianDate e = Conversions.toEC(2023, 9, 12);
LocalDate     d = Conversions.toGCDate(2016, 1, 1);
EthiopianDate e2 = Conversions.toEC(LocalDate.now());
```

`toEC` accepts any Gregorian date from the start of the Ethiopian era onward
(e.g. `Conversions.toEC(1896, 3, 1)` → `1888/06/23`, the Battle of Adwa); it is no
longer limited to 1900–2100. Invalid dates and dates before Ethiopian year 1 throw
`InvalidGregorianDateException`.

### DayArithmetic

```java
EthiopianDate d  = new EthiopianDate(2016, 1, 1);
EthiopianDate d2 = DayArithmetic.addDays(d, 45);
EthiopianDate d3 = DayArithmetic.addMonths(d, 3);
int days         = DayArithmetic.diffInDays(d, d2);
DiffBreakdown br = DayArithmetic.diffBreakdown(d, d2, null); // all units
br.yearsOpt();   // OptionalInt
br.monthsOpt();
br.daysOpt();
```

### GeezConverter

```java
String geez = GeezConverter.toGeez(2016);   // "፳፻፲፮"
int    n    = GeezConverter.toArabic("፳፻"); // 2000
```

### EthiopianTime

```java
EthiopianTime t  = new EthiopianTime(6, 30, TimePeriod.DAY);
EthiopianTime t2 = EthiopianTime.fromGregorian(12, 30);  // 12:30 Gregorian → 6:30 Ethiopian day
EthiopianTime t3 = EthiopianTime.fromString("6:30 night");
t.toGregorian();         // int[]{18, 30}
t.add(2, 15);            // +2h15m → new EthiopianTime
t.format();              // "፮:፴ ጠዋት"
t.format("english", false, true, false);  // "06:30 day"
```

### Holidays

```java
Holiday h = Holidays.getHoliday("fasika", 2016);
List<Holiday> month  = Holidays.getHolidaysInMonth(2016, 1, "amharic");
List<Holiday> year   = Holidays.getHolidaysForYear(2016, "english");
// Filter by tag
// PUBLIC = the 12 days off set by Proclamation No. 1334/2024. Martyrs' Day and
// Nations, Nationalities and Peoples' Day are tagged MEMORIAL (not a day off).
List<Holiday> pub = Holidays.getHolidaysForYear(2016, "amharic",
                        List.of(HolidayTags.PUBLIC));
```

### Fasting

```java
// Great Lent: 55 days, through the Saturday before Fasika
Optional<DateRange>          period = Fasting.getFastingPeriod(FastingKeys.ABIY_TSOME, 2016);
// → DateRange[start=2016/07/02, end=2016/08/26]
Optional<Fasting.FastingInfoResult> info = Fasting.getFastingInfo(FastingKeys.RAMADAN, 2016, "english");

// Days of a fast that fall in a given month (Nineveh 2016 is Yekatit 18-20)
Fasting.getFastingDays(FastingKeys.NINEVEH, 2016, 6);        // → [18, 19, 20]

// Weekly Wednesday/Friday fast. Not kept in the 50 days after Fasika, or on
// Genna, Timket and Meskel when they fall on a Wednesday or Friday.
Fasting.getFastingDays(FastingKeys.TSOME_DIHENET, 2016, 3);  // → [5, 7, 12, 14, 19, 21, 26, 28]
Fasting.isTsomeDihnetFastDay(new EthiopianDate(2016, 3, 5)); // → true

// Gahad: the eves of Timket (Tir 10) and Genna, kept as fast days every year.
Fasting.getFastingPeriod(FastingKeys.GAHAD, 2016);        // → Tir 10, 2016 as start and end
Fasting.getFastingPeriod(FastingKeys.GAHAD_GENNA, 2016);  // → Tahsas 27 (Tahsas 28 except after a leap year)
```

Orthodox fasts available as `FastingKeys`: `TSOME_NEBIYAT` (Hidar 15 to the eve of
Genna), `GAHAD_GENNA`, `GAHAD`, `NINEVEH`, `ABIY_TSOME` (55 days) and its three
parts `TSOME_HIRKAL` (8 days), `TSOME_ARBA` (40 days) and `HIMAMAT` (Holy Week,
7 days), `TSOME_HAWARYAT`, `FILSETA` (Nehase 1-15), `TSOME_DIHENET` (Wednesdays
and Fridays) and the optional `TSOME_TSIGE` (Meskerem 26 to Hidar 6, tagged
`optional`). The weekly fast is not kept in the 50 days after Fasika, or on
Genna, Timket and Meskel when they fall on a Wednesday or Friday.

### Hijri Calendar and Muslim Mode

Hijri dates use the Umm al-Qura calendar (1924-2077; the arithmetic Islamic
calendar outside that range). The same table is built into every Kenat port.
The real month start depends on moon sighting, so every method has an overload
taking an `adjustment` of -2 to 2 days.

```java
Hijri.toHijri(2019, 4, 8);                   // → HijriDate[year=1448, month=7, day=8]
Hijri.toHijri(2019, 4, 8, -1);               // → HijriDate[year=1448, month=7, day=7]
Hijri.fromHijri(1447, 9, 1);                 // → 2018/06/11 (1 Ramadan 1447)
Hijri.formatHijri(Hijri.toHijri(2019, 4, 8), "english");  // → "8 Rajab 1448 AH"
Hijri.gregorianToHijri(LocalDate.of(2026, 12, 17));       // → 8 Rajab 1448
Hijri.hijriToGregorian(1447, 9, 1);          // → 2026-02-18

// Islamic New Year, Ashura, Isra and Mi'raj, Mid-Sha'ban, Ramadan start/end,
// Laylat al-Qadr, first ten of Dhul Hijjah (start/end), Day of Arafah, six days
// of Shawwal (start/end), and Sunnah fast days (Mondays/Thursdays, Ayyam al-Bid).
List<Observances.IslamicObservance> obs = Observances.getIslamicObservances(2018, null, "english", 0);

// Muslim mode: Hijri date on every day, Islamic holidays, observances and Jummah.
var muslim = new MonthGrid.MonthGridConfig(2018, 7, 1, false, "english", null, "muslim", false)
        .withHijriAdjustment(0);
MonthGrid.MonthGridResult grid = MonthGrid.create(muslim);
grid.hijriMonths();             // → Ramadan and Shawwal 1447
grid.days().get(5).hijri();     // → HijriDay[year=1447, month=9, day=..., monthName=Ramadan]
```

Each observance has a `kind` (`day`, `night`, `fast`, `start` or `end`) and tags:
`observance` for notable days, nights and period markers, `sunnah-fast` for
voluntary fast days. Sunnah fasts are not marked during Ramadan, on Eid, or on
the days of Tashriq. Days tied to an Eid (end of Ramadan, Day of Arafah, ...)
follow Kenat's Eid date, which uses Ethiopia's observed date when it is known.
In the grid, observances appear in each day's `holidays()` (via
`IslamicObservance.toHoliday()`). Use `withShowHijri(true)` to show Hijri dates in
any other mode; `withHijriAdjustment(n)` also moves the calculated (estimated)
Islamic holidays.

### Islamic Holidays

Eid al-Fitr, Eid al-Adha and Moulid use the dates Ethiopia actually observed for
2018–2025 (Gregorian, see `KenatConstants.CONFIRMED_ISLAMIC_HOLIDAYS`). Other years
are calculated with the Umm al-Qura calendar and tagged `HolidayTags.ESTIMATED`,
because the real date depends on moon sighting and can differ by a day. Ramadan
ends the day before a confirmed Eid al-Fitr.

### Holidays That Changed Over Time

Downfall of the Derg (Ginbot 20, May 28) was a public holiday from 1992 until
Proclamation No. 1334/2024, so `Holidays.getHoliday("dergDownfall", year)` returns it
only for Ethiopian years 1984–2016 (and `null` otherwise).

### BahireHasab

```java
var bh = BahireHasab.getBahireHasab(2016);
System.out.println(bh.ameteAlem());          // 7516
System.out.println(bh.evangelistName());     // "ዮሐንስ"
System.out.println(bh.ninevehDate());        // EthiopianDate
bh.movableFeasts().forEach((key, h) ->
    System.out.println(key + ": " + h.ethiopian()));
```

### MonthGrid

```java
var config = new MonthGrid.MonthGridConfig(2016, 1, 1, false, "amharic", null, "public", false);
MonthGrid.MonthGridResult grid = MonthGrid.create(config);
grid.headers();     // ["ሰኞ", "ማክሰኞ", ...]
grid.days();        // List<MonthGridDay | null> — null = padding
grid.monthName();   // "መስከረም"

// Navigation — returns a fresh grid with the same settings
grid.up();          // next month (Pagume rolls into Meskerem of the next year)
grid.down();        // previous month
```

The `mode` field decides what lands on each day cell:

| `mode` | Day cells carry |
|--------|-----------------|
| `"christian"` | Christian holidays **+** the Orthodox monthly commemorations for that day |
| `"muslim"` | Muslim holidays **+** Islamic observances **+** a `jummah` entry on every Friday; each day also has its Hijri date |
| `"public"` | Public holidays only |
| `null` | No mode filter; `holidayFilter` applies as given |

In `"christian"` mode only *nigs* days appear by default — commemorations whose
`negs` list contains the rendered month. Set `showAllSaints` to surface every
commemoration recorded for the day; those carry the `SAINT_DAY` tag instead of `NIGS`.

### OrthodoxCommemorations

The monthly saints calendar backing `"christian"` mode is also directly queryable:

```java
List<OrthodoxCommemorations.Commemoration> firstOfMonth = OrthodoxCommemorations.forDay(1);
firstOfMonth.get(0).name().amharic();   // "ልደታ ማርያም"
firstOfMonth.get(0).isNigsIn(9);        // true — a nigs in Ginbot
OrthodoxCommemorations.byDay();         // the whole day → commemorations map
```

Data lives in the bundled classpath resource `kenat/nigs.json` and is parsed by a
small internal reader, so the library still ships with zero runtime dependencies.

---

## Parity with the TypeScript library

The Java port tracks `kenat` v4.x. Two behaviours deliberately differ, each for a
stated reason:

| Area | TypeScript | Java | Why |
|------|-----------|------|-----|
| `getEthiopianNewYearForGregorian` | Tests the *preceding* Gregorian year, returning the wrong day about half the time | Tests the *following* Gregorian year | The TS version is unused internally so the bug is not observable there; here it is corrected so it agrees with `getGregorianDateOfEthiopianNewYear`. |
| Error types | Error objects with `toJSON()` | Unchecked exceptions rooted at `KenatException` | Idiomatic Java; structured fields are exposed as getters. |

Everything else — conversions, Bahire Hasab, holidays, fasting, formatting, Ge'ez
numerals, time, month grids — matches the TypeScript fixtures exactly.

---

## Core Types

| Type | Description |
|------|-------------|
| `EthiopianDate` | Immutable record — Ethiopian year, month (1–13), day |
| `GregorianDate` | Immutable record — Gregorian year/month/day with `toLocalDate()` |
| `EthiopianTime` | Mutable value — hour 1–12, minute, `TimePeriod` |
| `LocalizedText` | Amharic + English + optional extras map |
| `Holiday` | Key, tags, movable flag, name, description, Ethiopian + Gregorian dates |
| `DateRange` | Inclusive Ethiopian date range (start, end) |
| `DiffBreakdown` | sign, totalDays, optional years/months/days |
| `Language` | Enum: `AMHARIC`, `ENGLISH` |
| `TimePeriod` | Enum: `DAY`, `NIGHT` |
| `DiffUnit` | Enum: `YEARS`, `MONTHS`, `DAYS` |

## Exceptions

All extend `KenatException` (unchecked):

| Exception | When thrown |
|-----------|-------------|
| `InvalidEthiopianDateException` | Out-of-range Ethiopian date |
| `InvalidGregorianDateException` | Out-of-range Gregorian date |
| `InvalidDateFormatException` | Malformed date string |
| `UnrecognizedInputException` | Unknown enum key or identifier |
| `GeezConverterException` | Invalid Ge'ez numeral input |
| `InvalidInputTypeException` | Wrong argument type |
| `InvalidTimeException` | Invalid Ethiopian time values |
| `InvalidGridConfigException` | Bad month-grid configuration |
| `UnknownHolidayException` | Unrecognised holiday key |

---

## Project Structure

```
kenat-java/
├── lib/
│   └── src/
│       ├── main/java/io/github/henaorth16/kenat/
│       │   ├── Kenat.java                   ← main facade
│       │   ├── Conversions.java
│       │   ├── DayArithmetic.java
│       │   ├── EthiopianCalendarUtils.java
│       │   ├── GeezConverter.java
│       │   ├── EthiopianTime.java
│       │   ├── Formatting.java
│       │   ├── BahireHasab.java
│       │   ├── Holidays.java
│       │   ├── Fasting.java
│       │   ├── Hijri.java                   ← Umm al-Qura calendar (embedded table)
│       │   ├── HijriDate.java
│       │   ├── Observances.java             ← Islamic observances (Muslim mode)
│       │   ├── MonthGrid.java
│       │   ├── MonthCalendarPrinter.java
│       │   ├── OrthodoxCommemorations.java
│       │   ├── internal/Json.java          ← dependency-free JSON reader
│       │   ├── EthiopianDate.java
│       │   ├── GregorianDate.java
│       │   ├── LocalizedText.java
│       │   ├── Holiday.java
│       │   ├── DateRange.java
│       │   ├── DiffBreakdown.java
│       │   ├── DiffUnit.java
│       │   ├── Language.java
│       │   ├── TimePeriod.java
│       │   ├── HolidayTags.java
│       │   ├── FastingKeys.java
│       │   ├── KenatConstants.java
│       │   └── exception/           ← 10 typed exception classes
│       ├── main/resources/kenat/
│       │   └── nigs.json            ← Orthodox monthly commemorations
│       └── test/java/io/github/henaorth16/kenat/
│           ├── ConversionsTest.java             ← ports ../kenat/tests/conversions.test.ts
│           ├── DayArithmeticTest.java           ← ports dayArtimetic.test.ts
│           ├── BahireHasabTest.java             ← ports bahireHasab.test.ts
│           ├── HolidaysTest.java                ← ports holidays.test.ts
│           ├── FastingTest.java                 ← ports fasting.test.ts
│           ├── GeezConverterTest.java           ← ports geezConverter.test.ts
│           ├── EthiopianTimeTest.java           ← ports Time.test.ts
│           ├── EthiopianCalendarUtilsTest.java  ← ports utils.test.ts
│           ├── KenatTest.java                   ← ports Kenat.test.ts
│           ├── MethodChainingTest.java          ← ports methodChaining.test.ts
│           ├── MonthCalendarTest.java           ← ports print.test.ts
│           ├── MonthGridTest.java
│           ├── DistanceTest.java
│           ├── OrthodoxCommemorationsTest.java
│           ├── TypesAndExceptionsTest.java
│           ├── ConstantsTest.java
│           ├── AccuracyImprovementsTest.java
│           └── SharedReferenceDataTest.java     ← shared reference-data.json fixture
├── gradle/
├── lib/build.gradle.kts
├── settings.gradle.kts
├── AGENTS.md
└── README.md
```

---

## Development & Contribution

### Prerequisites

- Java 21+
- No Gradle install needed — `./gradlew` handles everything

### Build & Test

```bash
./gradlew test                  # run all JUnit 5 tests
./gradlew compileJava           # compile only
./gradlew javadoc               # generate Javadoc
./gradlew publishToMavenLocal   # install to local Maven repo
```

### Contributing

1. Fork and create a feature branch off `main`.
2. All code goes under `io.github.henaorth16.kenat`.
3. Write JUnit 5 tests for every new class — mirror the TypeScript test fixtures.
4. Keep types immutable (prefer Java records).
5. Use `java.time` in public APIs; no external dependencies.
6. Record any intentional divergence from the TypeScript library in
   [Parity with the TypeScript library](#parity-with-the-typescript-library) and in
   the relevant Javadoc.
7. Open a PR with a clear description of what changed and why.

---

## License

MIT — see [LICENSE](LICENSE).

---

## Credits

This library is an **independent Java rewrite** of the original **Kenat** TypeScript library.

- **Original library:** [Kenat (TypeScript/JavaScript)](https://github.com/MelakuDemeke/kenat)
- **Original author:** [Melaku Demeke](https://github.com/MelakuDemeke)
- **Original license:** MIT

The original Kenat library is the authoritative reference for algorithm correctness and API design. This Java port is not affiliated with or endorsed by the original author — it exists to bring the same Ethiopian calendar functionality to JVM-based projects.
