#pragma once

#include <string>
#include "jre/java/lang/Object.h"

namespace java{
namespace lang{ class String; }
namespace time{
class ZoneOffset;

//java.time.ZoneId. Only fixed offsets are really supported: offset IDs
//("Z", "+01:00", ...) produce a ZoneOffset, any other ID produces a plain
//zone whose rules behave as UTC (no tz database is shipped).
class ZoneId : public virtual java::lang::Object {
    std::string id_;
    public:

    explicit ZoneId(std::string id);
    static ZoneId* of(java::lang::String* zoneId);
    virtual java::lang::String* getId();
    virtual ZoneOffset* getOffset(long epochSecond);
    java::lang::String* toString() override;
    bool equals(java::lang::Object* o) override;
    int hashCode() override;
};

}//namespace time
}//namespace java
