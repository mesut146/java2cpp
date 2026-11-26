//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/lang/Boolean.h"

//definitions for the classes declared in jre/java/lang/Boolean.h; compiled into the
//j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace lang{
java::lang::Boolean::Boolean(bool v) : value_(v) {}
java::lang::Boolean::Boolean(String* s) : value_(parseBoolean(s)) {}
bool java::lang::Boolean::booleanValue() { return value_; }
String* java::lang::Boolean::toString()  { return new String(new std::string(value_ ? "true" : "false")); }
bool java::lang::Boolean::equals(Object* o)  {
        Boolean* other = dynamic_cast<Boolean*>(o);
        return other && other->value_ == value_;
    }
int java::lang::Boolean::hashCode()  { return value_ ? 1231 : 1237; }
int java::lang::Boolean::compareTo(Boolean* other)  { return compare(value_, other && other->value_); }
Boolean* java::lang::Boolean::valueOf(bool v) { return new Boolean(v); }
Boolean* java::lang::Boolean::valueOf(String* s) { return new Boolean(parseBoolean(s)); }
bool java::lang::Boolean::parseBoolean(String* s) {
        //Java is case-insensitive and ignores surrounding whitespace
        if (!s) return false;
        std::string text = *s->utf8();
        size_t begin = 0;
        size_t end = text.size();
        while (begin < end && std::isspace(static_cast<unsigned char>(text[begin]))) ++begin;
        while (end > begin && std::isspace(static_cast<unsigned char>(text[end - 1]))) --end;
        std::string trimmed = text.substr(begin, end - begin);
        if (trimmed.size() != 4) return false;
        return std::tolower(static_cast<unsigned char>(trimmed[0])) == 't'
                && std::tolower(static_cast<unsigned char>(trimmed[1])) == 'r'
                && std::tolower(static_cast<unsigned char>(trimmed[2])) == 'u'
                && std::tolower(static_cast<unsigned char>(trimmed[3])) == 'e';
    }
String* java::lang::Boolean::toString(bool v) {
        return new String(new std::string(v ? "true" : "false"));
    }
int java::lang::Boolean::compare(bool a, bool b) { return a == b ? 0 : (a ? 1 : -1); }
bool java::lang::Boolean::logicalAnd(bool a, bool b) { return a && b; }
bool java::lang::Boolean::logicalOr(bool a, bool b) { return a || b; }
bool java::lang::Boolean::logicalXor(bool a, bool b) { return a != b; }
int java::lang::Boolean::hashCode(bool v) { return v ? 1231 : 1237; }
Boolean* java::lang::Boolean::TRUE = new Boolean(true);
Boolean* java::lang::Boolean::FALSE = new Boolean(false);

}//namespace lang
}//namespace java
