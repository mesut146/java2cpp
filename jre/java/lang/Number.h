#pragma once

#include "jre/java/lang/Object.h"

namespace java{
namespace lang{

class Number : public virtual Object {
    public:

    virtual int intValue();
    virtual long longValue();
    virtual float floatValue();
    virtual double doubleValue();
    virtual short shortValue();
    virtual char byteValue();
};

}//namespace lang
}//namespace java
