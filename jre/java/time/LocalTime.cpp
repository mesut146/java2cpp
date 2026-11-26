//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/time/LocalTime.h"
#include "jre/java/time/CivilDate.h"
#include "jre/java/time/format/DateTimeFormatter.h"
#include "jre/java/lang/String.h"
#include <chrono>

//definitions for the classes declared in jre/java/time/LocalTime.h; compiled
//into the j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace time{

LocalTime* LocalTime::MIDNIGHT = new LocalTime(0, 0, 0, 0);
LocalTime* LocalTime::MIN = new LocalTime(0, 0, 0, 0);
LocalTime* LocalTime::MAX = new LocalTime(23, 59, 59, 999999999);
LocalTime* LocalTime::NOON = new LocalTime(12, 0, 0, 0);

LocalTime::LocalTime(int hour, int minute, int second, int nano)
        : hour_(hour), minute_(minute), second_(second), nano_(nano) {}

LocalTime* LocalTime::of(int hour, int minute) { return new LocalTime(hour, minute, 0, 0); }
LocalTime* LocalTime::of(int hour, int minute, int second) { return new LocalTime(hour, minute, second, 0); }
LocalTime* LocalTime::of(int hour, int minute, int second, int nanoOfSecond) {
    return new LocalTime(hour, minute, second, nanoOfSecond);
}

LocalTime* LocalTime::ofSecondOfDay(long secondOfDay) {
    long sod = detail::floorModL(secondOfDay, 86400);
    int h = (int) (sod / 3600);
    int m = (int) ((sod % 3600) / 60);
    int s = (int) (sod % 60);
    return new LocalTime(h, m, s, 0);
}

LocalTime* LocalTime::ofNanoOfDay(long nanoOfDay) {
    long nod = detail::floorModL(nanoOfDay, 86400000000000LL);
    int h = (int) (nod / 3600000000000LL);
    long rem = nod % 3600000000000LL;
    int m = (int) (rem / 60000000000LL);
    rem %= 60000000000LL;
    int s = (int) (rem / 1000000000LL);
    int n = (int) (rem % 1000000000LL);
    return new LocalTime(h, m, s, n);
}

LocalTime* LocalTime::now() {
    long long nanos = std::chrono::duration_cast<std::chrono::nanoseconds>(
            std::chrono::system_clock::now().time_since_epoch()).count();
    return ofNanoOfDay(detail::floorModL(nanos, 86400000000000LL));
}

int LocalTime::getHour() { return hour_; }
int LocalTime::getMinute() { return minute_; }
int LocalTime::getSecond() { return second_; }
int LocalTime::getNano() { return nano_; }
long LocalTime::toSecondOfDay() { return (hour_ * 60L + minute_) * 60 + second_; }
long LocalTime::toNanoOfDay() { return toSecondOfDay() * 1000000000L + nano_; }
LocalTime* LocalTime::withNano(int nanoOfSecond) { return new LocalTime(hour_, minute_, second_, nanoOfSecond); }

LocalTime* LocalTime::plusNanos(long nanosToAdd) {
    if (nanosToAdd == 0) return this;
    return ofNanoOfDay(toNanoOfDay() + nanosToAdd);
}
LocalTime* LocalTime::plusSeconds(long secondsToAdd) { return plusNanos(secondsToAdd * 1000000000L); }
LocalTime* LocalTime::plusMinutes(long minutesToAdd) { return plusNanos(minutesToAdd * 60000000000L); }
LocalTime* LocalTime::plusHours(long hoursToAdd) { return plusNanos(hoursToAdd * 3600000000000L); }
LocalTime* LocalTime::minusNanos(long nanosToSubtract) { return plusNanos(-nanosToSubtract); }
LocalTime* LocalTime::minusSeconds(long secondsToSubtract) { return plusSeconds(-secondsToSubtract); }
LocalTime* LocalTime::minusMinutes(long minutesToSubtract) { return plusMinutes(-minutesToSubtract); }
LocalTime* LocalTime::minusHours(long hoursToSubtract) { return plusHours(-hoursToSubtract); }

bool LocalTime::isBefore(LocalTime* other) { return compareTo(other) < 0; }
bool LocalTime::isAfter(LocalTime* other) { return compareTo(other) > 0; }

//JVM compareTo returns the field differences, not just -1/0/1
int LocalTime::compareTo(LocalTime* other) {
    if (hour_ != other->hour_) return hour_ - other->hour_;
    if (minute_ != other->minute_) return minute_ - other->minute_;
    if (second_ != other->second_) return second_ - other->second_;
    return nano_ - other->nano_;
}

bool LocalTime::equals(java::lang::Object* o) {
    LocalTime* other = dynamic_cast<LocalTime*>(o);
    return other != nullptr && compareTo(other) == 0;
}

//Long.hashCode(toNanoOfDay()) = (int) (v ^ (v >>> 32))
int LocalTime::hashCode() {
    uint64_t v = (uint64_t) toNanoOfDay();
    return (int) (uint32_t) (v ^ (v >> 32));
}

java::lang::String* LocalTime::toString() {
    std::string out = detail::pad2(hour_) + ":" + detail::pad2(minute_);
    if (second_ > 0 || nano_ > 0) {
        out += ":" + detail::pad2(second_);
        if (nano_ > 0) out += "." + detail::fractionText(nano_);
    }
    return java::lang::Object::j2cppStringFromUtf8(out);
}

java::lang::String* LocalTime::format(format::DateTimeFormatter* formatter) {
    return formatter ? formatter->format(this) : nullptr;
}

}//namespace time
}//namespace java
