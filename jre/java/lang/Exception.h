#pragma once

#include "jre/java/lang/Throwable.h"

namespace java{
namespace lang{

class Exception : public Throwable {
    public:

    const char* j2cppClassName() const override;
    Exception();
    explicit Exception(String* message);
    Exception(String* message, Throwable* cause);
    explicit Exception(Throwable* cause);
};

}//namespace lang
}//namespace java
