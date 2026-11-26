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

    explicit Float(float v);
    explicit Float(String* s);
    float floatValue() override;
    double doubleValue() override;
    int intValue() override;
    long longValue() override;
    short shortValue() override;
    char byteValue() override;
    String* toString() override;
    bool equals(Object* o) override;
    int hashCode() override;
    int compareTo(Float* other) override;
    static Float* valueOf(float v);
    static Float* valueOf(String* s);
    static float parseFloat(String* s);
    static String* toString(float v);
    static bool isNaN(float v);
    static bool isInfinite(float v);
    static bool isFinite(float v);
    static int compare(float a, float b);
    static float max(float a, float b);
    static float min(float a, float b);
    static float sum(float a, float b);
    static int hashCode(float v);
    static int floatToIntBits(float v);
    static int floatToRawIntBits(float v);
    static float intBitsToFloat(int bits);
};

}//namespace lang
}//namespace java
