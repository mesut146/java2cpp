//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/lang/Number.h"

//definitions for the classes declared in jre/java/lang/Number.h; compiled into the
//j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace lang{
int java::lang::Number::intValue() { return 0; }
long java::lang::Number::longValue() { return 0; }
float java::lang::Number::floatValue() { return 0.0f; }
double java::lang::Number::doubleValue() { return 0.0; }
short java::lang::Number::shortValue() { return 0; }
char java::lang::Number::byteValue() { return 0; }

}//namespace lang
}//namespace java
