#pragma once

#include "jre/java/lang/RuntimeException.h"

namespace java{
namespace lang{

class IllegalStateException : public RuntimeException {
    public:

    const char* j2cppClassName() const override;
    IllegalStateException();
    explicit IllegalStateException(String* message);
    IllegalStateException(String* message, Throwable* cause);
    explicit IllegalStateException(Throwable* cause);
};

}//namespace lang
}//namespace java
