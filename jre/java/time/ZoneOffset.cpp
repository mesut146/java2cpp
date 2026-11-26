//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/time/ZoneOffset.h"
#include "jre/java/time/CivilDate.h"
#include "jre/java/lang/String.h"
#include <cstdlib>

//definitions for the classes declared in jre/java/time/ZoneOffset.h; compiled
//into the j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace time{

ZoneOffset* ZoneOffset::UTC = new ZoneOffset(0);
ZoneOffset* ZoneOffset::MIN = new ZoneOffset(-18 * 3600);
ZoneOffset* ZoneOffset::MAX = new ZoneOffset(18 * 3600);

ZoneOffset::ZoneOffset(int totalSeconds) : ZoneId(buildId(totalSeconds)), totalSeconds_(totalSeconds) {}

std::string ZoneOffset::buildId(int totalSeconds) {
    if (totalSeconds == 0) return "Z";
    int absTotalSeconds = totalSeconds < 0 ? -totalSeconds : totalSeconds;
    int absHours = absTotalSeconds / 3600;
    int absMinutes = (absTotalSeconds / 60) % 60;
    std::string buf = totalSeconds < 0 ? "-" : "+";
    buf += detail::pad2(absHours);
    buf += ":" + detail::pad2(absMinutes);
    int absSeconds = absTotalSeconds % 60;
    if (absSeconds != 0) buf += ":" + detail::pad2(absSeconds);
    return buf;
}

//parse a two digit zero-prefixed number, like the JVM's parseNumber
static int parseNumber(const std::string& id, size_t pos, bool precededByColon) {
    if (precededByColon && (pos == 0 || id[pos - 1] != ':')) return -1;
    if (pos + 1 >= id.size()) return -1;
    char c1 = id[pos];
    char c2 = id[pos + 1];
    if (c1 < '0' || c1 > '9' || c2 < '0' || c2 > '9') return -1;
    return (c1 - '0') * 10 + (c2 - '0');
}

ZoneOffset* ZoneOffset::of(java::lang::String* offsetId) {
    if (!offsetId) return nullptr;
    std::string id = *offsetId->utf8();
    if (id == "Z") return UTC;
    //parse +h, +hh, +hhmm, +hh:mm, +hhmmss, +hh:mm:ss (same lengths as the JVM)
    int hours, minutes, seconds;
    switch (id.size()) {
        case 2:
            id = id[0] + std::string("0") + id[1];//fall through
        case 3:
            hours = parseNumber(id, 1, false);
            minutes = 0;
            seconds = 0;
            break;
        case 5:
            hours = parseNumber(id, 1, false);
            minutes = parseNumber(id, 3, false);
            seconds = 0;
            break;
        case 6:
            hours = parseNumber(id, 1, false);
            minutes = parseNumber(id, 4, true);
            seconds = 0;
            break;
        case 7:
            hours = parseNumber(id, 1, false);
            minutes = parseNumber(id, 3, false);
            seconds = parseNumber(id, 5, false);
            break;
        case 9:
            hours = parseNumber(id, 1, false);
            minutes = parseNumber(id, 4, true);
            seconds = parseNumber(id, 7, true);
            break;
        default:
            return nullptr;
    }
    if (hours < 0 || minutes < 0 || seconds < 0) return nullptr;
    if (id.empty() || (id[0] != '+' && id[0] != '-')) return nullptr;
    if (id[0] == '-') return ofHoursMinutesSeconds(-hours, -minutes, -seconds);
    return ofHoursMinutesSeconds(hours, minutes, seconds);
}

ZoneOffset* ZoneOffset::ofHours(int hours) { return ofHoursMinutesSeconds(hours, 0, 0); }
ZoneOffset* ZoneOffset::ofHoursMinutes(int hours, int minutes) { return ofHoursMinutesSeconds(hours, minutes, 0); }

ZoneOffset* ZoneOffset::ofHoursMinutesSeconds(int hours, int minutes, int seconds) {
    return ofTotalSeconds(hours * 3600 + minutes * 60 + seconds);
}

ZoneOffset* ZoneOffset::ofTotalSeconds(int totalSeconds) {
    if (totalSeconds < -18 * 3600 || totalSeconds > 18 * 3600) return nullptr;
    return new ZoneOffset(totalSeconds);
}

int ZoneOffset::getTotalSeconds() { return totalSeconds_; }
ZoneOffset* ZoneOffset::getOffset(long epochSecond) { return this; }

//offsets compare in descending order, like the JVM
int ZoneOffset::compareTo(ZoneOffset* other) { return other->totalSeconds_ - totalSeconds_; }

bool ZoneOffset::equals(java::lang::Object* o) {
    ZoneOffset* other = dynamic_cast<ZoneOffset*>(o);
    return other != nullptr && totalSeconds_ == other->totalSeconds_;
}

int ZoneOffset::hashCode() { return totalSeconds_; }
java::lang::String* ZoneOffset::toString() { return getId(); }

}//namespace time
}//namespace java
