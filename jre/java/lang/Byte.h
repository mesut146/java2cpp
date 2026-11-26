#pragma once

#include <cstdlib>
#include <string>
#include "jre/java/lang/Number.h"
#include "jre/java/lang/Comparable.h"
#include "jre/java/lang/String.h"

namespace java{
namespace lang{

class Byte : public Number, public Comparable<Byte*> {
    char value_;
    public:

    static constexpr char MAX_VALUE = 127;
    static constexpr char MIN_VALUE = -128;
    static constexpr int SIZE = 8;
    static constexpr int BYTES = 1;

    explicit Byte(char v);
    explicit Byte(String* s);
    char byteValue() override;
    int intValue() override;
    long longValue() override;
    float floatValue() override;
    double doubleValue() override;
    short shortValue() override;
    String* toString() override;
    bool equals(Object* o) override;
    int hashCode() override;
    int compareTo(Byte* other) override;
    static Byte* valueOf(char v);
    static Byte* valueOf(String* s);
    static char parseByte(String* s);
    static char parseByte(String* s, int radix);
    static String* toString(char v);
    static int compare(char a, char b);
    static int toUnsignedInt(char v);
    static long toUnsignedLong(char v);
    static int hashCode(char v);
};

}//namespace lang
}//namespace java
