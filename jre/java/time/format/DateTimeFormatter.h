#pragma once

#include <string>
#include "jre/java/lang/Object.h"

namespace java{
namespace lang{ class String; }
namespace time{
namespace format{

//java.time.format.DateTimeFormatter: the ISO-8601 constants plus a subset of
//ofPattern (y u M d D E H h m s S a z Z X letters, quoted literals and any
//other literal characters).
class DateTimeFormatter : public virtual java::lang::Object {
    int kind_;
    std::string pattern_;
    public:

    static constexpr int KIND_PATTERN = 0;
    static constexpr int KIND_ISO_LOCAL_DATE = 1;
    static constexpr int KIND_ISO_LOCAL_TIME = 2;
    static constexpr int KIND_ISO_LOCAL_DATE_TIME = 3;
    static constexpr int KIND_ISO_DATE = 4;
    static constexpr int KIND_ISO_TIME = 5;
    static constexpr int KIND_ISO_OFFSET_TIME = 6;
    static constexpr int KIND_ISO_OFFSET_DATE_TIME = 7;
    static constexpr int KIND_ISO_ZONED_DATE_TIME = 8;
    static constexpr int KIND_ISO_INSTANT = 9;

    static DateTimeFormatter* ISO_LOCAL_DATE;
    static DateTimeFormatter* ISO_LOCAL_TIME;
    static DateTimeFormatter* ISO_LOCAL_DATE_TIME;
    static DateTimeFormatter* ISO_DATE;
    static DateTimeFormatter* ISO_TIME;
    static DateTimeFormatter* ISO_OFFSET_TIME;
    static DateTimeFormatter* ISO_OFFSET_DATE_TIME;
    static DateTimeFormatter* ISO_ZONED_DATE_TIME;
    static DateTimeFormatter* ISO_INSTANT;

    DateTimeFormatter(int kind, std::string pattern);
    static DateTimeFormatter* ofPattern(java::lang::String* pattern);
    java::lang::String* format(java::lang::Object* temporal);
    java::lang::String* toString() override;
};

}//namespace format
}//namespace time
}//namespace java
