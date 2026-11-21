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

class Float : public Number, public Comparable<Float*> {
    float value_;
public:
    static constexpr float MAX_VALUE = 3.402823466e+38F;
    static constexpr float MIN_VALUE = 1.4e-45F;
    static constexpr float POSITIVE_INFINITY = __builtin_inff();
    static constexpr float NEGATIVE_INFINITY = -__builtin_inff();
    static constexpr float NaN = __builtin_nanf("");
    static constexpr int SIZE = 32;
    static constexpr int BYTES = 4;

    explicit Float(float v) : value_(v) {}
    explicit Float(String* s) : value_(parseFloat(s)) {}

    float floatValue() override { return value_; }
    double doubleValue() override { return static_cast<double>(value_); }
    int intValue() override { return static_cast<int>(value_); }
    long longValue() override { return static_cast<long>(value_); }
    short shortValue() override { return static_cast<short>(value_); }
    char byteValue() override { return static_cast<char>(value_); }

    String* toString() override { return String::valueOf(value_); }
    bool equals(Object* o) override {
        Float* other = dynamic_cast<Float*>(o);
        return other && other->value_ == value_;
    }
    int hashCode() override {
        uint32_t bits;
        std::memcpy(&bits, &value_, sizeof(bits));
        return static_cast<int>(bits);
    }
    int compareTo(Float* other) override { return compare(value_, other ? other->value_ : 0.0f); }

    static Float* valueOf(float v) { return new Float(v); }
    static Float* valueOf(String* s) { return new Float(parseFloat(s)); }
    static float parseFloat(String* s) {
        if (!s) return 0.0f;
        return static_cast<float>(std::strtod(s->utf8()->c_str(), nullptr));
    }
    static String* toString(float v) { return String::valueOf(v); }
    static bool isNaN(float v) { return std::isnan(v); }
    static bool isInfinite(float v) { return std::isinf(v); }
    static bool isFinite(float v) { return std::isfinite(v); }
    static int compare(float a, float b) {
        if (a < b) return -1;
        if (a > b) return 1;
        int32_t ab, bb;
        std::memcpy(&ab, &a, sizeof(ab));
        std::memcpy(&bb, &b, sizeof(bb));
        return ab == bb ? 0 : (ab < bb ? -1 : 1);
    }
    static float max(float a, float b) { return std::isnan(a) ? a : (a >= b ? a : b); }
    static float min(float a, float b) { return std::isnan(a) ? a : (a <= b ? a : b); }
    static float sum(float a, float b) { return a + b; }
    static int hashCode(float v) {
        uint32_t bits;
        std::memcpy(&bits, &v, sizeof(bits));
        return static_cast<int>(bits);
    }
    static int floatToIntBits(float v) {
        int bits;
        std::memcpy(&bits, &v, sizeof(bits));
        return bits;
    }
    static int floatToRawIntBits(float v) { return floatToIntBits(v); }
    static float intBitsToFloat(int bits) {
        float v;
        std::memcpy(&v, &bits, sizeof(v));
        return v;
    }
};

}//namespace lang
}//namespace java
