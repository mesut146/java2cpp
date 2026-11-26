#pragma once

#include <type_traits>
#include "jre/java/lang/Object.h"

namespace java{
namespace util{

template <typename T> class Comparator;

//Comparator.naturalOrder(): natural ordering of Comparable elements
template <typename T>
class NaturalComparator : public virtual Comparator<T> {
public:
    int compare(T a, T b) override {
        if constexpr (std::is_pointer_v<T>) {
            if (a == b) return 0;
            if (!a) return -1;
            if (!b) return 1;
            return a->compareTo(b);
        } else {
            return a < b ? -1 : (a == b ? 0 : 1);
        }
    }
};

//Java's Comparator contract. It derives from Object virtually like every Java
//interface, so implementing classes still have exactly one Object base.
template <typename T>
class Comparator : public virtual java::lang::Object {
public:
    virtual ~Comparator() = default;
    virtual int compare(T a, T b) = 0;

    static Comparator<T>* naturalOrder() { return new NaturalComparator<T>(); }
};

}//namespace util
}//namespace java
