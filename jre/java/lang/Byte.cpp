//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/lang/Byte.h"

//definitions for the classes declared in jre/java/lang/Byte.h; compiled into the
//j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace lang{
java::lang::Byte::Byte(char v) : value_(v) {}
java::lang::Byte::Byte(String* s) : value_(parseByte(s)) {}
char java::lang::Byte::byteValue()  { return value_; }
int java::lang::Byte::intValue()  { return static_cast<int>(value_); }
long java::lang::Byte::longValue()  { return static_cast<long>(value_); }
float java::lang::Byte::floatValue()  { return static_cast<float>(value_); }
double java::lang::Byte::doubleValue()  { return static_cast<double>(value_); }
short java::lang::Byte::shortValue()  { return static_cast<short>(value_); }
String* java::lang::Byte::toString()  {
        return new String(new std::string(std::to_string(static_cast<int>(value_))));
    }
bool java::lang::Byte::equals(Object* o)  {
        Byte* other = dynamic_cast<Byte*>(o);
        return other && other->value_ == value_;
    }
int java::lang::Byte::hashCode()  { return static_cast<int>(value_); }
int java::lang::Byte::compareTo(Byte* other)  { return compare(value_, other ? other->value_ : 0); }
Byte* java::lang::Byte::valueOf(char v) { return new Byte(v); }
Byte* java::lang::Byte::valueOf(String* s) { return new Byte(parseByte(s)); }
char java::lang::Byte::parseByte(String* s) { return parseByte(s, 10); }
char java::lang::Byte::parseByte(String* s, int radix) {
        if (!s) return 0;
        std::string text = *s->utf8();
        return static_cast<char>(std::strtol(text.c_str(), nullptr, radix));
    }
String* java::lang::Byte::toString(char v) {
        return new String(new std::string(std::to_string(static_cast<int>(v))));
    }
int java::lang::Byte::compare(char a, char b) { return a < b ? -1 : (a == b ? 0 : 1); }
int java::lang::Byte::toUnsignedInt(char v) { return static_cast<unsigned char>(v); }
long java::lang::Byte::toUnsignedLong(char v) { return static_cast<unsigned char>(v); }
int java::lang::Byte::hashCode(char v) { return static_cast<int>(v); }

}//namespace lang
}//namespace java
