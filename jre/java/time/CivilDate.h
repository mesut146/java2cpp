#pragma once

#include <cstdio>
#include <string>

//Shared calendar math for the java.time runtime classes: Hinnant's
//civil-date algorithms, the JVM's floorDiv/floorMod, and the exact
//zero-padding rules used by java.time's toString() implementations.
//Header-only (all inline), so no .cpp is shipped for this file.

namespace java{
namespace time{
namespace detail{

inline long floorDivL(long a, long b) {
    long q = a / b;
    if ((a % b != 0) && ((a < 0) != (b < 0))) q--;
    return q;
}

inline long floorModL(long a, long b) {
    long r = a % b;
    if (r != 0 && ((r < 0) != (b < 0))) r += b;
    return r;
}

struct Civil {
    int year;
    int month;
    int day;
};

//days since 1970-01-01 from a proleptic Gregorian civil date
inline long daysFromCivil(long y, int m, int d) {
    y -= m <= 2;
    long era = (y >= 0 ? y : y - 399) / 400;
    long yoe = y - era * 400;//[0, 399]
    long doy = (153L * (m + (m > 2 ? -3 : 9)) + 2) / 5 + d - 1;//[0, 365]
    long doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;//[0, 146096]
    return era * 146097 + doe - 719468;
}

//proleptic Gregorian civil date from days since 1970-01-01
inline Civil civilFromDays(long z) {
    z += 719468;
    long era = (z >= 0 ? z : z - 146096) / 146097;
    long doe = z - era * 146097;//[0, 146096]
    long yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365;//[0, 399]
    long y = yoe + era * 400;
    long doy = doe - (365 * yoe + yoe / 4 - yoe / 100);//[0, 365]
    long mp = (5 * doy + 2) / 153;//[0, 11]
    long d = doy - (153 * mp + 2) / 5 + 1;//[1, 31]
    long m = mp + (mp < 10 ? 3 : -9);//[1, 12]
    Civil c;
    c.year = (int) (y + (m <= 2 ? 1 : 0));
    c.month = (int) m;
    c.day = (int) d;
    return c;
}

inline bool isLeapYear(long year) {
    return (year & 3) == 0 && (year % 100 != 0 || year % 400 == 0);
}

inline int daysInMonth(long year, int month) {
    switch (month) {
        case 2: return isLeapYear(year) ? 29 : 28;
        case 4: case 6: case 9: case 11: return 30;
        default: return 31;
    }
}

//JVM year text (LocalDate.toString and ISO EXCEEDS_PAD,4): zero-padded to four
//digits inside [0, 9999], '-' plus four digits inside [-9999, -1], '+' prefix
//above 9999, plain signed value below -9999.
inline std::string yearText(long year) {
    char buf[32];
    if (year >= 0 && year <= 9999) {
        std::snprintf(buf, sizeof(buf), "%04ld", year);
    }
    else if (year < 0 && year >= -9999) {
        std::snprintf(buf, sizeof(buf), "-%04ld", -year);
    }
    else if (year > 9999) {
        std::snprintf(buf, sizeof(buf), "+%ld", year);
    }
    else {
        std::snprintf(buf, sizeof(buf), "%ld", year);
    }
    return std::string(buf);
}

inline std::string pad(long v, int width) {
    char buf[32];
    std::snprintf(buf, sizeof(buf), "%0*ld", width, v);
    return std::string(buf);
}

inline std::string pad2(long v) {
    return pad(v, 2);
}

//nano-of-second as a 3/6/9 digit fraction, like LocalTime.toString
inline std::string fractionText(int nano) {
    if (nano % 1000000 == 0) return pad(nano / 1000000, 3);
    if (nano % 1000 == 0) return pad(nano / 1000, 6);
    return pad(nano, 9);
}

inline long pow10(int n) {
    long v = 1;
    for (int i = 0; i < n; i++) v *= 10;
    return v;
}

}//namespace detail
}//namespace time
}//namespace java
