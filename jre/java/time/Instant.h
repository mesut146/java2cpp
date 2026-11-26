#pragma once

#include "jre/java/lang/Comparable.h"
#include "jre/java/lang/Object.h"

namespace java{
namespace lang{ class String; }
namespace time{
namespace format{ class DateTimeFormatter; }

//java.time.Instant: a point on the UTC time-line, stored as epoch seconds
//plus a nano-of-second adjustment in [0, 999999999].
class Instant : public virtual java::lang::Object, public java::lang::Comparable<Instant*> {
    long seconds_;
    int nanos_;
    public:

    static Instant* EPOCH;

    Instant(long seconds, int nanos);
    static Instant* ofEpochSecond(long epochSecond);
    static Instant* ofEpochSecond(long epochSecond, long nanoAdjustment);
    static Instant* ofEpochMilli(long epochMilli);
    static Instant* now();

    long getEpochSecond();
    int getNano();
    long toEpochMilli();
    Instant* plusSeconds(long secondsToAdd);
    Instant* plusMillis(long millisToAdd);
    Instant* plusNanos(long nanosToAdd);
    Instant* minusSeconds(long secondsToSubtract);
    Instant* minusMillis(long millisToSubtract);
    Instant* minusNanos(long nanosToSubtract);
    bool isBefore(Instant* other);
    bool isAfter(Instant* other);
    int compareTo(Instant* other) override;
    bool equals(java::lang::Object* o) override;
    int hashCode() override;
    java::lang::String* toString() override;
    java::lang::String* format(format::DateTimeFormatter* formatter);
};

}//namespace time
}//namespace java
