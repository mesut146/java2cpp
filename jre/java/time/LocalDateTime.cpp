//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/time/LocalDateTime.h"
#include "jre/java/time/CivilDate.h"
#include "jre/java/time/DayOfWeek.h"
#include "jre/java/time/LocalDate.h"
#include "jre/java/time/LocalTime.h"
#include "jre/java/time/Month.h"
#include "jre/java/time/ZoneOffset.h"
#include "jre/java/time/format/DateTimeFormatter.h"
#include "jre/java/lang/String.h"
#include <chrono>

//definitions for the classes declared in jre/java/time/LocalDateTime.h;
//compiled into the j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace time{

LocalDateTime::LocalDateTime(LocalDate* date, LocalTime* time) : date_(date), time_(time) {}

LocalDateTime* LocalDateTime::of(LocalDate* date, LocalTime* time) {
    return new LocalDateTime(date, time);
}
LocalDateTime* LocalDateTime::of(int year, int month, int dayOfMonth, int hour, int minute) {
    return new LocalDateTime(LocalDate::of(year, month, dayOfMonth), LocalTime::of(hour, minute));
}
LocalDateTime* LocalDateTime::of(int year, int month, int dayOfMonth, int hour, int minute, int second) {
    return new LocalDateTime(LocalDate::of(year, month, dayOfMonth), LocalTime::of(hour, minute, second));
}
LocalDateTime* LocalDateTime::of(int year, int month, int dayOfMonth, int hour, int minute, int second, int nanoOfSecond) {
    return new LocalDateTime(LocalDate::of(year, month, dayOfMonth),
                             LocalTime::of(hour, minute, second, nanoOfSecond));
}

LocalDateTime* LocalDateTime::ofEpochSecond(long epochSecond, int nanoOfSecond, ZoneOffset* offset) {
    long localSecond = epochSecond + (offset ? offset->getTotalSeconds() : 0);
    long localEpochDay = detail::floorDivL(localSecond, 86400);
    long secsOfDay = detail::floorModL(localSecond, 86400);
    LocalTime* t = LocalTime::ofSecondOfDay(secsOfDay);
    return new LocalDateTime(LocalDate::ofEpochDay(localEpochDay),
                             new LocalTime(t->getHour(), t->getMinute(), t->getSecond(), nanoOfSecond));
}

LocalDateTime* LocalDateTime::now() {
    long long nanos = std::chrono::duration_cast<std::chrono::nanoseconds>(
            std::chrono::system_clock::now().time_since_epoch()).count();
    long epochSecond = detail::floorDivL(nanos, 1000000000L);
    int nano = (int) detail::floorModL(nanos, 1000000000L);
    return ofEpochSecond(epochSecond, nano, nullptr);
}

int LocalDateTime::getYear() { return date_->getYear(); }
Month* LocalDateTime::getMonth() { return date_->getMonth(); }
int LocalDateTime::getMonthValue() { return date_->getMonthValue(); }
int LocalDateTime::getDayOfMonth() { return date_->getDayOfMonth(); }
int LocalDateTime::getDayOfYear() { return date_->getDayOfYear(); }
DayOfWeek* LocalDateTime::getDayOfWeek() { return date_->getDayOfWeek(); }
int LocalDateTime::getHour() { return time_->getHour(); }
int LocalDateTime::getMinute() { return time_->getMinute(); }
int LocalDateTime::getSecond() { return time_->getSecond(); }
int LocalDateTime::getNano() { return time_->getNano(); }
LocalDate* LocalDateTime::toLocalDate() { return date_; }
LocalTime* LocalDateTime::toLocalTime() { return time_; }

long LocalDateTime::toEpochSecond(ZoneOffset* offset) {
    return date_->toEpochDay() * 86400 + time_->toSecondOfDay()
            - (offset ? offset->getTotalSeconds() : 0);
}

LocalDateTime* LocalDateTime::plusDays(long daysToAdd) { return new LocalDateTime(date_->plusDays(daysToAdd), time_); }
LocalDateTime* LocalDateTime::plusWeeks(long weeksToAdd) { return new LocalDateTime(date_->plusWeeks(weeksToAdd), time_); }
LocalDateTime* LocalDateTime::plusMonths(long monthsToAdd) { return new LocalDateTime(date_->plusMonths(monthsToAdd), time_); }
LocalDateTime* LocalDateTime::plusYears(long yearsToAdd) { return new LocalDateTime(date_->plusYears(yearsToAdd), time_); }

LocalDateTime* LocalDateTime::plusNanos(long nanosToAdd) {
    if (nanosToAdd == 0) return this;
    long total = time_->toNanoOfDay() + nanosToAdd;
    long days = detail::floorDivL(total, 86400000000000LL);
    long nod = detail::floorModL(total, 86400000000000LL);
    return new LocalDateTime(date_->plusDays(days), LocalTime::ofNanoOfDay(nod));
}
LocalDateTime* LocalDateTime::plusSeconds(long secondsToAdd) { return plusNanos(secondsToAdd * 1000000000L); }
LocalDateTime* LocalDateTime::plusMinutes(long minutesToAdd) { return plusNanos(minutesToAdd * 60000000000L); }
LocalDateTime* LocalDateTime::plusHours(long hoursToAdd) { return plusNanos(hoursToAdd * 3600000000000L); }

LocalDateTime* LocalDateTime::minusDays(long v) { return plusDays(-v); }
LocalDateTime* LocalDateTime::minusWeeks(long v) { return plusWeeks(-v); }
LocalDateTime* LocalDateTime::minusMonths(long v) { return plusMonths(-v); }
LocalDateTime* LocalDateTime::minusYears(long v) { return plusYears(-v); }
LocalDateTime* LocalDateTime::minusHours(long v) { return plusHours(-v); }
LocalDateTime* LocalDateTime::minusMinutes(long v) { return plusMinutes(-v); }
LocalDateTime* LocalDateTime::minusSeconds(long v) { return plusSeconds(-v); }
LocalDateTime* LocalDateTime::minusNanos(long v) { return plusNanos(-v); }

bool LocalDateTime::isBefore(LocalDateTime* other) { return compareTo(other) < 0; }
bool LocalDateTime::isAfter(LocalDateTime* other) { return compareTo(other) > 0; }

int LocalDateTime::compareTo(LocalDateTime* other) {
    int cmp = date_->compareTo(other->date_);
    if (cmp == 0) cmp = time_->compareTo(other->time_);
    return cmp;
}

bool LocalDateTime::equals(java::lang::Object* o) {
    LocalDateTime* other = dynamic_cast<LocalDateTime*>(o);
    return other != nullptr && date_->equals(other->date_) && time_->equals(other->time_);
}

int LocalDateTime::hashCode() { return date_->hashCode() ^ time_->hashCode(); }

java::lang::String* LocalDateTime::toString() {
    std::string out = *date_->toString()->utf8() + "T" + *time_->toString()->utf8();
    return java::lang::Object::j2cppStringFromUtf8(out);
}

java::lang::String* LocalDateTime::format(format::DateTimeFormatter* formatter) {
    return formatter ? formatter->format(this) : nullptr;
}

}//namespace time
}//namespace java
