#pragma once

#include "jre/java/lang/Comparable.h"
#include "jre/java/lang/Object.h"

namespace java{
namespace lang{ class String; }
namespace time{
class DayOfWeek;
class Instant;
class LocalDate;
class LocalDateTime;
class LocalTime;
class Month;
class ZoneId;
class ZoneOffset;
namespace format{ class DateTimeFormatter; }

//java.time.ZonedDateTime: a local date-time with a zone. Only fixed-offset
//zones are resolved (ZoneOffset directly, named zones as UTC).
class ZonedDateTime : public virtual java::lang::Object, public java::lang::Comparable<ZonedDateTime*> {
    LocalDateTime* dateTime_;
    ZoneOffset* offset_;
    ZoneId* zone_;
    public:

    ZonedDateTime(LocalDateTime* dateTime, ZoneOffset* offset, ZoneId* zone);
    static ZonedDateTime* of(LocalDateTime* localDateTime, ZoneId* zone);
    static ZonedDateTime* of(LocalDate* date, LocalTime* time, ZoneId* zone);
    static ZonedDateTime* of(int year, int month, int dayOfMonth, int hour, int minute, int second, int nanoOfSecond, ZoneId* zone);
    static ZonedDateTime* ofInstant(Instant* instant, ZoneId* zone);
    static ZonedDateTime* now();

    LocalDateTime* toLocalDateTime();
    LocalDate* toLocalDate();
    LocalTime* toLocalTime();
    ZoneId* getZone();
    ZoneOffset* getOffset();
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
    long toEpochSecond();
    Instant* toInstant();
    ZonedDateTime* plusDays(long daysToAdd);
    ZonedDateTime* plusWeeks(long weeksToAdd);
    ZonedDateTime* plusMonths(long monthsToAdd);
    ZonedDateTime* plusYears(long yearsToAdd);
    ZonedDateTime* plusHours(long hoursToAdd);
    ZonedDateTime* plusMinutes(long minutesToAdd);
    ZonedDateTime* plusSeconds(long secondsToAdd);
    ZonedDateTime* plusNanos(long nanosToAdd);
    ZonedDateTime* minusDays(long daysToSubtract);
    ZonedDateTime* minusWeeks(long weeksToSubtract);
    ZonedDateTime* minusMonths(long monthsToSubtract);
    ZonedDateTime* minusYears(long yearsToSubtract);
    ZonedDateTime* minusHours(long hoursToSubtract);
    ZonedDateTime* minusMinutes(long minutesToSubtract);
    ZonedDateTime* minusSeconds(long secondsToSubtract);
    ZonedDateTime* minusNanos(long nanosToSubtract);
    ZonedDateTime* withZoneSameInstant(ZoneId* zone);
    int compareTo(ZonedDateTime* other) override;
    bool equals(java::lang::Object* o) override;
    int hashCode() override;
    java::lang::String* toString() override;
    java::lang::String* format(format::DateTimeFormatter* formatter);
};

}//namespace time
}//namespace java
