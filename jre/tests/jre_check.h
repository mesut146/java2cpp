#pragma once

//Tiny assertion helpers for the C++-only runtime suite. No Java, no converter:
//the tests link only against the hand-written jre/ library.

#include <cstdio>
#include <string>
#include "jre/java/lang/String.h"

namespace jre_test {

inline int& failureCount() {
    static int failures = 0;
    return failures;
}

inline void report(bool ok, const char* expr, const char* file, int line,
        const std::string& detail) {
    if (ok) return;
    ++failureCount();
    std::fprintf(stderr, "FAIL %s:%d: %s", file, line, expr);
    if (!detail.empty()) std::fprintf(stderr, " (%s)", detail.c_str());
    std::fprintf(stderr, "\n");
}

inline java::lang::String* s(const char* text) {
    return new java::lang::String(new std::string(text));
}

inline std::string text(java::lang::String* value) {
    return value ? *value->utf8() : std::string("<null>");
}

}//namespace jre_test

#define JRE_CHECK(expr) \
    ::jre_test::report((expr), #expr, __FILE__, __LINE__, std::string())

#define JRE_CHECK_TEXT(actual, expected) \
    do { \
        std::string actual_ = ::jre_test::text(actual); \
        std::string expected_ = std::string(expected); \
        ::jre_test::report(actual_ == expected_, #actual " == " #expected, \
                __FILE__, __LINE__, \
                "got '" + actual_ + "', want '" + expected_ + "'"); \
    } while (0)
