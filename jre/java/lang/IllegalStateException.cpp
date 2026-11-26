//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/lang/IllegalStateException.h"

//definitions for the classes declared in jre/java/lang/IllegalStateException.h; compiled into the
//j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace lang{
const char* java::lang::IllegalStateException::j2cppClassName() const  { return "java.lang.IllegalStateException"; }
java::lang::IllegalStateException::IllegalStateException() : RuntimeException() {}
java::lang::IllegalStateException::IllegalStateException(String* message) : RuntimeException(message) {}
java::lang::IllegalStateException::IllegalStateException(String* message, Throwable* cause) : RuntimeException(message, cause) {}
java::lang::IllegalStateException::IllegalStateException(Throwable* cause) : RuntimeException(cause) {}

}//namespace lang
}//namespace java
