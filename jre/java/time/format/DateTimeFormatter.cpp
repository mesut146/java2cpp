//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/time/format/DateTimeFormatter.h"
#include "jre/java/time/CivilDate.h"
#include "jre/java/time/DayOfWeek.h"
#include "jre/java/time/Instant.h"
#include "jre/java/time/LocalDate.h"
#include "jre/java/time/LocalDateTime.h"
#include "jre/java/time/LocalTime.h"
#include "jre/java/time/Month.h"
#include "jre/java/time/ZoneId.h"
#include "jre/java/time/ZoneOffset.h"
#include "jre/java/time/ZonedDateTime.h"
#include "jre/java/lang/String.h"
#include <cctype>

//definitions for the classes declared in jre/java/time/format/DateTimeFormatter.h;
//compiled into the j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace time{
namespace format{

DateTimeFormatter* DateTimeFormatter::ISO_LOCAL_DATE = new DateTimeFormatter(KIND_ISO_LOCAL_DATE, "");
DateTimeFormatter* DateTimeFormatter::ISO_LOCAL_TIME = new DateTimeFormatter(KIND_ISO_LOCAL_TIME, "");
DateTimeFormatter* DateTimeFormatter::ISO_LOCAL_DATE_TIME = new DateTimeFormatter(KIND_ISO_LOCAL_DATE_TIME, "");
DateTimeFormatter* DateTimeFormatter::ISO_DATE = new DateTimeFormatter(KIND_ISO_DATE, "");
DateTimeFormatter* DateTimeFormatter::ISO_TIME = new DateTimeFormatter(KIND_ISO_TIME, "");
DateTimeFormatter* DateTimeFormatter::ISO_OFFSET_TIME = new DateTimeFormatter(KIND_ISO_OFFSET_TIME, "");
DateTimeFormatter* DateTimeFormatter::ISO_OFFSET_DATE_TIME = new DateTimeFormatter(KIND_ISO_OFFSET_DATE_TIME, "");
DateTimeFormatter* DateTimeFormatter::ISO_ZONED_DATE_TIME = new DateTimeFormatter(KIND_ISO_ZONED_DATE_TIME, "");
DateTimeFormatter* DateTimeFormatter::ISO_INSTANT = new DateTimeFormatter(KIND_ISO_INSTANT, "");

DateTimeFormatter::DateTimeFormatter(int kind, std::string pattern) : kind_(kind), pattern_(std::move(pattern)) {}

DateTimeFormatter* DateTimeFormatter::ofPattern(java::lang::String* pattern) {
    return new DateTimeFormatter(KIND_PATTERN, pattern ? *pattern->utf8() : std::string());
}

namespace {

using detail::pad;
using detail::pad2;
using detail::yearText;

//the fields a pattern can print, extracted from any supported temporal
struct Fields {
    int year = 0, month = 0, day = 0, dayOfYear = 0, dow = 0;
    int hour = 0, minute = 0, second = 0, nano = 0;
    bool hasDate = false, hasTime = false;
    bool hasOffset = false, hasZone = false;
    std::string offsetId, zoneId;
};

std::string utf8(java::lang::String* s) { return s ? *s->utf8() : std::string(); }

Fields fieldsOf(java::lang::Object* t) {
    Fields f;
    if (auto* z = dynamic_cast<ZonedDateTime*>(t)) {
        LocalDateTime* dt = z->toLocalDateTime();
        LocalDate* d = dt->toLocalDate();
        LocalTime* tm = dt->toLocalTime();
        f.year = d->getYear(); f.month = d->getMonthValue(); f.day = d->getDayOfMonth();
        f.dayOfYear = d->getDayOfYear(); f.dow = d->getDayOfWeek()->getValue();
        f.hour = tm->getHour(); f.minute = tm->getMinute(); f.second = tm->getSecond(); f.nano = tm->getNano();
        f.hasDate = f.hasTime = true;
        f.hasOffset = true;
        f.offsetId = utf8(z->getOffset()->getId());
        f.hasZone = true;
        f.zoneId = utf8(z->getZone()->getId());
    }
    else if (auto* dt = dynamic_cast<LocalDateTime*>(t)) {
        Fields dz = fieldsOf(dt->toLocalDate());
        Fields tz = fieldsOf(dt->toLocalTime());
        f = dz;
        f.hour = tz.hour; f.minute = tz.minute; f.second = tz.second; f.nano = tz.nano;
        f.hasDate = f.hasTime = true;
    }
    else if (auto* d = dynamic_cast<LocalDate*>(t)) {
        f.year = d->getYear(); f.month = d->getMonthValue(); f.day = d->getDayOfMonth();
        f.dayOfYear = d->getDayOfYear(); f.dow = d->getDayOfWeek()->getValue();
        f.hasDate = true;
    }
    else if (auto* tm = dynamic_cast<LocalTime*>(t)) {
        f.hour = tm->getHour(); f.minute = tm->getMinute(); f.second = tm->getSecond(); f.nano = tm->getNano();
        f.hasTime = true;
    }
    else if (auto* in = dynamic_cast<Instant*>(t)) {
        long days = detail::floorDivL(in->getEpochSecond(), 86400);
        long sod = detail::floorModL(in->getEpochSecond(), 86400);
        detail::Civil c = detail::civilFromDays(days);
        f.year = c.year; f.month = c.month; f.day = c.day;
        f.dayOfYear = 0;
        for (int m = 1; m < c.month; m++) f.dayOfYear += detail::daysInMonth(c.year, m);
        f.dayOfYear += c.day;
        f.dow = (int) detail::floorModL(days + 3, 7) + 1;
        f.hour = (int) (sod / 3600); f.minute = (int) ((sod % 3600) / 60); f.second = (int) (sod % 60);
        f.nano = in->getNano();
        f.hasDate = f.hasTime = true;
        f.hasOffset = true;
        f.offsetId = "Z";
    }
    return f;
}

std::string num(long v) { return std::to_string(v); }

std::string offsetNoColon(const std::string& id) {
    if (id == "Z") return id;
    std::string out;
    for (char c : id) if (c != ':') out += c;
    return out;
}

//one pattern letter run: letter + repeat count -> text
std::string fieldText(char c, int count, const Fields& f) {
    switch (c) {
        case 'y': case 'u': {
            if (count == 2) {
                long v = f.year % 100;
                if (v < 0) v += 100;
                return pad2(v);
            }
            if (f.year >= 0 && f.year < detail::pow10(count)) return pad(f.year, count);
            return yearText(f.year);
        }
        case 'M': {
            if (count >= 3) {
                static const char* FULL[] = {"January", "February", "March", "April", "May", "June",
                                             "July", "August", "September", "October", "November", "December"};
                std::string name = FULL[f.month - 1];
                return count >= 4 ? name : name.substr(0, 3);
            }
            return count == 1 ? num(f.month) : pad(f.month, count);
        }
        case 'd':
            return count == 1 ? num(f.day) : pad(f.day, count);
        case 'D':
            return count == 1 ? num(f.dayOfYear) : pad(f.dayOfYear, count);
        case 'E': {
            static const char* FULL[] = {"Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"};
            std::string name = FULL[f.dow - 1];
            return count >= 4 ? name : name.substr(0, 3);
        }
        case 'H':
            return count == 1 ? num(f.hour) : pad(f.hour, count);
        case 'h': {
            int hv = f.hour % 12;
            if (hv == 0) hv = 12;
            return count == 1 ? num(hv) : pad(hv, count);
        }
        case 'm':
            return count == 1 ? num(f.minute) : pad(f.minute, count);
        case 's':
            return count == 1 ? num(f.second) : pad(f.second, count);
        case 'S': {
            int digits = count > 9 ? 9 : count;
            long v = f.nano / detail::pow10(9 - digits);
            return pad(v, digits);
        }
        case 'a':
            return f.hour < 12 ? "AM" : "PM";
        case 'z':
            return f.hasZone ? f.zoneId : std::string();
        case 'Z':
            if (!f.hasOffset) return std::string();
            return count < 4 ? offsetNoColon(f.offsetId) : f.offsetId;
        case 'X': {
            if (!f.hasOffset) return std::string();
            if (f.offsetId == "Z") return "Z";
            if (count == 1) return f.offsetId.substr(0, 3);
            if (count == 2) return offsetNoColon(f.offsetId);
            return f.offsetId;
        }
        default:
            return std::string(count, c);
    }
}

std::string renderPattern(const std::string& pat, const Fields& f) {
    std::string out;
    for (size_t i = 0; i < pat.size();) {
        char c = pat[i];
        if (c == '\'') {
            if (i + 1 < pat.size() && pat[i + 1] == '\'') {
                out += '\'';
                i += 2;
                continue;
            }
            size_t j = pat.find('\'', i + 1);
            if (j == std::string::npos) {
                out += pat.substr(i + 1);
                break;
            }
            out += pat.substr(i + 1, j - i - 1);
            i = j + 1;
            continue;
        }
        if (std::isalpha((unsigned char) c)) {
            size_t j = i;
            while (j < pat.size() && pat[j] == c) j++;
            out += fieldText(c, (int) (j - i), f);
            i = j;
            continue;
        }
        out += c;
        i++;
    }
    return out;
}

}//namespace

java::lang::String* DateTimeFormatter::format(java::lang::Object* temporal) {
    if (!temporal) return java::lang::Object::j2cppStringFromUtf8("null");
    if (kind_ == KIND_PATTERN) {
        return java::lang::Object::j2cppStringFromUtf8(renderPattern(pattern_, fieldsOf(temporal)));
    }
    if (auto* in = dynamic_cast<Instant*>(temporal)) {
        //ISO_INSTANT; any other ISO constant falls back to the instant text
        return in->toString();
    }
    if (auto* z = dynamic_cast<ZonedDateTime*>(temporal)) {
        std::string date = utf8(z->toLocalDate()->toString());
        std::string time = utf8(z->toLocalTime()->toString());
        std::string ldt = utf8(z->toLocalDateTime()->toString());
        std::string off = utf8(z->getOffset()->toString());
        switch (kind_) {
            case KIND_ISO_LOCAL_DATE: return java::lang::Object::j2cppStringFromUtf8(date);
            case KIND_ISO_LOCAL_TIME: return java::lang::Object::j2cppStringFromUtf8(time);
            case KIND_ISO_LOCAL_DATE_TIME: return java::lang::Object::j2cppStringFromUtf8(ldt);
            case KIND_ISO_DATE: {
                std::string s = date + off;
                if (z->getOffset() != z->getZone()) s += "[" + utf8(z->getZone()->toString()) + "]";
                return java::lang::Object::j2cppStringFromUtf8(s);
            }
            case KIND_ISO_TIME: return java::lang::Object::j2cppStringFromUtf8(time + off);
            case KIND_ISO_OFFSET_TIME: return java::lang::Object::j2cppStringFromUtf8(time + off);
            case KIND_ISO_OFFSET_DATE_TIME: return java::lang::Object::j2cppStringFromUtf8(ldt + off);
            default: return z->toString();//ISO_ZONED_DATE_TIME and anything else
        }
    }
    if (auto* dt = dynamic_cast<LocalDateTime*>(temporal)) {
        std::string date = utf8(dt->toLocalDate()->toString());
        std::string time = utf8(dt->toLocalTime()->toString());
        switch (kind_) {
            case KIND_ISO_LOCAL_DATE: return java::lang::Object::j2cppStringFromUtf8(date);
            case KIND_ISO_LOCAL_TIME: return java::lang::Object::j2cppStringFromUtf8(time);
            default: return dt->toString();
        }
    }
    if (auto* d = dynamic_cast<LocalDate*>(temporal)) {
        return d->toString();
    }
    if (auto* t = dynamic_cast<LocalTime*>(temporal)) {
        return t->toString();
    }
    return temporal->toString();
}

java::lang::String* DateTimeFormatter::toString() {
    if (kind_ != KIND_PATTERN) return java::lang::Object::j2cppStringFromUtf8("ISO DateTimeFormatter");
    return java::lang::Object::j2cppStringFromUtf8(pattern_);
}

}//namespace format
}//namespace time
}//namespace java
