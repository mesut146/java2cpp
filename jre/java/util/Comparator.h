#pragma once

#include "jre/java/lang/Object.h"

namespace java{
namespace util{

//Java's Comparator contract. It derives from Object virtually like every Java
//interface, so implementing classes still have exactly one Object base.
template <typename T>
class Comparator : public virtual java::lang::Object {
public:
    virtual ~Comparator() = default;
    virtual int compare(T a, T b) = 0;
};

}//namespace util
}//namespace java
