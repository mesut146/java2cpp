//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/time/Instant.h"
#include "jre/java/time/CivilDate.h"
#include "jre/java/time/format/DateTimeFormatter.h"
#include "jre/java/lang/String.h"
#include <chrono>

//definitions for the classes declared in jre/java/time/Instant.h; compiled
//into the j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace time{

Instant* Instant::EPOCH = new Instant(0, 0);

Instant::Instant(long seconds, int nanos) : seconds_(seconds), nanos_(nanos) {}

//normalizes an arbitrary nano adjustment into [0, 999999999]
static Instant* create(long seconds, long nanoOfSecond) {
    long s = seconds + detail::floorDivL(nanoOfSecond, 1000000000L);
    int n = (int) detail::floorModL(nanoOfSecond, 1000000000L);
    return s == 0 && n == 0 ? Instant::EPOCH : new Instant(s, n);
}

Instant* Instant::ofEpochSecond(long epochSecond) { return create(epochSecond, 0); }
Instant* Instant::ofEpochSecond(long epochSecond, long nanoAdjustment) {
    return create(epochSecond, nanoAdjustment);
}
Instant* Instant::ofEpochMilli(long epochMilli) {
    return create(detail::floorDivL(epochMilli, 1000),
                  detail::floorModL(epochMilli, 1000) * 1000000);
}

Instant* Instant::now() {
    long long nanos = std::chrono::duration_cast<std::chrono::nanoseconds>(
            std::chrono::system_clock::now().time_since_epoch()).count();
    return create(detail::floorDivL(nanos, 1000000000L),
                  detail::floorModL(nanos, 1000000000L));
}

long Instant::getEpochSecond() { return seconds_; }
int Instant::getNano() { return nanos_; }
long Instant::toEpochMilli() { return seconds_ * 1000 + nanos_ / 1000000; }

Instant* Instant::plusSeconds(long secondsToAdd) { return create(seconds_ + secondsToAdd, nanos_); }
Instant* Instant::plusMillis(long millisToAdd) {
    return create(seconds_ + detail::floorDivL(millisToAdd, 1000),
                  nanos_ + detail::floorModL(millisToAdd, 1000) * 1000000);
}
Instant* Instant::plusNanos(long nanosToAdd) { return create(seconds_, nanos_ + nanosToAdd); }
Instant* Instant::minusSeconds(long v) { return plusSeconds(-v); }
Instant* Instant::minusMillis(long v) { return plusMillis(-v); }
Instant* Instant::minusNanos(long v) { return plusNanos(-v); }

bool Instant::isBefore(Instant* other) { return compareTo(other) < 0; }
bool Instant::isAfter(Instant* other) { return compareTo(other) > 0; }

int Instant::compareTo(Instant* other) {
    if (seconds_ != other->seconds_) return seconds_ < other->seconds_ ? -1 : 1;
    return nanos_ - other->nanos_;
}

bool Instant::equals(java::lang::Object* o) {
    Instant* other = dynamic_cast<Instant*>(o);
    return other != nullptr && seconds_ == other->seconds_ && nanos_ == other->nanos_;
}

//((int) (seconds ^ (seconds >>> 32))) + 51 * nanos, wrapping like int32
int Instant::hashCode() {
    uint64_t s = (uint64_t) seconds_;
    uint32_t h = (uint32_t) (s ^ (s >> 32));
    return (int) (h + 51u * (uint32_t) nanos_);
}

//DateTimeFormatter.ISO_INSTANT: UTC civil date-time plus 'Z'
java::lang::String* Instant::toString() {
    long days = detail::floorDivL(seconds_, 86400);
    long sod = detail::floorModL(seconds_, 86400);
    detail::Civil c = detail::civilFromDays(days);
    std::string out = detail::yearText(c.year) + "-" + detail::pad2(c.month) + "-" + detail::pad2(c.day)
            + "T" + detail::pad2(sod / 3600) + ":" + detail::pad2((sod % 3600) / 60) + ":" + detail::pad2(sod % 60);
    if (nanos_ != 0) out += "." + detail::fractionText(nanos_);
    out += "Z";
    return java::lang::Object::j2cppStringFromUtf8(out);
}

java::lang::String* Instant::format(format::DateTimeFormatter* formatter) {
    return formatter ? formatter->format(this) : nullptr;
}

}//namespace time
}//namespace java
