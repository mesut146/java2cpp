#pragma once

#include <cmath>
#include <cstdint>
#include <cstdlib>
#include <cstring>
#include <string>
#include "jre/java/lang/Number.h"
#include "jre/java/lang/Comparable.h"
#include "jre/java/lang/String.h"

namespace java{
namespace lang{

class Double : public Number, public Comparable<Double*> {
    double value_;
public:
    static constexpr double MAX_VALUE = 1.7976931348623157e308;
    static constexpr double MIN_VALUE = 4.9e-324;
    static constexpr double POSITIVE_INFINITY = __builtin_inf();
    static constexpr double NEGATIVE_INFINITY = -__builtin_inf();
    static constexpr double NaN = __builtin_nan("");
    static constexpr int SIZE = 64;
    static constexpr int BYTES = 8;

    explicit Double(double v) : value_(v) {}
    explicit Double(String* s) : value_(parseDouble(s)) {}

    double doubleValue() override { return value_; }
    float floatValue() override { return static_cast<float>(value_); }
    int intValue() override { return static_cast<int>(value_); }
    long longValue() override { return static_cast<long>(value_); }
    short shortValue() override { return static_cast<short>(value_); }
    char byteValue() override { return static_cast<char>(value_); }

    String* toString() override { return String::valueOf(value_); }
    bool equals(Object* o) override {
        Double* other = dynamic_cast<Double*>(o);
        return other && other->value_ == value_;
    }
    int hashCode() override {
        uint64_t bits;
        std::memcpy(&bits, &value_, sizeof(bits));
        return static_cast<int>(bits ^ (bits >> 32));
    }
    int compareTo(Double* other) override { return compare(value_, other ? other->value_ : 0.0); }

    static Double* valueOf(double v) { return new Double(v); }
    static Double* valueOf(String* s) { return new Double(parseDouble(s)); }
    static double parseDouble(String* s) {
        if (!s) return 0.0;
        return std::strtod(s->utf8()->c_str(), nullptr);
    }
    static String* toString(double v) { return String::valueOf(v); }
    static bool isNaN(double v) { return std::isnan(v); }
    static bool isInfinite(double v) { return std::isinf(v); }
    static bool isFinite(double v) { return std::isfinite(v); }
    static int compare(double a, double b) {
        if (a < b) return -1;
        if (a > b) return 1;
        int64_t ab, bb;
        std::memcpy(&ab, &a, sizeof(ab));
        std::memcpy(&bb, &b, sizeof(bb));
        return ab == bb ? 0 : (ab < bb ? -1 : 1);
    }
    static double max(double a, double b) { return std::isnan(a) ? a : (a >= b ? a : b); }
    static double min(double a, double b) { return std::isnan(a) ? a : (a <= b ? a : b); }
    static double sum(double a, double b) { return a + b; }
    static int hashCode(double v) {
        uint64_t bits;
        std::memcpy(&bits, &v, sizeof(bits));
        return static_cast<int>(bits ^ (bits >> 32));
    }
    static long long doubleToLongBits(double v) {
        long long bits;
        std::memcpy(&bits, &v, sizeof(bits));
        return bits;
    }
    static long long doubleToRawLongBits(double v) { return doubleToLongBits(v); }
    static double longBitsToDouble(long long bits) {
        double v;
        std::memcpy(&v, &bits, sizeof(v));
        return v;
    }
};

}//namespace lang
}//namespace java
