#pragma once

#include "jre/java/lang/RuntimeException.h"

namespace java{
namespace lang{

class IllegalArgumentException : public RuntimeException {
    public:

    const char* j2cppClassName() const override;
    IllegalArgumentException();
    explicit IllegalArgumentException(String* message);
    IllegalArgumentException(String* message, Throwable* cause);
    explicit IllegalArgumentException(Throwable* cause);
};

}//namespace lang
}//namespace java
