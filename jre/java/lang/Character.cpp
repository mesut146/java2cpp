//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/lang/Character.h"

//definitions for the classes declared in jre/java/lang/Character.h; compiled into the
//j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace lang{
java::lang::Character::Character(wchar_t v) : value_(v) {}
wchar_t java::lang::Character::charValue() { return value_; }
bool java::lang::Character::equals(Object* o)  {
    Character* other = dynamic_cast<Character*>(o);
    return other && other->value_ == value_;
}
int java::lang::Character::hashCode()  { return static_cast<int>(value_); }
int java::lang::Character::compareTo(Character* other)  { return compare(value_, other ? other->value_ : 0); }
String* java::lang::Character::toString()  { return String::valueOf(value_); }
Character* java::lang::Character::valueOf(wchar_t v) { return new Character(v); }
String* java::lang::Character::toString(wchar_t v) { return String::valueOf(v); }
int java::lang::Character::compare(wchar_t a, wchar_t b) { return a < b ? -1 : (a == b ? 0 : 1); }
int java::lang::Character::hashCode(wchar_t v) { return static_cast<int>(v); }
bool java::lang::Character::isDigit(wchar_t c) { return c >= u'0' && c <= u'9'; }
bool java::lang::Character::isLetter(wchar_t c) {
    return (c >= u'a' && c <= u'z') || (c >= u'A' && c <= u'Z') || c > 127;
}
bool java::lang::Character::isLetterOrDigit(wchar_t c) { return isLetter(c) || isDigit(c); }
bool java::lang::Character::isJavaIdentifierStart(int c) {
    return isLetter(static_cast<wchar_t>(c)) || c == '_' || c == '$';
}bool java::lang::Character::isJavaIdentifierPart(int c) {
    return isJavaIdentifierStart(c) || isDigit(static_cast<wchar_t>(c));
}
bool java::lang::Character::isAlphabetic(wchar_t c) { return isLetter(c); }
bool java::lang::Character::isUpperCase(wchar_t c) { return c >= u'A' && c <= u'Z'; }
bool java::lang::Character::isLowerCase(wchar_t c) { return c >= u'a' && c <= u'z'; }
bool java::lang::Character::isWhitespace(wchar_t c) {
    return c == u' ' || c == u'\t' || c == u'\n' || c == u'\r' || c == u'\f' || c == u'\v';
}
bool java::lang::Character::isSpaceChar(wchar_t c) { return isWhitespace(c); }
wchar_t java::lang::Character::toUpperCase(wchar_t c) {
    return (c >= u'a' && c <= u'z') ? static_cast<wchar_t>(c - 32) : c;
}
wchar_t java::lang::Character::toLowerCase(wchar_t c) {
    return (c >= u'A' && c <= u'Z') ? static_cast<wchar_t>(c + 32) : c;
}
int java::lang::Character::digit(wchar_t c, int radix) {
    int v;
    if (c >= u'0' && c <= u'9') v = c - u'0';
    else if (c >= u'a' && c <= u'z') v = c - u'a' + 10;
    else if (c >= u'A' && c <= u'Z') v = c - u'A' + 10;
    else return -1;
    return v < radix ? v : -1;
}
int java::lang::Character::getNumericValue(wchar_t c) {
    int v = digit(c, 36);
    return v >= 0 ? v : -1;
}
wchar_t java::lang::Character::forDigit(int digit, int radix) {
    if (digit < 0 || radix < 2 || radix > 36 || digit >= radix) return u'\0';
    return static_cast<wchar_t>(digit < 10 ? (u'0' + digit) : (u'a' + digit - 10));
}
int java::lang::Character::toCodePoint(wchar_t high, wchar_t low) {
    return ((static_cast<int>(high) - 0xD800) << 10)
            + (static_cast<int>(low) - 0xDC00) + 0x10000;
}
int java::lang::Character::charCount(int codePoint) {
    return (codePoint >= 0x10000) ? 2 : 1;
}
bool java::lang::Character::isISOControl(int c) {
    return (c >= 0 && c <= 0x1F) || (c >= 0x7F && c <= 0x9F);
}
bool java::lang::Character::isHighSurrogate(int c) {
    return c >= 0xD800 && c <= 0xDBFF;
}
bool java::lang::Character::isLowSurrogate(int c) {
    return c >= 0xDC00 && c <= 0xDFFF;
}
bool java::lang::Character::isDefined(int c) {
    //the surrogates, the noncharacters and the sentinel ranges are undefined;
    //everything else is treated as assigned, which is enough for the sources
    //that call this (identifier printing)
    if (c < 0 || c > 0x10FFFF) return false;
    if (c >= 0xD800 && c <= 0xDFFF) return false;
    if (c >= 0xFDD0 && c <= 0xFDEF) return false;
    if ((c & 0xFFFE) == 0xFFFE) return false;
    return true;
}
wchar_t java::lang::Character::MAX_VALUE = 65535;
wchar_t java::lang::Character::MIN_VALUE = 0;

}//namespace lang
}//namespace java
