//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/lang/IllegalArgumentException.h"

//definitions for the classes declared in jre/java/lang/IllegalArgumentException.h; compiled into the
//j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace lang{
const char* java::lang::IllegalArgumentException::j2cppClassName() const  { return "java.lang.IllegalArgumentException"; }
java::lang::IllegalArgumentException::IllegalArgumentException() : RuntimeException() {}
java::lang::IllegalArgumentException::IllegalArgumentException(String* message) : RuntimeException(message) {}
java::lang::IllegalArgumentException::IllegalArgumentException(String* message, Throwable* cause) : RuntimeException(message, cause) {}
java::lang::IllegalArgumentException::IllegalArgumentException(Throwable* cause) : RuntimeException(cause) {}

}//namespace lang
}//namespace java
