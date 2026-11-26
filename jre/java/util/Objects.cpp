//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/util/Objects.h"

//definitions for the classes declared in jre/java/util/Objects.h; compiled into the
//j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace util{
bool java::util::Objects::equals(java::lang::Object* a, java::lang::Object* b) {
        if (a == b) return true;
        return a && a->equals(b);
    }
bool java::util::Objects::equals(java::lang::String* a, java::lang::String* b) {
        if (a == b) return true;
        return a && a->equals(b);
    }
int java::util::Objects::hashCode(java::lang::Object* o) { return o ? o->hashCode() : 0; }
java::lang::String* java::util::Objects::toString(java::lang::Object* o) {
        return o ? o->toString() : new java::lang::String(new std::string("null"));
    }
java::lang::String* java::util::Objects::toString(java::lang::Object* o, java::lang::String* fallback) {
        return o ? o->toString() : fallback;
    }
bool java::util::Objects::isNull(java::lang::Object* o) { return o == nullptr; }
bool java::util::Objects::nonNull(java::lang::Object* o) { return o != nullptr; }
java::lang::Object* java::util::Objects::requireNonNull(java::lang::Object* o) { return o; }
java::lang::Object* java::util::Objects::requireNonNull(java::lang::Object* o, java::lang::String*) {
        return o;
    }
java::lang::Object* java::util::Objects::requireNonNullElse(java::lang::Object* o,
            java::lang::Object* fallback) { return o ? o : fallback; }
int java::util::Objects::hash(std::vector<java::lang::Object*>* values) {
        int result = 1;
        if (values) for (java::lang::Object* value : *values) {
            result = 31 * result + (value ? value->hashCode() : 0);
        }
        return result;
    }

}//namespace util
}//namespace java
