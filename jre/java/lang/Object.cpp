//common.h first: jre headers expect the generated forward declarations
#include <cstdio>
#include "common.h"
#include "jre/java/lang/Object.h"
#include "jre/java/lang/Class.h"
#include "jre/java/lang/String.h"

//definitions for the classes declared in jre/java/lang/Object.h; compiled into the
//j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace lang{

//JVM format: getClass().getName() + "@" + Integer.toHexString(hashCode());
//String must be complete to build the result, which is why this lives in a
//.cpp instead of the header. The dynamic name comes from j2cppClassName().
String* java::lang::Object::toString() {
    char buf[32];
    std::snprintf(buf, sizeof(buf), "%x", static_cast<unsigned int>(hashCode()));
    return new String(new std::string(std::string(j2cppClassName()) + "@" + buf));
}

//java.lang.Object.getClass(): the dynamic class name comes from the virtual
//j2cppClassName hook that generated classes override.
Class<Object*>* java::lang::Object::getClass() {
    return Class<Object*>::forName(std::string(j2cppClassName()));
}

bool java::lang::Object::equals(Object* o) { return this == o; }
int java::lang::Object::hashCode() { return static_cast<int>(reinterpret_cast<unsigned long>(this) & 0x7fffffffu); }
const char* java::lang::Object::j2cppClassName() const { return "java.lang.Object"; }

//collection toString() helpers; String is complete in this translation unit
String* java::lang::Object::j2cppStringFromUtf8(const std::string& utf8) {
    return new String(new std::string(utf8));
}
void java::lang::Object::j2cppAppendTo(std::string& out) {
    String* s = toString();
    out += s ? *s->utf8() : std::string("null");
}

}//namespace lang
}//namespace java
