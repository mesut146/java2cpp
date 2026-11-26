//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/lang/RuntimeException.h"

//definitions for the classes declared in jre/java/lang/RuntimeException.h; compiled into the
//j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace lang{
const char* java::lang::RuntimeException::j2cppClassName() const  { return "java.lang.RuntimeException"; }
java::lang::RuntimeException::RuntimeException() : Exception() {}
java::lang::RuntimeException::RuntimeException(String* message) : Exception(message) {}
java::lang::RuntimeException::RuntimeException(String* message, Throwable* cause) : Exception(message, cause) {}
java::lang::RuntimeException::RuntimeException(Throwable* cause) : Exception(cause) {}

}//namespace lang
}//namespace java
