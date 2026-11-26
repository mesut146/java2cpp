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

    explicit Long(long v);
    explicit Long(String* s);
    long longValue() override;
    int intValue() override;
    float floatValue() override;
    double doubleValue() override;
    short shortValue() override;
    char byteValue() override;
    String* toString() override;
    bool equals(Object* o) override;
    int hashCode() override;
    int compareTo(Long* other) override;
    static Long* valueOf(long v);
    static Long* valueOf(String* s);
    static long parseLong(String* s);
    static long parseLong(String* s, int radix);
    static String* toString(long v);
    static String* toHexString(long v);
    static String* toBinaryString(long v);
    static String* toUnsignedString(long v);
    static int compare(long a, long b);
    static int signum(long v);
    static int bitCount(long v);
    static int numberOfLeadingZeros(long v);
    static int numberOfTrailingZeros(long v);
    static long rotateLeft(long v, int distance);
    static long rotateRight(long v, int distance);
    static long max(long a, long b);
    static long min(long a, long b);
    static long sum(long a, long b);
    static int hashCode(long v);
};

}//namespace lang
}//namespace java
