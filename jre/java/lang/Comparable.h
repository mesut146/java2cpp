#pragma once

#include "jre/java/lang/Object.h"

namespace java{
namespace lang{

//Java's Comparable contract. It derives from Object like every Java interface
//does, but through virtual inheritance, so an implementing class keeps exactly
//one Object subobject even when it also extends a class.
template <typename T>
class Comparable : public virtual java::lang::Object {
public:
    virtual ~Comparable() = default;
    virtual int compareTo(T other) = 0;
};

}//namespace lang
}//namespace java
