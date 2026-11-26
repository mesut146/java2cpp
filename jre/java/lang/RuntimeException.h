#pragma once

#include "jre/java/lang/Exception.h"

namespace java{
namespace lang{

class RuntimeException : public Exception {
    public:

    const char* j2cppClassName() const override;
    RuntimeException();
    explicit RuntimeException(String* message);
    RuntimeException(String* message, Throwable* cause);
    explicit RuntimeException(Throwable* cause);
};

}//namespace lang
}//namespace java
