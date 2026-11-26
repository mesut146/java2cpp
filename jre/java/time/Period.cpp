//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/time/Period.h"
#include "jre/java/time/CivilDate.h"
#include "jre/java/time/LocalDate.h"
#include "jre/java/lang/String.h"
#include <cstdint>

//definitions for the classes declared in jre/java/time/Period.h; compiled
//into the j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace time{

Period* Period::ZERO = new Period(0, 0, 0);

Period::Period(int years, int months, int days) : years_(years), months_(months), days_(days) {}

static Period* create(int years, int months, int days) {
    return years == 0 && months == 0 && days == 0 ? Period::ZERO : new Period(years, months, days);
}

Period* Period::of(int years, int months, int days) { return create(years, months, days); }
Period* Period::ofYears(int years) { return create(years, 0, 0); }
Period* Period::ofMonths(int months) { return create(0, months, 0); }
Period* Period::ofWeeks(int weeks) { return create(0, 0, weeks * 7); }
Period* Period::ofDays(int days) { return create(0, 0, days); }

Period* Period::between(LocalDate* startDateInclusive, LocalDate* endDateExclusive) {
    long totalMonths = endDateExclusive->getProlepticMonth() - startDateInclusive->getProlepticMonth();
    int days = endDateExclusive->getDayOfMonth() - startDateInclusive->getDayOfMonth();
    if (totalMonths > 0 && days < 0) {
        totalMonths--;
        LocalDate* calcDate = startDateInclusive->plusMonths(totalMonths);
        days = (int) (endDateExclusive->toEpochDay() - calcDate->toEpochDay());
    }
    else if (totalMonths < 0 && days > 0) {
        totalMonths++;
        days -= endDateExclusive->lengthOfMonth();
    }
    return create((int) (totalMonths / 12), (int) (totalMonths % 12), days);
}

int Period::getYears() { return years_; }
int Period::getMonths() { return months_; }
int Period::getDays() { return days_; }
long Period::toTotalMonths() { return years_ * 12L + months_; }
bool Period::isZero() { return years_ == 0 && months_ == 0 && days_ == 0; }
bool Period::isNegative() { return years_ < 0 || months_ < 0 || days_ < 0; }

Period* Period::plus(Period* other) {
    return create(years_ + other->years_, months_ + other->months_, days_ + other->days_);
}
Period* Period::plusYears(long yearsToAdd) { return create(years_ + (int) yearsToAdd, months_, days_); }
Period* Period::plusMonths(long monthsToAdd) { return create(years_, months_ + (int) monthsToAdd, days_); }
Period* Period::plusDays(long daysToAdd) { return create(years_, months_, days_ + (int) daysToAdd); }
Period* Period::minus(Period* other) {
    return create(years_ - other->years_, months_ - other->months_, days_ - other->days_);
}
Period* Period::minusYears(long v) { return plusYears(-v); }
Period* Period::minusMonths(long v) { return plusMonths(-v); }
Period* Period::minusDays(long v) { return plusDays(-v); }
Period* Period::negated() { return create(-years_, -months_, -days_); }
Period* Period::abs() { return isNegative() ? negated() : this; }

Period* Period::normalized() {
    long totalMonths = toTotalMonths();
    long splitYears = detail::floorDivL(totalMonths, 12);
    int splitMonths = (int) detail::floorModL(totalMonths, 12);
    if (splitYears == years_ && splitMonths == months_) return this;
    return create((int) splitYears, splitMonths, days_);
}

bool Period::equals(java::lang::Object* o) {
    Period* other = dynamic_cast<Period*>(o);
    return other != nullptr && years_ == other->years_ && months_ == other->months_ && days_ == other->days_;
}

//years + Integer.rotateLeft(months, 8) + Integer.rotateLeft(days, 16)
int Period::hashCode() {
    uint32_t m = (uint32_t) months_;
    uint32_t d = (uint32_t) days_;
    uint32_t rotl8 = (m << 8) | (m >> 24);
    uint32_t rotl16 = (d << 16) | (d >> 16);
    return (int) ((uint32_t) years_ + rotl8 + rotl16);
}

java::lang::String* Period::toString() {
    if (years_ == 0 && months_ == 0 && days_ == 0) {
        return java::lang::Object::j2cppStringFromUtf8("P0D");
    }
    std::string buf = "P";
    if (years_ != 0) buf += std::to_string(years_) + "Y";
    if (months_ != 0) buf += std::to_string(months_) + "M";
    if (days_ != 0) buf += std::to_string(days_) + "D";
    return java::lang::Object::j2cppStringFromUtf8(buf);
}

}//namespace time
}//namespace java
