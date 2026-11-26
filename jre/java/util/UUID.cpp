//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/util/UUID.h"

//definitions for the classes declared in jre/java/util/UUID.h; compiled into the
//j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace util{
java::util::UUID::UUID(std::string v) : value_(v) {}
java::lang::String* java::util::UUID::toString()  { return new java::lang::String(new std::string(value_)); }
UUID* java::util::UUID::randomUUID() {
        char buf[64];
        std::snprintf(buf, sizeof(buf), "%08x-%04x-4%03x-%04x-%012llx",
                      static_cast<unsigned>(std::rand()),
                      static_cast<unsigned>(std::rand() & 0xffff),
                      static_cast<unsigned>(std::rand() & 0x0fff),
                      static_cast<unsigned>((std::rand() & 0x3fff) | 0x8000),
                      (static_cast<unsigned long long>(std::rand()) << 32 | static_cast<unsigned>(std::rand()))
                              & 0xFFFFFFFFFFFFULL);
        return new UUID(std::string(buf));
    }

}//namespace util
}//namespace java
