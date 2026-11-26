//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/time/ZoneId.h"
#include "jre/java/time/ZoneOffset.h"
#include "jre/java/lang/String.h"
#include <cstdint>

//definitions for the classes declared in jre/java/time/ZoneId.h; compiled
//into the j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace time{

ZoneId::ZoneId(std::string id) : id_(std::move(id)) {}

ZoneId* ZoneId::of(java::lang::String* zoneId) {
    if (!zoneId) return nullptr;
    std::string id = *zoneId->utf8();
    if (id == "Z" || (!id.empty() && (id[0] == '+' || id[0] == '-'))) {
        return ZoneOffset::of(zoneId);
    }
    return new ZoneId(id);
}

java::lang::String* ZoneId::getId() { return java::lang::Object::j2cppStringFromUtf8(id_); }

//named zones have no tz database here, so they behave as UTC
ZoneOffset* ZoneId::getOffset(long epochSecond) { return ZoneOffset::UTC; }

java::lang::String* ZoneId::toString() { return getId(); }

bool ZoneId::equals(java::lang::Object* o) {
    ZoneId* other = dynamic_cast<ZoneId*>(o);
    return other != nullptr && id_ == other->id_;
}

//Java String.hashCode() of the ID (IDs are ASCII, so UTF-8 bytes match)
int ZoneId::hashCode() {
    uint32_t h = 0;
    for (char c : id_) h = 31u * h + (unsigned char) c;
    return (int) h;
}

}//namespace time
}//namespace java
