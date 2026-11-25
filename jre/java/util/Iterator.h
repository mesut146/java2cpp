#pragma once

#include "common.h"
#include "jre/java/lang/Object.h"

namespace java{
namespace util{

//Kept independent of Collection: List/Set add their own family tags, and the
//virtual Object edge means any combination still shares a single Object base.
class Iterator : public virtual java::lang::Object {
public:
    virtual ~Iterator() = default;
    virtual bool hasNext() = 0;
    virtual java::lang::Object* next() = 0;
};

}//namespace util
}//namespace java
