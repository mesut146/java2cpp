#pragma once

#include <cstdint>
#include <cstdlib>
#include <string>
#include <vector>
#include "jre/java/lang/Number.h"
#include "jre/java/lang/Comparable.h"
#include "jre/java/lang/String.h"

namespace java{
namespace lang{

class Integer : public Number, public Comparable<Integer*> {
    int value_;
public:
    static constexpr int MAX_VALUE = 2147483647;
    static constexpr int MIN_VALUE = -2147483647 - 1;
    static constexpr int SIZE = 32;
    static constexpr int BYTES = 4;

    explicit Integer(int v) : value_(v) {}
    explicit Integer(String* s) : value_(parseInt(s)) {}

    int intValue() override { return value_; }
    long longValue() override { return value_; }
    float floatValue() override { return static_cast<float>(value_); }
    double doubleValue() override { return static_cast<double>(value_); }
    short shortValue() override { return static_cast<short>(value_); }
    char byteValue() override { return static_cast<char>(value_); }

    String* toString() override { return new String(new std::string(std::to_string(value_))); }
    bool equals(Object* o) override {
        Integer* other = dynamic_cast<Integer*>(o);
        return other && other->value_ == value_;
    }
    int hashCode() override { return value_; }
    int compareTo(Integer* other) override { return compare(value_, other ? other->value_ : 0); }

    static Integer* valueOf(int v) { return new Integer(v); }
    static Integer* valueOf(String* s) { return new Integer(parseInt(s)); }
    static int parseInt(String* s) { return parseInt(s, 10); }
    static int parseInt(String* s, int radix) {
        if (!s) return 0;
        std::string text = *s->utf8();
        return static_cast<int>(std::strtol(text.c_str(), nullptr, radix));
    }
    static int parseUnsignedInt(String* s) { return parseInt(s); }
    static int parseUnsignedInt(String* s, int radix) { return parseInt(s, radix); }

    static String* toString(int v) { return new String(new std::string(std::to_string(v))); }
    static String* toHexString(int v) {
        char buf[32];
        std::snprintf(buf, sizeof(buf), "%x", static_cast<unsigned int>(v));
        return new String(new std::string(buf));
    }
    static String* toOctalString(int v) {
        char buf[32];
        std::snprintf(buf, sizeof(buf), "%o", static_cast<unsigned int>(v));
        return new String(new std::string(buf));
    }
    static String* toBinaryString(int v) {
        //Java prints the shortest unsigned representation (no leading zeroes)
        std::string out;
        unsigned int n = static_cast<unsigned int>(v);
        if (n == 0) out = "0";
        while (n > 0) {
            out.insert(out.begin(), (n & 1u) ? '1' : '0');
            n >>= 1;
        }
        return new String(new std::string(out));
    }
    static String* toUnsignedString(int v) {
        return new String(new std::string(std::to_string(static_cast<unsigned int>(v))));
    }

    static int compare(int a, int b) { return a < b ? -1 : (a == b ? 0 : 1); }
    static int signum(int v) { return v < 0 ? -1 : (v == 0 ? 0 : 1); }
    static int bitCount(int v) {
        unsigned int n = static_cast<unsigned int>(v);
        int count = 0;
        while (n) { n &= n - 1; ++count; }
        return count;
    }
    static int numberOfLeadingZeros(int v) {
        unsigned int n = static_cast<unsigned int>(v);
        if (n == 0) return 32;
        int count = 0;
        while (!(n & 0x80000000u)) { n <<= 1; ++count; }
        return count;
    }
    static int numberOfTrailingZeros(int v) {
        unsigned int n = static_cast<unsigned int>(v);
        if (n == 0) return 32;
        int count = 0;
        while (!(n & 1u)) { n >>= 1; ++count; }
        return count;
    }
    static int reverse(int v) {
        unsigned int n = static_cast<unsigned int>(v);
        unsigned int out = 0;
        for (int i = 0; i < 32; ++i) {
            out = (out << 1) | (n & 1u);
            n >>= 1;
        }
        return static_cast<int>(out);
    }
    static int rotateLeft(int v, int distance) {
        unsigned int n = static_cast<unsigned int>(v);
        int d = distance & 31;
        return static_cast<int>((n << d) | (n >> ((32 - d) & 31)));
    }
    static int rotateRight(int v, int distance) {
        unsigned int n = static_cast<unsigned int>(v);
        int d = distance & 31;
        return static_cast<int>((n >> d) | (n << ((32 - d) & 31)));
    }
    static int max(int a, int b) { return a > b ? a : b; }
    static int min(int a, int b) { return a < b ? a : b; }
    static int sum(int a, int b) { return a + b; }
    static int hashCode(int v) { return v; }
};

}//namespace lang
}//namespace java
