#pragma once

#include <cstdlib>
#include <string>
#include "jre/java/lang/Number.h"
#include "jre/java/lang/Comparable.h"
#include "jre/java/lang/String.h"

namespace java{
namespace lang{

class Short : public Number, public Comparable<Short*> {
    short value_;
    public:

    static constexpr short MAX_VALUE = 32767;
    static constexpr short MIN_VALUE = -32768;
    static constexpr int SIZE = 16;
    static constexpr int BYTES = 2;

    explicit Short(short v);
    explicit Short(String* s);
    short shortValue() override;
    int intValue() override;
    long longValue() override;
    float floatValue() override;
    double doubleValue() override;
    char byteValue() override;
    String* toString() override;
    bool equals(Object* o) override;
    int hashCode() override;
    int compareTo(Short* other) override;
    static Short* valueOf(short v);
    static Short* valueOf(String* s);
    static short parseShort(String* s);
    static short parseShort(String* s, int radix);
    static String* toString(short v);
    static int compare(short a, short b);
    static short reverseBytes(short v);
    static int hashCode(short v);
};

}//namespace lang
}//namespace java
