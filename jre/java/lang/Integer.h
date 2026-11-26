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

    explicit Integer(int v);
    explicit Integer(String* s);
    int intValue() override;
    long longValue() override;
    float floatValue() override;
    double doubleValue() override;
    short shortValue() override;
    char byteValue() override;
    String* toString() override;
    bool equals(Object* o) override;
    int hashCode() override;
    int compareTo(Integer* other) override;
    static Integer* valueOf(int v);
    static Integer* valueOf(String* s);
    static int parseInt(String* s);
    static int parseInt(String* s, int radix);
    static int parseUnsignedInt(String* s);
    static int parseUnsignedInt(String* s, int radix);
    static String* toString(int v);
    static String* toHexString(int v);
    static String* toOctalString(int v);
    static String* toBinaryString(int v);
    static String* toUnsignedString(int v);
    static int compare(int a, int b);
    static int signum(int v);
    static int bitCount(int v);
    static int numberOfLeadingZeros(int v);
    static int numberOfTrailingZeros(int v);
    static int reverse(int v);
    static int rotateLeft(int v, int distance);
    static int rotateRight(int v, int distance);
    static int max(int a, int b);
    static int min(int a, int b);
    static int sum(int a, int b);
    static int hashCode(int v);
};

}//namespace lang
}//namespace java
