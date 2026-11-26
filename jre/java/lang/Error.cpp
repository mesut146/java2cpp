//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/lang/Error.h"

//definitions for the classes declared in jre/java/lang/Error.h; compiled into the
//j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace lang{
const char* java::lang::Error::j2cppClassName() const  { return "java.lang.Error"; }
java::lang::Error::Error() : Throwable() {}
java::lang::Error::Error(String* message) : Throwable(message) {}
java::lang::Error::Error(String* message, Throwable* cause) : Throwable(message, cause) {}
java::lang::Error::Error(Throwable* cause) : Throwable(cause) {}

}//namespace lang
}//namespace java
