//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/time/LocalDate.h"
#include "jre/java/time/CivilDate.h"
#include "jre/java/time/DayOfWeek.h"
#include "jre/java/time/LocalDateTime.h"
#include "jre/java/time/LocalTime.h"
#include "jre/java/time/Month.h"
#include "jre/java/time/format/DateTimeFormatter.h"
#include "jre/java/lang/String.h"
#include <algorithm>
#include <chrono>

//definitions for the classes declared in jre/java/time/LocalDate.h; compiled
//into the j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace time{

LocalDate* LocalDate::MIN = new LocalDate(-999999999, 1, 1);
LocalDate* LocalDate::MAX = new LocalDate(999999999, 12, 31);

LocalDate::LocalDate(int year, int month, int day) : year_(year), month_(month), day_(day) {}

LocalDate* LocalDate::of(int year, int month, int dayOfMonth) {
    return new LocalDate(year, month, dayOfMonth);
}

LocalDate* LocalDate::of(int year, Month* month, int dayOfMonth) {
    return new LocalDate(year, month ? month->getValue() : 1, dayOfMonth);
}

LocalDate* LocalDate::ofEpochDay(long epochDay) {
    detail::Civil c = detail::civilFromDays(epochDay);
    return new LocalDate(c.year, c.month, c.day);
}

LocalDate* LocalDate::now() {
    long long nanos = std::chrono::duration_cast<std::chrono::nanoseconds>(
            std::chrono::system_clock::now().time_since_epoch()).count();
    return ofEpochDay(detail::floorDivL(nanos, 86400000000000LL));
}

int LocalDate::getYear() { return year_; }
int LocalDate::getMonthValue() { return month_; }
Month* LocalDate::getMonth() { return Month::of(month_); }
int LocalDate::getDayOfMonth() { return day_; }

int LocalDate::getDayOfYear() {
    int doy = day_;
    for (int m = 1; m < month_; m++) doy += detail::daysInMonth(year_, m);
    return doy;
}

DayOfWeek* LocalDate::getDayOfWeek() {
    return DayOfWeek::of((int) detail::floorModL(toEpochDay() + 3, 7) + 1);
}

long LocalDate::toEpochDay() { return detail::daysFromCivil(year_, month_, day_); }
long LocalDate::getProlepticMonth() { return year_ * 12L + (month_ - 1); }
bool LocalDate::isLeapYear() { return detail::isLeapYear(year_); }
int LocalDate::lengthOfMonth() { return detail::daysInMonth(year_, month_); }
int LocalDate::lengthOfYear() { return isLeapYear() ? 366 : 365; }

//day-of-month clamped to the target month, like LocalDate.resolvePreviousValid
static LocalDate* resolvePreviousValid(int year, int month, int day) {
    return new LocalDate(year, month, std::min(day, detail::daysInMonth(year, month)));
}

LocalDate* LocalDate::plusDays(long daysToAdd) { return ofEpochDay(toEpochDay() + daysToAdd); }
LocalDate* LocalDate::plusWeeks(long weeksToAdd) { return plusDays(weeksToAdd * 7); }

LocalDate* LocalDate::plusMonths(long monthsToAdd) {
    if (monthsToAdd == 0) return this;
    long calcMonths = getProlepticMonth() + monthsToAdd;
    int newYear = (int) detail::floorDivL(calcMonths, 12);
    int newMonth = (int) detail::floorModL(calcMonths, 12) + 1;
    return resolvePreviousValid(newYear, newMonth, day_);
}

LocalDate* LocalDate::plusYears(long yearsToAdd) {
    if (yearsToAdd == 0) return this;
    return resolvePreviousValid(year_ + (int) yearsToAdd, month_, day_);
}

LocalDate* LocalDate::minusDays(long daysToSubtract) { return plusDays(-daysToSubtract); }
LocalDate* LocalDate::minusWeeks(long weeksToSubtract) { return plusWeeks(-weeksToSubtract); }
LocalDate* LocalDate::minusMonths(long monthsToSubtract) { return plusMonths(-monthsToSubtract); }
LocalDate* LocalDate::minusYears(long yearsToSubtract) { return plusYears(-yearsToSubtract); }

bool LocalDate::isBefore(LocalDate* other) { return compareTo(other) < 0; }
bool LocalDate::isAfter(LocalDate* other) { return compareTo(other) > 0; }
bool LocalDate::isEqual(LocalDate* other) { return compareTo(other) == 0; }

LocalDateTime* LocalDate::atTime(LocalTime* time) { return LocalDateTime::of(this, time); }

//JVM compareTo0 returns the field differences, not just -1/0/1
int LocalDate::compareTo(LocalDate* other) {
    if (year_ != other->year_) return year_ - other->year_;
    if (month_ != other->month_) return month_ - other->month_;
    return day_ - other->day_;
}

bool LocalDate::equals(java::lang::Object* o) {
    LocalDate* other = dynamic_cast<LocalDate*>(o);
    return other != nullptr && compareTo(other) == 0;
}

//(year & 0xFFFFF800) ^ ((year << 11) + (month << 6) + day), wrapping like int32
int LocalDate::hashCode() {
    uint32_t y = (uint32_t) year_;
    uint32_t m = (uint32_t) month_;
    uint32_t d = (uint32_t) day_;
    return (int) ((y & 0xFFFFF800u) ^ ((y << 11) + (m << 6) + d));
}

java::lang::String* LocalDate::toString() {
    std::string out = detail::yearText(year_);
    out += "-" + detail::pad2(month_) + "-" + detail::pad2(day_);
    return java::lang::Object::j2cppStringFromUtf8(out);
}

java::lang::String* LocalDate::format(format::DateTimeFormatter* formatter) {
    return formatter ? formatter->format(this) : nullptr;
}

}//namespace time
}//namespace java
