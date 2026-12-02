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

    explicit Character(wchar_t v);
    wchar_t charValue();
    bool equals(Object* o) override;
    int hashCode() override;
    int compareTo(Character* other) override;
    String* toString() override;
    static Character* valueOf(wchar_t v);
    static String* toString(wchar_t v);
    static int compare(wchar_t a, wchar_t b);
    static int hashCode(wchar_t v);
    static bool isDigit(wchar_t c);
    static bool isLetter(wchar_t c);
    static bool isLetterOrDigit(wchar_t c);
    //Java's identifier tests take a code point; the ASCII subset is enough here
    static bool isJavaIdentifierStart(int c);
    static bool isJavaIdentifierPart(int c);
    static bool isAlphabetic(wchar_t c);
    static bool isUpperCase(wchar_t c);
    static bool isLowerCase(wchar_t c);
    static bool isWhitespace(wchar_t c);
    static bool isSpaceChar(wchar_t c);
    //code point tests used by the javac sources
    static bool isHighSurrogate(int c);
    static bool isLowSurrogate(int c);
    static bool isDefined(int c);
    static wchar_t toUpperCase(wchar_t c);
    static wchar_t toLowerCase(wchar_t c);
    static int digit(wchar_t c, int radix);
    static int digit(int c, int radix) { return digit(static_cast<wchar_t>(c), radix); }
    static int getNumericValue(wchar_t c);
    static wchar_t forDigit(int digit, int radix);
    static int toCodePoint(wchar_t high, wchar_t low);
    static int charCount(int codePoint);
    static bool isISOControl(int c);
    static bool isISOControl(wchar_t c) { return isISOControl(static_cast<int>(c)); }
};



}//namespace lang
}//namespace java
