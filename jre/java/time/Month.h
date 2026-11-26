#pragma once

#include <string>
#include <vector>
#include "jre/java/lang/Object.h"

namespace java{
namespace lang{ class String; }
namespace time{

//java.time.Month as a jre enum: the twelve constants are singletons, so
//reference equality matches the JVM's Enum semantics.
class Month : public virtual java::lang::Object {
    int value_;
    std::string name_;
    public:

    static Month* JANUARY;
    static Month* FEBRUARY;
    static Month* MARCH;
    static Month* APRIL;
    static Month* MAY;
    static Month* JUNE;
    static Month* JULY;
    static Month* AUGUST;
    static Month* SEPTEMBER;
    static Month* OCTOBER;
    static Month* NOVEMBER;
    static Month* DECEMBER;

    Month(int value, std::string name);
    int getValue();
    int ordinal();
    java::lang::String* name();
    java::lang::String* toString() override;
    int length(bool leapYear);
    int maxLength();
    int minLength();
    static std::vector<Month*>* values();
    static Month* valueOf(java::lang::String* name);
    static Month* of(int month);//1 = JANUARY .. 12 = DECEMBER
};

}//namespace time
}//namespace java
