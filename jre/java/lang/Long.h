#pragma once

#include <cstdint>
#include <cstdlib>
#include <string>
#include "jre/java/lang/Number.h"
#include "jre/java/lang/Comparable.h"
#include "jre/java/lang/String.h"

namespace java{
namespace lang{

class Long : public Number, public Comparable<Long*> {
    long value_;
public:
    static constexpr long MAX_VALUE = 9223372036854775807L;
    static constexpr long MIN_VALUE = -9223372036854775807L - 1;
    static constexpr int SIZE = 64;
    static constexpr int BYTES = 8;

    explicit Long(long v) : value_(v) {}
    explicit Long(String* s) : value_(parseLong(s)) {}

    long longValue() override { return value_; }
    int intValue() override { return static_cast<int>(value_); }
    float floatValue() override { return static_cast<float>(value_); }
    double doubleValue() override { return static_cast<double>(value_); }
    short shortValue() override { return static_cast<short>(value_); }
    char byteValue() override { return static_cast<char>(value_); }

    String* toString() override { return new String(new std::string(std::to_string(value_))); }
    bool equals(Object* o) override {
        Long* other = dynamic_cast<Long*>(o);
        return other && other->value_ == value_;
    }
    int hashCode() override { return static_cast<int>(value_ ^ (value_ >> 32)); }
    int compareTo(Long* other) override { return compare(value_, other ? other->value_ : 0); }

    static Long* valueOf(long v) { return new Long(v); }
    static Long* valueOf(String* s) { return new Long(parseLong(s)); }
    static long parseLong(String* s) { return parseLong(s, 10); }
    static long parseLong(String* s, int radix) {
        if (!s) return 0;
        std::string text = *s->utf8();
        return std::strtol(text.c_str(), nullptr, radix);
    }

    static String* toString(long v) { return new String(new std::string(std::to_string(v))); }
    static String* toHexString(long v) {
        char buf[32];
        std::snprintf(buf, sizeof(buf), "%lx", static_cast<unsigned long>(v));
        return new String(new std::string(buf));
    }
    static String* toBinaryString(long v) {
        std::string out;
        unsigned long n = static_cast<unsigned long>(v);
        if (n == 0) out = "0";
        while (n > 0) {
            out.insert(out.begin(), (n & 1ul) ? '1' : '0');
            n >>= 1;
        }
        return new String(new std::string(out));
    }
    static String* toUnsignedString(long v) {
        return new String(new std::string(std::to_string(static_cast<unsigned long>(v))));
    }

    static int compare(long a, long b) { return a < b ? -1 : (a == b ? 0 : 1); }
    static int signum(long v) { return v < 0 ? -1 : (v == 0 ? 0 : 1); }
    static int bitCount(long v) {
        unsigned long n = static_cast<unsigned long>(v);
        int count = 0;
        while (n) { n &= n - 1; ++count; }
        return count;
    }
    static int numberOfLeadingZeros(long v) {
        unsigned long n = static_cast<unsigned long>(v);
        if (n == 0) return 64;
        int count = 0;
        while (!(n & 0x8000000000000000ull)) { n <<= 1; ++count; }
        return count;
    }
    static int numberOfTrailingZeros(long v) {
        unsigned long n = static_cast<unsigned long>(v);
        if (n == 0) return 64;
        int count = 0;
        while (!(n & 1ull)) { n >>= 1; ++count; }
        return count;
    }
    static long rotateLeft(long v, int distance) {
        unsigned long n = static_cast<unsigned long>(v);
        int d = distance & 63;
        return static_cast<long>((n << d) | (n >> ((64 - d) & 63)));
    }
    static long rotateRight(long v, int distance) {
        unsigned long n = static_cast<unsigned long>(v);
        int d = distance & 63;
        return static_cast<long>((n >> d) | (n << ((64 - d) & 63)));
    }
    static long max(long a, long b) { return a > b ? a : b; }
    static long min(long a, long b) { return a < b ? a : b; }
    static long sum(long a, long b) { return a + b; }
    static int hashCode(long v) { return static_cast<int>(v ^ (v >> 32)); }
};

}//namespace lang
}//namespace java
