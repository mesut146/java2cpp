#pragma once

#include <cwctype>
#include <string>
#include "jre/java/lang/Object.h"
#include "jre/java/lang/Comparable.h"
#include "jre/java/lang/String.h"

namespace java{
namespace lang{

class Character : public virtual Object, public Comparable<Character*> {
    wchar_t value_;
public:
    static wchar_t MAX_VALUE;
    static wchar_t MIN_VALUE;
    static constexpr int SIZE = 16;
    static constexpr int BYTES = 2;

    explicit Character(wchar_t v) : value_(v) {}
    wchar_t charValue() { return value_; }
    bool equals(Object* o) override {
        Character* other = dynamic_cast<Character*>(o);
        return other && other->value_ == value_;
    }
    int hashCode() override { return static_cast<int>(value_); }
    int compareTo(Character* other) override { return compare(value_, other ? other->value_ : 0); }
    String* toString() override { return String::valueOf(value_); }

    static Character* valueOf(wchar_t v) { return new Character(v); }
    static String* toString(wchar_t v) { return String::valueOf(v); }
    static int compare(wchar_t a, wchar_t b) { return a < b ? -1 : (a == b ? 0 : 1); }
    static int hashCode(wchar_t v) { return static_cast<int>(v); }

    static bool isDigit(wchar_t c) { return c >= u'0' && c <= u'9'; }
    static bool isLetter(wchar_t c) {
        return (c >= u'a' && c <= u'z') || (c >= u'A' && c <= u'Z') || c > 127;
    }
    static bool isLetterOrDigit(wchar_t c) { return isLetter(c) || isDigit(c); }
    static bool isAlphabetic(wchar_t c) { return isLetter(c); }
    static bool isUpperCase(wchar_t c) { return c >= u'A' && c <= u'Z'; }
    static bool isLowerCase(wchar_t c) { return c >= u'a' && c <= u'z'; }
    static bool isWhitespace(wchar_t c) {
        return c == u' ' || c == u'\t' || c == u'\n' || c == u'\r' || c == u'\f' || c == u'\v';
    }
    static bool isSpaceChar(wchar_t c) { return isWhitespace(c); }
    static wchar_t toUpperCase(wchar_t c) {
        return (c >= u'a' && c <= u'z') ? static_cast<wchar_t>(c - 32) : c;
    }
    static wchar_t toLowerCase(wchar_t c) {
        return (c >= u'A' && c <= u'Z') ? static_cast<wchar_t>(c + 32) : c;
    }
    static int digit(wchar_t c, int radix) {
        int v;
        if (c >= u'0' && c <= u'9') v = c - u'0';
        else if (c >= u'a' && c <= u'z') v = c - u'a' + 10;
        else if (c >= u'A' && c <= u'Z') v = c - u'A' + 10;
        else return -1;
        return v < radix ? v : -1;
    }
    static int getNumericValue(wchar_t c) {
        int v = digit(c, 36);
        return v >= 0 ? v : -1;
    }
};

inline wchar_t Character::MAX_VALUE = 65535;
inline wchar_t Character::MIN_VALUE = 0;

}//namespace lang
}//namespace java
