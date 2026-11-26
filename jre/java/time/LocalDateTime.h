#pragma once

#include "jre/java/lang/Comparable.h"
#include "jre/java/lang/Object.h"

namespace java{
namespace lang{ class String; }
namespace time{
class DayOfWeek;
class LocalDate;
class LocalTime;
class Month;
class ZoneOffset;
namespace format{ class DateTimeFormatter; }

//java.time.LocalDateTime: a date-time without a zone.
class LocalDateTime : public virtual java::lang::Object, public java::lang::Comparable<LocalDateTime*> {
    LocalDate* date_;
    LocalTime* time_;
    public:

    LocalDateTime(LocalDate* date, LocalTime* time);
    static LocalDateTime* of(LocalDate* date, LocalTime* time);
    static LocalDateTime* of(int year, int month, int dayOfMonth, int hour, int minute);
    static LocalDateTime* of(int year, int month, int dayOfMonth, int hour, int minute, int second);
    static LocalDateTime* of(int year, int month, int dayOfMonth, int hour, int minute, int second, int nanoOfSecond);
    static LocalDateTime* ofEpochSecond(long epochSecond, int nanoOfSecond, ZoneOffset* offset);
    static LocalDateTime* now();

    int getYear();
    Month* getMonth();
    int getMonthValue();
    int getDayOfMonth();
    int getDayOfYear();
    DayOfWeek* getDayOfWeek();
    int getHour();
    int getMinute();
    int getSecond();
    int getNano();
    LocalDate* toLocalDate();
    LocalTime* toLocalTime();
    long toEpochSecond(ZoneOffset* offset);
    LocalDateTime* plusDays(long daysToAdd);
    LocalDateTime* plusWeeks(long weeksToAdd);
    LocalDateTime* plusMonths(long monthsToAdd);
    LocalDateTime* plusYears(long yearsToAdd);
    LocalDateTime* plusHours(long hoursToAdd);
    LocalDateTime* plusMinutes(long minutesToAdd);
    LocalDateTime* plusSeconds(long secondsToAdd);
    LocalDateTime* plusNanos(long nanosToAdd);
    LocalDateTime* minusDays(long daysToSubtract);
    LocalDateTime* minusWeeks(long weeksToSubtract);
    LocalDateTime* minusMonths(long monthsToSubtract);
    LocalDateTime* minusYears(long yearsToSubtract);
    LocalDateTime* minusHours(long hoursToSubtract);
    LocalDateTime* minusMinutes(long minutesToSubtract);
    LocalDateTime* minusSeconds(long secondsToSubtract);
    LocalDateTime* minusNanos(long nanosToSubtract);
    bool isBefore(LocalDateTime* other);
    bool isAfter(LocalDateTime* other);
    int compareTo(LocalDateTime* other) override;
    bool equals(java::lang::Object* o) override;
    int hashCode() override;
    java::lang::String* toString() override;
    java::lang::String* format(format::DateTimeFormatter* formatter);
};

}//namespace time
}//namespace java
