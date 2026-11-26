#pragma once

#include "jre/java/lang/Throwable.h"

namespace java{
namespace lang{

class Error : public Throwable {
    public:

    const char* j2cppClassName() const override;
    Error();
    explicit Error(String* message);
    Error(String* message, Throwable* cause);
    explicit Error(Throwable* cause);
};

}//namespace lang
}//namespace java
