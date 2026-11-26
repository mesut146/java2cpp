//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/time/DayOfWeek.h"
#include "jre/java/lang/String.h"

//definitions for the classes declared in jre/java/time/DayOfWeek.h; compiled
//into the j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace time{

DayOfWeek* DayOfWeek::MONDAY = new DayOfWeek(1, "MONDAY");
DayOfWeek* DayOfWeek::TUESDAY = new DayOfWeek(2, "TUESDAY");
DayOfWeek* DayOfWeek::WEDNESDAY = new DayOfWeek(3, "WEDNESDAY");
DayOfWeek* DayOfWeek::THURSDAY = new DayOfWeek(4, "THURSDAY");
DayOfWeek* DayOfWeek::FRIDAY = new DayOfWeek(5, "FRIDAY");
DayOfWeek* DayOfWeek::SATURDAY = new DayOfWeek(6, "SATURDAY");
DayOfWeek* DayOfWeek::SUNDAY = new DayOfWeek(7, "SUNDAY");

DayOfWeek::DayOfWeek(int value, std::string name) : value_(value), name_(std::move(name)) {}

int DayOfWeek::getValue() { return value_; }
int DayOfWeek::ordinal() { return value_ - 1; }
java::lang::String* DayOfWeek::name() { return java::lang::Object::j2cppStringFromUtf8(name_); }
java::lang::String* DayOfWeek::toString() { return name(); }

std::vector<DayOfWeek*>* DayOfWeek::values() {
    return new std::vector<DayOfWeek*>{MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY, SATURDAY, SUNDAY};
}

DayOfWeek* DayOfWeek::valueOf(java::lang::String* name) {
    if (name) {
        std::string n = *name->utf8();
        for (DayOfWeek* d : *values()) {
            if (d->name_ == n) return d;
        }
    }
    return nullptr;
}

DayOfWeek* DayOfWeek::of(int dayOfWeek) {
    if (dayOfWeek < 1 || dayOfWeek > 7) return nullptr;
    DayOfWeek* all[] = {MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY, SATURDAY, SUNDAY};
    return all[dayOfWeek - 1];
}

}//namespace time
}//namespace java
