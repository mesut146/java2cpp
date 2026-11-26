//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/lang/Exception.h"

//definitions for the classes declared in jre/java/lang/Exception.h; compiled into the
//j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace lang{
const char* java::lang::Exception::j2cppClassName() const  { return "java.lang.Exception"; }
java::lang::Exception::Exception() : Throwable() {}
java::lang::Exception::Exception(String* message) : Throwable(message) {}
java::lang::Exception::Exception(String* message, Throwable* cause) : Throwable(message, cause) {}
java::lang::Exception::Exception(Throwable* cause) : Throwable(cause) {}

}//namespace lang
}//namespace java
