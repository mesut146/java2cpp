#pragma once

#include <vector>
#include "jre/java/lang/Object.h"
#include "jre/java/lang/String.h"

namespace java{
namespace util{

class Objects {
public:
    static bool equals(java::lang::Object* a, java::lang::Object* b) {
        if (a == b) return true;
        return a && a->equals(b);
    }
    static bool equals(java::lang::String* a, java::lang::String* b) {
        if (a == b) return true;
        return a && a->equals(b);
    }
    static int hashCode(java::lang::Object* o) { return o ? o->hashCode() : 0; }
    static java::lang::String* toString(java::lang::Object* o) {
        return o ? o->toString() : new java::lang::String(new std::string("null"));
    }
    static java::lang::String* toString(java::lang::Object* o, java::lang::String* fallback) {
        return o ? o->toString() : fallback;
    }
    static bool isNull(java::lang::Object* o) { return o == nullptr; }
    static bool nonNull(java::lang::Object* o) { return o != nullptr; }

    //java.util.Objects.requireNonNull is generic; a plain Object* overload
    //would lose the static type, so keep the argument type when possible
    static java::lang::Object* requireNonNull(java::lang::Object* o) { return o; }
    template <typename T>
    static T* requireNonNull(T* o) { return o; }
    static java::lang::Object* requireNonNull(java::lang::Object* o, java::lang::String*) {
        return o;
    }
    template <typename T>
    static T* requireNonNull(T* o, java::lang::String*) { return o; }

    static java::lang::Object* requireNonNullElse(java::lang::Object* o,
            java::lang::Object* fallback) { return o ? o : fallback; }
    template <typename T>
    static T* requireNonNullElse(T* o, T* fallback) { return o ? o : fallback; }
    template <typename T>
    static T* requireNonNullElse(decltype(nullptr), T* fallback) { return fallback; }
    template <typename T>
    static T* requireNonNullElse(T* o, decltype(nullptr)) { return o; }

    static int hash(std::vector<java::lang::Object*>* values) {
        int result = 1;
        if (values) for (java::lang::Object* value : *values) {
            result = 31 * result + (value ? value->hashCode() : 0);
        }
        return result;
    }
};

}//namespace util
}//namespace java
