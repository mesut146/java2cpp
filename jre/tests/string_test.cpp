#include "jre_check.h"

#include "jre/java/lang/CharSequence.h"
#include "jre/java/lang/Integer.h"
#include "jre/java/lang/String.h"

#include <vector>

using jre_test::s;
using jre_test::text;

void string_tests() {
    java::lang::String* hello = s("Hello, World");
    JRE_CHECK(hello->length() == 12);
    JRE_CHECK(hello->charAt(1) == L'e');
    JRE_CHECK(!hello->isEmpty());
    JRE_CHECK(s("")->isEmpty());

    JRE_CHECK_TEXT(hello->substring(7), "World");
    JRE_CHECK_TEXT(hello->substring(0, 5), "Hello");
    JRE_CHECK_TEXT(s("abc")->concat(s("def")), "abcdef");
    JRE_CHECK_TEXT(s("abc")->repeat(3), "abcabcabc");

    JRE_CHECK(s("abc")->equals(s("abc")));
    JRE_CHECK(!s("abc")->equals(s("ABC")));
    JRE_CHECK(s("abc")->equalsIgnoreCase(s("ABC")));
    JRE_CHECK(s("abc")->compareTo(s("abd")) < 0);
    JRE_CHECK(s("abc")->hashCode() == s("abc")->hashCode());

    JRE_CHECK(hello->indexOf(L'W') == 7);
    JRE_CHECK(hello->indexOf(s("World")) == 7);
    JRE_CHECK(hello->lastIndexOf(L'o') == 8);
    JRE_CHECK(hello->contains(s("lo, W")));
    JRE_CHECK(hello->startsWith(s("Hello")));
    JRE_CHECK(hello->endsWith(s("World")));

    JRE_CHECK_TEXT(s("banana")->replace(L'a', L'o'), "bonono");
    JRE_CHECK_TEXT(s("banana")->replace(s("an"), s("AN")), "bANANa");

    JRE_CHECK_TEXT(s("  AbC  ")->trim(), "AbC");
    JRE_CHECK_TEXT(s("  AbC  ")->strip(), "AbC");
    JRE_CHECK_TEXT(s("abc")->toUpperCase(), "ABC");
    JRE_CHECK_TEXT(s("ABC")->toLowerCase(), "abc");
    JRE_CHECK(s("abc")->matches(s("a.c")));
    JRE_CHECK(!s("abc")->matches(s("a.d")));

    std::vector<java::lang::String*>* parts = s("a,b,,c")->split(s(","));
    JRE_CHECK(parts->size() == 4);
    JRE_CHECK_TEXT(parts->at(0), "a");
    JRE_CHECK_TEXT(parts->at(3), "c");

    JRE_CHECK_TEXT(java::lang::String::valueOf(42), "42");
    JRE_CHECK_TEXT(java::lang::String::valueOf(-7L), "-7");
    JRE_CHECK_TEXT(java::lang::String::valueOf(true), "true");
    JRE_CHECK_TEXT(java::lang::Integer::toString(255), "255");
    JRE_CHECK_TEXT(java::lang::Integer::toHexString(255), "ff");

    std::vector<wchar_t>* chars = new std::vector<wchar_t>{L'h', L'i'};
    JRE_CHECK_TEXT(new java::lang::String(chars), "hi");

    std::vector<java::lang::CharSequence*>* seq =
            new std::vector<java::lang::CharSequence*>{s("a"), s("b")};
    JRE_CHECK_TEXT(java::lang::String::join(s(","), seq), "a,b");

    //CharSequence default methods through the interface
    java::lang::CharSequence* sub = hello->subSequence(0, 5);
    JRE_CHECK_TEXT(sub->toString(), "Hello");
    JRE_CHECK(sub->length() == 5);
    JRE_CHECK(!sub->isEmpty());
}
