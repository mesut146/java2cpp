//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/lang/Short.h"

//definitions for the classes declared in jre/java/lang/Short.h; compiled into the
//j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace lang{
java::lang::Short::Short(short v) : value_(v) {}
java::lang::Short::Short(String* s) : value_(parseShort(s)) {}
short java::lang::Short::shortValue()  { return value_; }
int java::lang::Short::intValue()  { return static_cast<int>(value_); }
long java::lang::Short::longValue()  { return static_cast<long>(value_); }
float java::lang::Short::floatValue()  { return static_cast<float>(value_); }
double java::lang::Short::doubleValue()  { return static_cast<double>(value_); }
char java::lang::Short::byteValue()  { return static_cast<char>(value_); }
String* java::lang::Short::toString()  {
        return new String(new std::string(std::to_string(static_cast<int>(value_))));
    }
bool java::lang::Short::equals(Object* o)  {
        Short* other = dynamic_cast<Short*>(o);
        return other && other->value_ == value_;
    }
int java::lang::Short::hashCode()  { return static_cast<int>(value_); }
int java::lang::Short::compareTo(Short* other)  { return compare(value_, other ? other->value_ : 0); }
Short* java::lang::Short::valueOf(short v) { return new Short(v); }
Short* java::lang::Short::valueOf(String* s) { return new Short(parseShort(s)); }
short java::lang::Short::parseShort(String* s) { return parseShort(s, 10); }
short java::lang::Short::parseShort(String* s, int radix) {
        if (!s) return 0;
        std::string text = *s->utf8();
        return static_cast<short>(std::strtol(text.c_str(), nullptr, radix));
    }
String* java::lang::Short::toString(short v) {
        return new String(new std::string(std::to_string(static_cast<int>(v))));
    }
int java::lang::Short::compare(short a, short b) { return a < b ? -1 : (a == b ? 0 : 1); }
short java::lang::Short::reverseBytes(short v) {
        unsigned short n = static_cast<unsigned short>(v);
        return static_cast<short>((n >> 8) | (n << 8));
    }
int java::lang::Short::hashCode(short v) { return static_cast<int>(v); }

}//namespace lang
}//namespace java
