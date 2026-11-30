//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/lang/System.h"
#include <cstdint>

//definitions for the classes declared in jre/java/lang/System.h; compiled into the
//j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace lang{
long java::lang::System::currentTimeMillis() {
    using namespace std::chrono;
    return static_cast<long>(
                duration_cast<milliseconds>(system_clock::now().time_since_epoch()).count());
}
long java::lang::System::nanoTime() {
    using namespace std::chrono;
    return static_cast<long>(
                duration_cast<nanoseconds>(steady_clock::now().time_since_epoch()).count());
}
void java::lang::System::exit(int status) { std::exit(status); }
long java::lang::System::identityHashCode(java::lang::Object* x) {
    return static_cast<long>(reinterpret_cast<uintptr_t>(x) & 0x7fffffffL);
}
String* java::lang::System::getProperty(String* name) {
    if (!name) return nullptr;
    std::string key = *name->utf8();
    if (key == "line.separator") return new String(new std::string("\n"));
    if (key == "file.separator") return new String(new std::string("/"));
    if (key == "path.separator") return new String(new std::string(":"));
    if (key == "user.dir") return new String(new std::string("."));
    if (key == "os.name") return new String(new std::string("linux"));
    if (key == "java.io.tmpdir") return new String(new std::string("/tmp"));
    return nullptr;
}
String* java::lang::System::getProperty(String* name, String* defaultValue) {
    String* value = getProperty(name);
    return value ? value : defaultValue;
}
String* java::lang::System::getenv(String* name) {
    if (!name) return nullptr;
    const char* value = std::getenv(name->utf8()->c_str());
    return value ? new String(new std::string(value)) : nullptr;
}
void java::lang::System::setOut(java::io::PrintStream* stream) { out = stream; }
void java::lang::System::setErr(java::io::PrintStream* stream) { err = stream; }

}//namespace lang
}//namespace java
