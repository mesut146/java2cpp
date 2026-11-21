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

    explicit Short(short v) : value_(v) {}
    explicit Short(String* s) : value_(parseShort(s)) {}

    short shortValue() override { return value_; }
    int intValue() override { return static_cast<int>(value_); }
    long longValue() override { return static_cast<long>(value_); }
    float floatValue() override { return static_cast<float>(value_); }
    double doubleValue() override { return static_cast<double>(value_); }
    char byteValue() override { return static_cast<char>(value_); }

    String* toString() override {
        return new String(new std::string(std::to_string(static_cast<int>(value_))));
    }
    bool equals(Object* o) override {
        Short* other = dynamic_cast<Short*>(o);
        return other && other->value_ == value_;
    }
    int hashCode() override { return static_cast<int>(value_); }
    int compareTo(Short* other) override { return compare(value_, other ? other->value_ : 0); }

    static Short* valueOf(short v) { return new Short(v); }
    static Short* valueOf(String* s) { return new Short(parseShort(s)); }
    static short parseShort(String* s) { return parseShort(s, 10); }
    static short parseShort(String* s, int radix) {
        if (!s) return 0;
        std::string text = *s->utf8();
        return static_cast<short>(std::strtol(text.c_str(), nullptr, radix));
    }
    static String* toString(short v) {
        return new String(new std::string(std::to_string(static_cast<int>(v))));
    }
    static int compare(short a, short b) { return a < b ? -1 : (a == b ? 0 : 1); }
    static short reverseBytes(short v) {
        unsigned short n = static_cast<unsigned short>(v);
        return static_cast<short>((n >> 8) | (n << 8));
    }
    static int hashCode(short v) { return static_cast<int>(v); }
};

}//namespace lang
}//namespace java
