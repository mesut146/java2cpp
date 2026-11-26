package com.mesut;

import org.junit.Test;

import javax.tools.ToolProvider;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertEquals;

/** JRE-mode java.time: dates, times, instants, durations, periods, zones and DateTimeFormatter. */
public class JreTimeRuntimeTest {

    //no now()/systemDefaultZone: those are wall-clock dependent and cannot be
    //diffed against a JVM run; everything else is deterministic
    private static final String PROGRAM = """
            package c;
            import java.time.*;
            import java.time.format.DateTimeFormatter;
            public class C {
                static int test() {
                    int r = 0;
                    LocalDate d = LocalDate.of(2024, 2, 29);
                    r += d.getYear() * 10000 + d.getMonthValue() * 100 + d.getDayOfMonth();
                    r += d.getDayOfYear();
                    r += d.getDayOfWeek().getValue();
                    r += d.isLeapYear() ? 1 : 0;
                    r += d.lengthOfMonth() + d.lengthOfYear();
                    System.out.println(d);
                    System.out.println(LocalDate.of(999, 12, 31));
                    System.out.println(LocalDate.of(10000, 1, 1));
                    System.out.println(LocalDate.of(-44, 3, 15));
                    System.out.println(d.plusDays(1) + " " + d.plusMonths(1) + " " + d.plusYears(1) + " " + d.minusWeeks(2));
                    r += d.plusMonths(12).getDayOfMonth();
                    r += d.compareTo(LocalDate.of(2025, 1, 1));
                    r += d.compareTo(LocalDate.of(2024, 3, 1));
                    r += d.isBefore(LocalDate.of(2024, 3, 1)) ? 1 : 0;
                    r += d.isAfter(LocalDate.of(2024, 2, 28)) ? 1 : 0;
                    r += d.equals(LocalDate.of(2024, 2, 29)) ? 1 : 0;
                    r += d.equals(LocalDate.of(2024, Month.FEBRUARY, 29)) ? 1 : 0;
                    r += d.hashCode() == LocalDate.of(2024, 2, 29).hashCode() ? 1 : 0;
                    System.out.println(d.hashCode());
                    System.out.println(d.getDayOfWeek() + " " + d.getMonth() + " " + d.getDayOfWeek().name() + " " + d.getMonth().ordinal());
                    r += DayOfWeek.values().length + Month.values().length;
                    r += DayOfWeek.valueOf("FRIDAY").getValue() + Month.valueOf("DECEMBER").getValue();
                    r += Month.FEBRUARY.length(true) + Month.FEBRUARY.length(false);
                    r += LocalDate.ofEpochDay(0).toString().length();
                    r += LocalDate.ofEpochDay(-1).getDayOfWeek().getValue();

                    LocalTime tm = LocalTime.of(13, 5, 9, 123456789);
                    System.out.println(tm);
                    System.out.println(LocalTime.of(13, 5));
                    System.out.println(LocalTime.of(13, 5, 9));
                    System.out.println(LocalTime.of(0, 0, 0, 500000000));
                    System.out.println(LocalTime.of(23, 59, 59, 999999999));
                    System.out.println(LocalTime.ofNanoOfDay(86399999999999L));
                    r += tm.getHour() + tm.getMinute() + tm.getSecond() + (int) tm.toNanoOfDay();
                    r += (int) tm.toSecondOfDay();
                    r += tm.plusHours(13).getHour();
                    r += tm.minusNanos(123456790L).getNano();
                    r += tm.compareTo(LocalTime.of(13, 5, 10));
                    r += tm.equals(LocalTime.of(13, 5, 9, 123456789)) ? 1 : 0;
                    System.out.println(tm.hashCode());
                    r += LocalTime.MIDNIGHT.toSecondOfDay() + LocalTime.NOON.getHour();

                    LocalDateTime dt = LocalDateTime.of(d, tm);
                    System.out.println(dt);
                    LocalDateTime dt2 = LocalDateTime.of(2024, 2, 29, 13, 5, 9, 123456789);
                    r += dt.equals(dt2) ? 1 : 0;
                    r += dt.getYear() + dt.getMonthValue() + dt.getDayOfMonth() + dt.getHour() + dt.getMinute() + dt.getSecond() + dt.getNano();
                    r += dt.getDayOfWeek().getValue() + dt.getDayOfYear();
                    System.out.println(dt.plusDays(1).plusHours(11));
                    r += dt.plusSeconds(86400).toLocalDate().getDayOfMonth();
                    r += dt.compareTo(LocalDateTime.of(2024, 2, 29, 13, 5, 10));
                    r += dt.hashCode() == dt2.hashCode() ? 1 : 0;
                    System.out.println(dt.hashCode());
                    System.out.println(dt.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
                    System.out.println(dt.toLocalDate() + " " + dt.toLocalTime());

                    Instant ins = Instant.ofEpochSecond(1700000000L, 123456789);
                    System.out.println(ins);
                    System.out.println(Instant.ofEpochSecond(-1));
                    System.out.println(Instant.ofEpochSecond(0, -1));
                    System.out.println(Instant.ofEpochMilli(-1500));
                    System.out.println(Instant.EPOCH);
                    r += (int) ins.getEpochSecond() + ins.getNano();
                    r += (int) ins.toEpochMilli();
                    r += (int) ins.plusSeconds(3661).minusNanos(123456789L).getEpochSecond();
                    r += ins.compareTo(Instant.ofEpochSecond(1700000001L));
                    r += ins.isBefore(Instant.ofEpochSecond(1700000001L)) ? 1 : 0;
                    r += ins.isAfter(Instant.ofEpochSecond(1700000000L, 123456788)) ? 1 : 0;
                    r += ins.equals(Instant.ofEpochSecond(1700000000L, 123456789)) ? 1 : 0;
                    System.out.println(ins.hashCode());
                    System.out.println(ins.plusNanos(876543211L));
                    System.out.println(DateTimeFormatter.ISO_INSTANT.format(ins));

                    Duration du = Duration.between(ins, Instant.ofEpochSecond(1700003661L, 500));
                    System.out.println(du);
                    System.out.println(Duration.ZERO);
                    System.out.println(Duration.ofSeconds(-1, 500000000));
                    System.out.println(Duration.ofNanos(-1));
                    System.out.println(Duration.ofMinutes(90).plusSeconds(61));
                    System.out.println(Duration.ofDays(2).minusHours(3));
                    r += (int) du.getSeconds() + du.getNano();
                    r += (int) du.toMillis() + (int) du.toMinutes() + (int) du.toNanos();
                    r += du.isNegative() ? 1 : 0;
                    r += du.compareTo(Duration.ofHours(2));
                    r += du.equals(Duration.ofSeconds(3660, 876543711)) ? 1 : 0;
                    System.out.println(du.hashCode());
                    System.out.println(du.multipliedBy(3).dividedBy(2));
                    System.out.println(du.negated().abs());
                    System.out.println(Duration.ofMillis(-1));

                    Period p = Period.between(LocalDate.of(2020, 1, 1), LocalDate.of(2024, 3, 5));
                    System.out.println(p);
                    System.out.println(Period.ZERO);
                    System.out.println(Period.of(1, -13, 40));
                    System.out.println(Period.ofWeeks(3));
                    r += p.getYears() + p.getMonths() + p.getDays();
                    r += (int) p.toTotalMonths();
                    r += p.isNegative() ? 1 : 0;
                    r += p.equals(Period.of(4, 2, 4)) ? 1 : 0;
                    System.out.println(p.hashCode());
                    System.out.println(p.plusDays(25).negated());
                    System.out.println(p.normalized());
                    System.out.println(Period.between(LocalDate.of(2024, 3, 5), LocalDate.of(2020, 1, 1)));

                    ZoneOffset zo = ZoneOffset.ofHours(2);
                    System.out.println(zo + " " + ZoneOffset.UTC + " " + ZoneOffset.of("+05:30") + " " + ZoneOffset.ofTotalSeconds(-90) + " " + ZoneOffset.ofHoursMinutesSeconds(1, 30, 15) + " " + ZoneOffset.of("-0530"));
                    r += zo.getTotalSeconds() + ZoneOffset.UTC.getTotalSeconds();
                    r += zo.compareTo(ZoneOffset.ofHours(1));
                    r += zo.equals(ZoneOffset.ofHoursMinutes(2, 0)) ? 1 : 0;
                    r += zo.getId().length();
                    System.out.println(zo.hashCode());
                    ZoneId zid = ZoneId.of("UTC");
                    System.out.println(zid + " " + zid.getId() + " " + ZoneId.of("+01:00").getId() + " " + ZoneId.of("Z").getId());

                    ZonedDateTime zdt = ZonedDateTime.of(dt, ZoneOffset.UTC);
                    System.out.println(zdt);
                    ZonedDateTime zdt2 = ZonedDateTime.of(2024, 2, 29, 13, 5, 9, 123456789, ZoneOffset.ofHours(2));
                    System.out.println(zdt2);
                    System.out.println(ZonedDateTime.of(dt, zid));
                    System.out.println(ZonedDateTime.ofInstant(ins, ZoneOffset.ofHours(-5)));
                    r += zdt.getYear() + zdt.getHour() + zdt.getOffset().getTotalSeconds();
                    r += zdt2.getOffset().getTotalSeconds() + (int) zdt2.toEpochSecond();
                    r += zdt.equals(ZonedDateTime.of(dt2, ZoneOffset.UTC)) ? 1 : 0;
                    r += zdt.getZone().getId().length();
                    System.out.println(zdt.hashCode());
                    System.out.println(zdt.plusDays(1).withZoneSameInstant(ZoneOffset.ofHours(3)));
                    System.out.println(zdt.format(DateTimeFormatter.ISO_ZONED_DATE_TIME));
                    System.out.println(zdt2.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
                    System.out.println(zdt2.toInstant());
                    r += zdt.compareTo(zdt2);

                    System.out.println(d.format(DateTimeFormatter.ISO_LOCAL_DATE));
                    System.out.println(d.format(DateTimeFormatter.ofPattern("yyyy/MM/dd")));
                    System.out.println(dt.format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss")));
                    System.out.println(tm.format(DateTimeFormatter.ofPattern("HH:mm:ss.SSS")));
                    System.out.println(dt.format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSSSSSSS")));
                    System.out.println(tm.format(DateTimeFormatter.ISO_LOCAL_TIME));
                    System.out.println(dt.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss a")));
                    System.out.println(d.format(DateTimeFormatter.ofPattern("EEEE, dd.MM.yyyy")));
                    return r;
                }
            }
            """;

    private static final String RUNNER = """
            package c;
            public class Runner {
                public static void main(String[] a) {
                    System.out.println(C.test());
                }
            }
            """;

    private static final String MAIN = """
            #include "common.h"
            #include "c/C.h"
            #include <cstdio>
            int main(){
                printf("%d\\n", c::C::test());
                return 0;
            }
            """;

    @Test
    public void timeClassesMatchJvm() throws Exception {
        Path javaSrc = Files.createTempDirectory("j2cpp-jretime-javasrc");
        Files.createDirectories(javaSrc.resolve("c"));
        Path file = javaSrc.resolve("c/C.java");
        Files.write(file, PROGRAM.getBytes(StandardCharsets.UTF_8));
        Files.write(javaSrc.resolve("c/Runner.java"), RUNNER.getBytes(StandardCharsets.UTF_8));
        Path classes = Files.createTempDirectory("j2cpp-jretime-classes");
        assertEquals("javac failed", 0, ToolProvider.getSystemJavaCompiler()
                .run(null, null, null, "-d", classes.toString(), file.toString(),
                        javaSrc.resolve("c/Runner.java").toString()));
        Process jp = new ProcessBuilder("java", "-cp", classes.toString(), "c.Runner")
                .redirectErrorStream(true).start();
        String expected = new String(jp.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();

        Path compiler = CppTestSupport.compiler();
        Path out = CppTestSupport.convertNoMappers(PROGRAM, "c", "C", "jretime");
        CppTestSupport.compile(out, compiler, "src/c/C.cpp", MAIN, "jretime_test")
                .assertOk("JRE time test");
        CppTestSupport.RunResult actual = CppTestSupport.runMerged(out.resolve("jretime_test"));
        actual.assertOk("JRE time test");
        assertEquals("C++ output must match JVM:\n" + actual.output,
                expected, actual.output.trim());
    }
}
