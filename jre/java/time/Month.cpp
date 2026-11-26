//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/time/Month.h"
#include "jre/java/time/CivilDate.h"
#include "jre/java/lang/String.h"

//definitions for the classes declared in jre/java/time/Month.h; compiled
//into the j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace time{

Month* Month::JANUARY = new Month(1, "JANUARY");
Month* Month::FEBRUARY = new Month(2, "FEBRUARY");
Month* Month::MARCH = new Month(3, "MARCH");
Month* Month::APRIL = new Month(4, "APRIL");
Month* Month::MAY = new Month(5, "MAY");
Month* Month::JUNE = new Month(6, "JUNE");
Month* Month::JULY = new Month(7, "JULY");
Month* Month::AUGUST = new Month(8, "AUGUST");
Month* Month::SEPTEMBER = new Month(9, "SEPTEMBER");
Month* Month::OCTOBER = new Month(10, "OCTOBER");
Month* Month::NOVEMBER = new Month(11, "NOVEMBER");
Month* Month::DECEMBER = new Month(12, "DECEMBER");

Month::Month(int value, std::string name) : value_(value), name_(std::move(name)) {}

int Month::getValue() { return value_; }
int Month::ordinal() { return value_ - 1; }
java::lang::String* Month::name() { return java::lang::Object::j2cppStringFromUtf8(name_); }
java::lang::String* Month::toString() { return name(); }
int Month::length(bool leapYear) {
    return value_ == 2 ? (leapYear ? 29 : 28) : detail::daysInMonth(2000, value_);
}
int Month::maxLength() { return value_ == 2 ? 29 : detail::daysInMonth(2000, value_); }
int Month::minLength() { return value_ == 2 ? 28 : detail::daysInMonth(2001, value_); }

std::vector<Month*>* Month::values() {
    return new std::vector<Month*>{JANUARY, FEBRUARY, MARCH, APRIL, MAY, JUNE, JULY,
                                   AUGUST, SEPTEMBER, OCTOBER, NOVEMBER, DECEMBER};
}

Month* Month::valueOf(java::lang::String* name) {
    if (name) {
        std::string n = *name->utf8();
        for (Month* m : *values()) {
            if (m->name_ == n) return m;
        }
    }
    return nullptr;
}

Month* Month::of(int month) {
    if (month < 1 || month > 12) return nullptr;
    Month* all[] = {JANUARY, FEBRUARY, MARCH, APRIL, MAY, JUNE, JULY,
                    AUGUST, SEPTEMBER, OCTOBER, NOVEMBER, DECEMBER};
    return all[month - 1];
}

}//namespace time
}//namespace java
