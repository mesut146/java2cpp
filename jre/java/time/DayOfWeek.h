#pragma once

#include <string>
#include <vector>
#include "jre/java/lang/Object.h"

namespace java{
namespace lang{ class String; }
namespace time{

//java.time.DayOfWeek as a jre enum: the seven constants are singletons, so
//reference equality matches the JVM's Enum semantics.
class DayOfWeek : public virtual java::lang::Object {
    int value_;
    std::string name_;
    public:

    static DayOfWeek* MONDAY;
    static DayOfWeek* TUESDAY;
    static DayOfWeek* WEDNESDAY;
    static DayOfWeek* THURSDAY;
    static DayOfWeek* FRIDAY;
    static DayOfWeek* SATURDAY;
    static DayOfWeek* SUNDAY;

    DayOfWeek(int value, std::string name);
    int getValue();
    int ordinal();
    java::lang::String* name();
    java::lang::String* toString() override;
    static std::vector<DayOfWeek*>* values();
    static DayOfWeek* valueOf(java::lang::String* name);
    static DayOfWeek* of(int dayOfWeek);//1 = MONDAY .. 7 = SUNDAY
};

}//namespace time
}//namespace java
