#pragma once

#include "jre/java/lang/Object.h"

namespace java{
namespace lang{ class String; }
namespace time{
class LocalDate;

//java.time.Period: a date-based amount in years, months and days.
class Period : public virtual java::lang::Object {
    int years_;
    int months_;
    int days_;
    public:

    static Period* ZERO;

    Period(int years, int months, int days);
    static Period* of(int years, int months, int days);
    static Period* ofYears(int years);
    static Period* ofMonths(int months);
    static Period* ofWeeks(int weeks);
    static Period* ofDays(int days);
    static Period* between(LocalDate* startDateInclusive, LocalDate* endDateExclusive);

    int getYears();
    int getMonths();
    int getDays();
    long toTotalMonths();
    bool isZero();
    bool isNegative();
    Period* plus(Period* other);
    Period* plusYears(long yearsToAdd);
    Period* plusMonths(long monthsToAdd);
    Period* plusDays(long daysToAdd);
    Period* minus(Period* other);
    Period* minusYears(long yearsToSubtract);
    Period* minusMonths(long monthsToSubtract);
    Period* minusDays(long daysToSubtract);
    Period* negated();
    Period* abs();
    Period* normalized();
    bool equals(java::lang::Object* o) override;
    int hashCode() override;
    java::lang::String* toString() override;
};

}//namespace time
}//namespace java
