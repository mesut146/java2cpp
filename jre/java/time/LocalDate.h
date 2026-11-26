#pragma once

#include "jre/java/lang/Comparable.h"
#include "jre/java/lang/Object.h"

namespace java{
namespace lang{ class String; }
namespace time{
class DayOfWeek;
class LocalDateTime;
class LocalTime;
class Month;
namespace format{ class DateTimeFormatter; }

//java.time.LocalDate: a proleptic Gregorian date without time or zone.
class LocalDate : public virtual java::lang::Object, public java::lang::Comparable<LocalDate*> {
    int year_;
    int month_;
    int day_;
    public:

    static LocalDate* MIN;
    static LocalDate* MAX;

    LocalDate(int year, int month, int day);
    static LocalDate* of(int year, int month, int dayOfMonth);
    static LocalDate* of(int year, Month* month, int dayOfMonth);
    static LocalDate* ofEpochDay(long epochDay);
    static LocalDate* now();

    int getYear();
    int getMonthValue();
    Month* getMonth();
    int getDayOfMonth();
    int getDayOfYear();
    DayOfWeek* getDayOfWeek();
    long toEpochDay();
    long getProlepticMonth();
    bool isLeapYear();
    int lengthOfMonth();
    int lengthOfYear();
    LocalDate* plusDays(long daysToAdd);
    LocalDate* plusWeeks(long weeksToAdd);
    LocalDate* plusMonths(long monthsToAdd);
    LocalDate* plusYears(long yearsToAdd);
    LocalDate* minusDays(long daysToSubtract);
    LocalDate* minusWeeks(long weeksToSubtract);
    LocalDate* minusMonths(long monthsToSubtract);
    LocalDate* minusYears(long yearsToSubtract);
    bool isBefore(LocalDate* other);
    bool isAfter(LocalDate* other);
    bool isEqual(LocalDate* other);
    LocalDateTime* atTime(LocalTime* time);
    int compareTo(LocalDate* other) override;
    bool equals(java::lang::Object* o) override;
    int hashCode() override;
    java::lang::String* toString() override;
    java::lang::String* format(format::DateTimeFormatter* formatter);
};

}//namespace time
}//namespace java
