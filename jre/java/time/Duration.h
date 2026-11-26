#pragma once

#include "jre/java/lang/Comparable.h"
#include "jre/java/lang/Object.h"

namespace java{
namespace lang{ class String; }
namespace time{
class Instant;

//java.time.Duration: a time-based amount, stored as seconds plus a
//nano-of-second adjustment in [0, 999999999].
class Duration : public virtual java::lang::Object, public java::lang::Comparable<Duration*> {
    long seconds_;
    int nanos_;
    public:

    static Duration* ZERO;

    Duration(long seconds, int nanos);
    static Duration* ofDays(long days);
    static Duration* ofHours(long hours);
    static Duration* ofMinutes(long minutes);
    static Duration* ofSeconds(long seconds);
    static Duration* ofSeconds(long seconds, long nanoAdjustment);
    static Duration* ofMillis(long millis);
    static Duration* ofNanos(long nanos);
    static Duration* between(Instant* startInclusive, Instant* endExclusive);

    long getSeconds();
    int getNano();
    long toMillis();
    long toNanos();
    long toMinutes();
    long toHours();
    long toDays();
    bool isZero();
    bool isNegative();
    bool isPositive();
    Duration* plus(Duration* duration);
    Duration* plusDays(long daysToAdd);
    Duration* plusHours(long hoursToAdd);
    Duration* plusMinutes(long minutesToAdd);
    Duration* plusSeconds(long secondsToAdd);
    Duration* plusMillis(long millisToAdd);
    Duration* plusNanos(long nanosToAdd);
    Duration* minus(Duration* duration);
    Duration* minusDays(long daysToSubtract);
    Duration* minusHours(long hoursToSubtract);
    Duration* minusMinutes(long minutesToSubtract);
    Duration* minusSeconds(long secondsToSubtract);
    Duration* minusMillis(long millisToSubtract);
    Duration* minusNanos(long nanosToSubtract);
    Duration* negated();
    Duration* abs();
    Duration* multipliedBy(long multiplicand);
    Duration* dividedBy(long divisor);
    int compareTo(Duration* other) override;
    bool equals(java::lang::Object* o) override;
    int hashCode() override;
    java::lang::String* toString() override;
    private:
    Duration* plusSecondsRaw(long secondsToAdd, long nanosToAdd);
};

}//namespace time
}//namespace java
