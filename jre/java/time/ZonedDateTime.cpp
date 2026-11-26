//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/time/ZonedDateTime.h"
#include "jre/java/time/Instant.h"
#include "jre/java/time/LocalDate.h"
#include "jre/java/time/LocalDateTime.h"
#include "jre/java/time/LocalTime.h"
#include "jre/java/time/ZoneId.h"
#include "jre/java/time/ZoneOffset.h"
#include "jre/java/time/format/DateTimeFormatter.h"
#include "jre/java/lang/String.h"
#include <cstdint>

//definitions for the classes declared in jre/java/time/ZonedDateTime.h;
//compiled into the j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace time{

ZonedDateTime::ZonedDateTime(LocalDateTime* dateTime, ZoneOffset* offset, ZoneId* zone)
        : dateTime_(dateTime), offset_(offset), zone_(zone) {}

static ZoneOffset* resolveOffset(ZoneId* zone) {
    if (!zone) return ZoneOffset::UTC;
    ZoneOffset* off = dynamic_cast<ZoneOffset*>(zone);
    return off ? off : zone->getOffset(0);
}

ZonedDateTime* ZonedDateTime::of(LocalDateTime* localDateTime, ZoneId* zone) {
    return new ZonedDateTime(localDateTime, resolveOffset(zone), zone);
}

ZonedDateTime* ZonedDateTime::of(LocalDate* date, LocalTime* time, ZoneId* zone) {
    return of(LocalDateTime::of(date, time), zone);
}

ZonedDateTime* ZonedDateTime::of(int year, int month, int dayOfMonth, int hour, int minute, int second, int nanoOfSecond, ZoneId* zone) {
    return of(LocalDateTime::of(year, month, dayOfMonth, hour, minute, second, nanoOfSecond), zone);
}

ZonedDateTime* ZonedDateTime::ofInstant(Instant* instant, ZoneId* zone) {
    ZoneOffset* off = resolveOffset(zone);
    return new ZonedDateTime(LocalDateTime::ofEpochSecond(instant->getEpochSecond(), instant->getNano(), off),
                             off, zone);
}

ZonedDateTime* ZonedDateTime::now() {
    return ofInstant(Instant::now(), ZoneId::of(java::lang::Object::j2cppStringFromUtf8("Z")));
}

LocalDateTime* ZonedDateTime::toLocalDateTime() { return dateTime_; }
LocalDate* ZonedDateTime::toLocalDate() { return dateTime_->toLocalDate(); }
LocalTime* ZonedDateTime::toLocalTime() { return dateTime_->toLocalTime(); }
ZoneId* ZonedDateTime::getZone() { return zone_; }
ZoneOffset* ZonedDateTime::getOffset() { return offset_; }

int ZonedDateTime::getYear() { return dateTime_->getYear(); }
Month* ZonedDateTime::getMonth() { return dateTime_->getMonth(); }
int ZonedDateTime::getMonthValue() { return dateTime_->getMonthValue(); }
int ZonedDateTime::getDayOfMonth() { return dateTime_->getDayOfMonth(); }
int ZonedDateTime::getDayOfYear() { return dateTime_->getDayOfYear(); }
DayOfWeek* ZonedDateTime::getDayOfWeek() { return dateTime_->getDayOfWeek(); }
int ZonedDateTime::getHour() { return dateTime_->getHour(); }
int ZonedDateTime::getMinute() { return dateTime_->getMinute(); }
int ZonedDateTime::getSecond() { return dateTime_->getSecond(); }
int ZonedDateTime::getNano() { return dateTime_->getNano(); }
long ZonedDateTime::toEpochSecond() { return dateTime_->toEpochSecond(offset_); }
Instant* ZonedDateTime::toInstant() { return Instant::ofEpochSecond(toEpochSecond(), getNano()); }

ZonedDateTime* ZonedDateTime::plusDays(long v) { return new ZonedDateTime(dateTime_->plusDays(v), offset_, zone_); }
ZonedDateTime* ZonedDateTime::plusWeeks(long v) { return new ZonedDateTime(dateTime_->plusWeeks(v), offset_, zone_); }
ZonedDateTime* ZonedDateTime::plusMonths(long v) { return new ZonedDateTime(dateTime_->plusMonths(v), offset_, zone_); }
ZonedDateTime* ZonedDateTime::plusYears(long v) { return new ZonedDateTime(dateTime_->plusYears(v), offset_, zone_); }
ZonedDateTime* ZonedDateTime::plusHours(long v) { return new ZonedDateTime(dateTime_->plusHours(v), offset_, zone_); }
ZonedDateTime* ZonedDateTime::plusMinutes(long v) { return new ZonedDateTime(dateTime_->plusMinutes(v), offset_, zone_); }
ZonedDateTime* ZonedDateTime::plusSeconds(long v) { return new ZonedDateTime(dateTime_->plusSeconds(v), offset_, zone_); }
ZonedDateTime* ZonedDateTime::plusNanos(long v) { return new ZonedDateTime(dateTime_->plusNanos(v), offset_, zone_); }
ZonedDateTime* ZonedDateTime::minusDays(long v) { return plusDays(-v); }
ZonedDateTime* ZonedDateTime::minusWeeks(long v) { return plusWeeks(-v); }
ZonedDateTime* ZonedDateTime::minusMonths(long v) { return plusMonths(-v); }
ZonedDateTime* ZonedDateTime::minusYears(long v) { return plusYears(-v); }
ZonedDateTime* ZonedDateTime::minusHours(long v) { return plusHours(-v); }
ZonedDateTime* ZonedDateTime::minusMinutes(long v) { return plusMinutes(-v); }
ZonedDateTime* ZonedDateTime::minusSeconds(long v) { return plusSeconds(-v); }
ZonedDateTime* ZonedDateTime::minusNanos(long v) { return plusNanos(-v); }

ZonedDateTime* ZonedDateTime::withZoneSameInstant(ZoneId* zone) {
    return zone_ == zone ? this : ofInstant(toInstant(), zone);
}

int ZonedDateTime::compareTo(ZonedDateTime* other) {
    long a = toEpochSecond();
    long b = other->toEpochSecond();
    int cmp = a < b ? -1 : (a > b ? 1 : 0);
    if (cmp == 0) cmp = (int) (toLocalTime()->toNanoOfDay() - other->toLocalTime()->toNanoOfDay());
    return cmp;
}

bool ZonedDateTime::equals(java::lang::Object* o) {
    ZonedDateTime* other = dynamic_cast<ZonedDateTime*>(o);
    return other != nullptr && dateTime_->equals(other->dateTime_)
            && offset_->equals(other->offset_) && zone_->equals(other->zone_);
}

//dateTime.hashCode() ^ offset.hashCode() ^ Integer.rotateLeft(zone.hashCode(), 3)
int ZonedDateTime::hashCode() {
    uint32_t z = (uint32_t) zone_->hashCode();
    uint32_t rotl3 = (z << 3) | (z >> 29);
    return dateTime_->hashCode() ^ offset_->hashCode() ^ (int) rotl3;
}

java::lang::String* ZonedDateTime::toString() {
    std::string str = *dateTime_->toString()->utf8() + *offset_->toString()->utf8();
    if (offset_ != zone_) str += "[" + *zone_->toString()->utf8() + "]";
    return java::lang::Object::j2cppStringFromUtf8(str);
}

java::lang::String* ZonedDateTime::format(format::DateTimeFormatter* formatter) {
    return formatter ? formatter->format(this) : nullptr;
}

}//namespace time
}//namespace java
