#pragma once

#include "common.h"
#include "jre/java/lang/Object.h"

namespace java{
namespace util{

//Kept independent of Object: List/Set also derive from Object through
//Collection, and a second Object base would make their members ambiguous.
class Iterator {
public:
    virtual ~Iterator() = default;
    virtual bool hasNext() = 0;
    virtual java::lang::Object* next() = 0;
};

}//namespace util
}//namespace java
