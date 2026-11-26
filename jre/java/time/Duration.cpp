//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/time/Duration.h"
#include "jre/java/time/CivilDate.h"
#include "jre/java/time/Instant.h"
#include "jre/java/lang/String.h"

//definitions for the classes declared in jre/java/time/Duration.h; compiled
//into the j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace time{

Duration* Duration::ZERO = new Duration(0, 0);

Duration::Duration(long seconds, int nanos) : seconds_(seconds), nanos_(nanos) {}

static Duration* create(long seconds, long nanoAdjustment) {
    long secs = seconds + detail::floorDivL(nanoAdjustment, 1000000000L);
    int nos = (int) detail::floorModL(nanoAdjustment, 1000000000L);
    return secs == 0 && nos == 0 ? Duration::ZERO : new Duration(secs, nos);
}

Duration* Duration::ofDays(long days) { return create(days * 86400, 0); }
Duration* Duration::ofHours(long hours) { return create(hours * 3600, 0); }
Duration* Duration::ofMinutes(long minutes) { return create(minutes * 60, 0); }
Duration* Duration::ofSeconds(long seconds) { return create(seconds, 0); }
Duration* Duration::ofSeconds(long seconds, long nanoAdjustment) { return create(seconds, nanoAdjustment); }

Duration* Duration::ofMillis(long millis) {
    long secs = millis / 1000;
    long mos = millis % 1000;
    if (mos < 0) {
        mos += 1000;
        secs--;
    }
    return create(secs, mos * 1000000);
}

Duration* Duration::ofNanos(long nanos) {
    long secs = nanos / 1000000000L;
    long nos = nanos % 1000000000L;
    if (nos < 0) {
        nos += 1000000000L;
        secs--;
    }
    return create(secs, nos);
}

//the JVM first tries until(NANOS) and falls back to a seconds+nanos split on
//overflow; the exact total-nanos form is equivalent for in-range values
Duration* Duration::between(Instant* startInclusive, Instant* endExclusive) {
    long secsDiff = endExclusive->getEpochSecond() - startInclusive->getEpochSecond();
    long totalNanos = secsDiff * 1000000000L + ((long) endExclusive->getNano() - startInclusive->getNano());
    return ofNanos(totalNanos);
}

long Duration::getSeconds() { return seconds_; }
int Duration::getNano() { return nanos_; }
long Duration::toMillis() { return seconds_ * 1000 + nanos_ / 1000000; }
long Duration::toNanos() { return seconds_ * 1000000000L + nanos_; }
long Duration::toMinutes() { return seconds_ / 60; }
long Duration::toHours() { return seconds_ / 3600; }
long Duration::toDays() { return seconds_ / 86400; }
bool Duration::isZero() { return seconds_ == 0 && nanos_ == 0; }
bool Duration::isNegative() { return seconds_ < 0; }
bool Duration::isPositive() { return seconds_ > 0 || (seconds_ == 0 && nanos_ > 0); }

//private plus(secondsToAdd, nanosToAdd) of the JVM
Duration* Duration::plusSecondsRaw(long secondsToAdd, long nanosToAdd) {
    if ((secondsToAdd | nanosToAdd) == 0) return this;
    long epochSec = seconds_ + secondsToAdd;
    epochSec += nanosToAdd / 1000000000L;
    nanosToAdd %= 1000000000L;
    long nanoAdjustment = nanos_ + nanosToAdd;
    return ofSeconds(epochSec, nanoAdjustment);
}

Duration* Duration::plus(Duration* duration) {
    return plusSecondsRaw(duration->seconds_, duration->nanos_);
}

Duration* Duration::plusDays(long daysToAdd) { return plusSecondsRaw(daysToAdd * 86400, 0); }
Duration* Duration::plusHours(long hoursToAdd) { return plusSecondsRaw(hoursToAdd * 3600, 0); }
Duration* Duration::plusMinutes(long minutesToAdd) { return plusSecondsRaw(minutesToAdd * 60, 0); }
Duration* Duration::plusSeconds(long secondsToAdd) { return plusSecondsRaw(secondsToAdd, 0); }
Duration* Duration::plusMillis(long millisToAdd) {
    return plusSecondsRaw(millisToAdd / 1000, (millisToAdd % 1000) * 1000000);
}
Duration* Duration::plusNanos(long nanosToAdd) { return plusSecondsRaw(0, nanosToAdd); }

Duration* Duration::minus(Duration* duration) { return plusSecondsRaw(-duration->seconds_, -duration->nanos_); }
Duration* Duration::minusDays(long v) { return plusDays(-v); }
Duration* Duration::minusHours(long v) { return plusHours(-v); }
Duration* Duration::minusMinutes(long v) { return plusMinutes(-v); }
Duration* Duration::minusSeconds(long v) { return plusSeconds(-v); }
Duration* Duration::minusMillis(long v) { return plusMillis(-v); }
Duration* Duration::minusNanos(long v) { return plusNanos(-v); }

Duration* Duration::multipliedBy(long multiplicand) {
    if (multiplicand == 0) return ZERO;
    if (multiplicand == 1) return this;
    __int128 total = (__int128) seconds_ * 1000000000 + nanos_;
    total *= multiplicand;
    return ofSeconds((long) (total / 1000000000), (long) (total % 1000000000));
}

Duration* Duration::dividedBy(long divisor) {
    if (divisor == 0 || divisor == 1) return divisor == 1 ? this : nullptr;
    __int128 total = (__int128) seconds_ * 1000000000 + nanos_;
    total /= divisor;
    return ofSeconds((long) (total / 1000000000), (long) (total % 1000000000));
}

Duration* Duration::negated() { return multipliedBy(-1); }
Duration* Duration::abs() { return isNegative() ? negated() : this; }

int Duration::compareTo(Duration* other) {
    if (seconds_ != other->seconds_) return seconds_ < other->seconds_ ? -1 : 1;
    if (nanos_ != other->nanos_) return nanos_ < other->nanos_ ? -1 : 1;
    return 0;
}

bool Duration::equals(java::lang::Object* o) {
    Duration* other = dynamic_cast<Duration*>(o);
    return other != nullptr && seconds_ == other->seconds_ && nanos_ == other->nanos_;
}

int Duration::hashCode() {
    uint64_t s = (uint64_t) seconds_;
    uint32_t h = (uint32_t) (s ^ (s >> 32));
    return (int) (h + 51u * (uint32_t) nanos_);
}

java::lang::String* Duration::toString() {
    if (seconds_ == 0 && nanos_ == 0) return java::lang::Object::j2cppStringFromUtf8("PT0S");
    long effectiveTotalSecs = seconds_;
    if (seconds_ < 0 && nanos_ > 0) effectiveTotalSecs++;
    long hours = effectiveTotalSecs / 3600;
    int minutes = (int) ((effectiveTotalSecs % 3600) / 60);
    int secs = (int) (effectiveTotalSecs % 60);
    std::string buf = "PT";
    if (hours != 0) buf += std::to_string(hours) + "H";
    if (minutes != 0) buf += std::to_string(minutes) + "M";
    if (secs == 0 && nanos_ == 0 && buf.size() > 2) {
        return java::lang::Object::j2cppStringFromUtf8(buf);
    }
    if (seconds_ < 0 && nanos_ > 0) {
        buf += secs == 0 ? "-0" : std::to_string(secs);
    }
    else {
        buf += std::to_string(secs);
    }
    if (nanos_ > 0) {
        size_t pos = buf.size();
        buf += std::to_string(seconds_ < 0 ? 2000000000L - nanos_ : 1000000000L + nanos_);
        while (!buf.empty() && buf.back() == '0') buf.pop_back();
        buf[pos] = '.';
    }
    buf += "S";
    return java::lang::Object::j2cppStringFromUtf8(buf);
}

}//namespace time
}//namespace java
