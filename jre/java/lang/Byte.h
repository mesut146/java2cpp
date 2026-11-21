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

    explicit Byte(char v) : value_(v) {}
    explicit Byte(String* s) : value_(parseByte(s)) {}

    char byteValue() override { return value_; }
    int intValue() override { return static_cast<int>(value_); }
    long longValue() override { return static_cast<long>(value_); }
    float floatValue() override { return static_cast<float>(value_); }
    double doubleValue() override { return static_cast<double>(value_); }
    short shortValue() override { return static_cast<short>(value_); }

    String* toString() override {
        return new String(new std::string(std::to_string(static_cast<int>(value_))));
    }
    bool equals(Object* o) override {
        Byte* other = dynamic_cast<Byte*>(o);
        return other && other->value_ == value_;
    }
    int hashCode() override { return static_cast<int>(value_); }
    int compareTo(Byte* other) override { return compare(value_, other ? other->value_ : 0); }

    static Byte* valueOf(char v) { return new Byte(v); }
    static Byte* valueOf(String* s) { return new Byte(parseByte(s)); }
    static char parseByte(String* s) { return parseByte(s, 10); }
    static char parseByte(String* s, int radix) {
        if (!s) return 0;
        std::string text = *s->utf8();
        return static_cast<char>(std::strtol(text.c_str(), nullptr, radix));
    }
    static String* toString(char v) {
        return new String(new std::string(std::to_string(static_cast<int>(v))));
    }
    static int compare(char a, char b) { return a < b ? -1 : (a == b ? 0 : 1); }
    static int toUnsignedInt(char v) { return static_cast<unsigned char>(v); }
    static long toUnsignedLong(char v) { return static_cast<unsigned char>(v); }
    static int hashCode(char v) { return static_cast<int>(v); }
};

}//namespace lang
}//namespace java
