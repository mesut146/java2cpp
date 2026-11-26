#pragma once

#include <vector>
#include "jre/java/lang/Object.h"
#include "jre/java/lang/String.h"

namespace java{
namespace util{

class Objects {
    public:

    static bool equals(java::lang::Object* a, java::lang::Object* b);
    static bool equals(java::lang::String* a, java::lang::String* b);
    static int hashCode(java::lang::Object* o);
    static java::lang::String* toString(java::lang::Object* o);
    static java::lang::String* toString(java::lang::Object* o, java::lang::String* fallback);
    static bool isNull(java::lang::Object* o);
    static bool nonNull(java::lang::Object* o);
    static java::lang::Object* requireNonNull(java::lang::Object* o);
    template <typename T>
    static T* requireNonNull(T* o) { return o; }
    static java::lang::Object* requireNonNull(java::lang::Object* o, java::lang::String*);
    template <typename T>
    static T* requireNonNull(T* o, java::lang::String*) { return o; }

    static java::lang::Object* requireNonNullElse(java::lang::Object* o,
            java::lang::Object* fallback);
    template <typename T>
    static T* requireNonNullElse(T* o, T* fallback) { return o ? o : fallback; }
    template <typename T>
    static T* requireNonNullElse(decltype(nullptr), T* fallback) { return fallback; }
    template <typename T>
    static T* requireNonNullElse(T* o, decltype(nullptr)) { return o; }

    static int hash(std::vector<java::lang::Object*>* values);
};

}//namespace util
}//namespace java
