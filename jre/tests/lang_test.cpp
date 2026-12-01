#include "jre_check.h"

#include "jre/java/lang/Character.h"
#include "jre/java/lang/Double.h"
#include "jre/java/lang/Integer.h"
#include "jre/java/lang/Long.h"
#include "jre/java/lang/Math.h"
#include "jre/java/lang/StringBuilder.h"
#include "jre/java/util/Objects.h"
#include "jre/java/util/Random.h"
#include "jre/java/util/StringJoiner.h"
#include "jre/java/util/UUID.h"
#include "jre/java/util/regex/Matcher.h"
#include "jre/java/util/regex/Pattern.h"

using jre_test::s;

void lang_tests() {
    JRE_CHECK(java::lang::Math::max(3, 7) == 7);
    JRE_CHECK(java::lang::Math::min(-2L, 5L) == -2L);
    JRE_CHECK(java::lang::Math::abs(-9) == 9);
    JRE_CHECK(java::lang::Math::sqrt(81.0) == 9.0);
    JRE_CHECK(java::lang::Math::pow(2.0, 10.0) == 1024.0);
    JRE_CHECK(java::lang::Math::floor(2.9) == 2.0);
    JRE_CHECK(java::lang::Math::ceil(2.1) == 3.0);

    JRE_CHECK(java::lang::Character::isDigit(L'7'));
    JRE_CHECK(!java::lang::Character::isDigit(L'x'));
    JRE_CHECK(java::lang::Character::isLetter(L'x'));
    JRE_CHECK(java::lang::Character::isWhitespace(L' '));
    JRE_CHECK(java::lang::Character::toUpperCase(L'a') == L'A');
    JRE_CHECK(java::lang::Character::digit(L'f', 16) == 15);

    JRE_CHECK(java::lang::Integer::parseInt(s("42")) == 42);
    JRE_CHECK(java::lang::Integer::parseInt(s("ff"), 16) == 255);
    JRE_CHECK(java::lang::Long::parseLong(s("123456789012")) == 123456789012L);
    JRE_CHECK(java::lang::Double::parseDouble(s("2.5")) == 2.5);

    java::lang::StringBuilder* sb = new java::lang::StringBuilder();
    sb->append(s("ab"))->append(12)->append(L'c');
    JRE_CHECK_TEXT(sb->toString(), "ab12c");
    JRE_CHECK(sb->length() == 5);
    sb->reverse();
    JRE_CHECK_TEXT(sb->toString(), "c21ba");
    sb->insert(0, s(">"));
    JRE_CHECK_TEXT(sb->toString(), ">c21ba");
    sb->deleteCharAt(0);
    JRE_CHECK_TEXT(sb->toString(), "c21ba");

    java::util::StringJoiner* joiner = new java::util::StringJoiner(
            s(","), s("["), s("]"));
    joiner->add(s("a"))->add(s("b"));
    JRE_CHECK_TEXT(joiner->toString(), "[a,b]");
    JRE_CHECK(joiner->length() == 5);

    java::util::Random* random = new java::util::Random();
    for (int i = 0; i < 20; ++i) {
        int value = random->nextInt(10);
        JRE_CHECK(value >= 0 && value < 10);
    }
    double fraction = random->nextDouble();
    JRE_CHECK(fraction >= 0.0 && fraction < 1.0);

    JRE_CHECK(java::util::UUID::randomUUID()->toString()->length() == 36);
    java::util::UUID* uuid = new java::util::UUID("123e4567-e89b-12d3-a456-426614174000");
    JRE_CHECK_TEXT(uuid->toString(), "123e4567-e89b-12d3-a456-426614174000");

    JRE_CHECK(java::util::regex::Pattern::matches(s("a+b"), s("aaab")));
    JRE_CHECK(!java::util::regex::Pattern::matches(s("a+b"), s("aaac")));
    java::util::regex::Matcher* matcher =
            java::util::regex::Pattern::compile(s("(\\d+)-(\\d+)"))->matcher(s("12-34"));
    JRE_CHECK(matcher->find());
    JRE_CHECK_TEXT(matcher->group(1), "12");
    JRE_CHECK_TEXT(matcher->group(2), "34");

    JRE_CHECK(java::util::Objects::equals(s("x"), s("x")));
    JRE_CHECK(!java::util::Objects::equals(nullptr, s("x")));
    JRE_CHECK(java::util::Objects::isNull(nullptr));
    JRE_CHECK_TEXT(java::util::Objects::toString(s("v")), "v");
}
