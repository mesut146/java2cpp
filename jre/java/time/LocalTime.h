#pragma once

#include "jre/java/lang/Comparable.h"
#include "jre/java/lang/Object.h"

namespace java{
namespace lang{ class String; }
namespace time{
namespace format{ class DateTimeFormatter; }

//java.time.LocalTime: a time without date or zone.
class LocalTime : public virtual java::lang::Object, public java::lang::Comparable<LocalTime*> {
    int hour_;
    int minute_;
    int second_;
    int nano_;
    public:

    static LocalTime* MIDNIGHT;
    static LocalTime* MIN;
    static LocalTime* MAX;
    static LocalTime* NOON;

    LocalTime(int hour, int minute, int second, int nano);
    static LocalTime* of(int hour, int minute);
    static LocalTime* of(int hour, int minute, int second);
    static LocalTime* of(int hour, int minute, int second, int nanoOfSecond);
    static LocalTime* ofSecondOfDay(long secondOfDay);
    static LocalTime* ofNanoOfDay(long nanoOfDay);
    static LocalTime* now();

    int getHour();
    int getMinute();
    int getSecond();
    int getNano();
    long toSecondOfDay();
    long toNanoOfDay();
    LocalTime* withNano(int nanoOfSecond);
    LocalTime* plusHours(long hoursToAdd);
    LocalTime* plusMinutes(long minutesToAdd);
    LocalTime* plusSeconds(long secondsToAdd);
    LocalTime* plusNanos(long nanosToAdd);
    LocalTime* minusHours(long hoursToSubtract);
    LocalTime* minusMinutes(long minutesToSubtract);
    LocalTime* minusSeconds(long secondsToSubtract);
    LocalTime* minusNanos(long nanosToSubtract);
    bool isBefore(LocalTime* other);
    bool isAfter(LocalTime* other);
    int compareTo(LocalTime* other) override;
    bool equals(java::lang::Object* o) override;
    int hashCode() override;
    java::lang::String* toString() override;
    java::lang::String* format(format::DateTimeFormatter* formatter);
};

}//namespace time
}//namespace java
