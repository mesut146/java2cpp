#pragma once

#include "jre/java/lang/Comparable.h"
#include "jre/java/time/ZoneId.h"

namespace java{
namespace lang{ class String; }
namespace time{

//java.time.ZoneOffset: a fixed offset from UTC, from -18:00 to +18:00.
class ZoneOffset : public ZoneId, public java::lang::Comparable<ZoneOffset*> {
    int totalSeconds_;
    public:

    static ZoneOffset* UTC;
    static ZoneOffset* MIN;
    static ZoneOffset* MAX;

    explicit ZoneOffset(int totalSeconds);
    static ZoneOffset* of(java::lang::String* offsetId);
    static ZoneOffset* ofHours(int hours);
    static ZoneOffset* ofHoursMinutes(int hours, int minutes);
    static ZoneOffset* ofHoursMinutesSeconds(int hours, int minutes, int seconds);
    static ZoneOffset* ofTotalSeconds(int totalSeconds);

    int getTotalSeconds();
    ZoneOffset* getOffset(long epochSecond) override;
    int compareTo(ZoneOffset* other) override;
    bool equals(java::lang::Object* o) override;
    int hashCode() override;
    java::lang::String* toString() override;
    private:
    static std::string buildId(int totalSeconds);
};

}//namespace time
}//namespace java
