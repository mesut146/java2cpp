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

    explicit Double(double v);
    explicit Double(String* s);
    double doubleValue() override;
    float floatValue() override;
    int intValue() override;
    long longValue() override;
    short shortValue() override;
    char byteValue() override;
    String* toString() override;
    bool equals(Object* o) override;
    int hashCode() override;
    int compareTo(Double* other) override;
    static Double* valueOf(double v);
    static Double* valueOf(String* s);
    static double parseDouble(String* s);
    static String* toString(double v);
    static bool isNaN(double v);
    static bool isInfinite(double v);
    static bool isFinite(double v);
    static int compare(double a, double b);
    static double max(double a, double b);
    static double min(double a, double b);
    static double sum(double a, double b);
    static int hashCode(double v);
    static long long doubleToLongBits(double v);
    static long long doubleToRawLongBits(double v);
    static double longBitsToDouble(long long bits);
};

}//namespace lang
}//namespace java
