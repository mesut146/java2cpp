//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/lang/Float.h"

//definitions for the classes declared in jre/java/lang/Float.h; compiled into the
//j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace lang{
java::lang::Float::Float(float v) : value_(v) {}
java::lang::Float::Float(String* s) : value_(parseFloat(s)) {}
float java::lang::Float::floatValue()  { return value_; }
double java::lang::Float::doubleValue()  { return static_cast<double>(value_); }
int java::lang::Float::intValue()  { return static_cast<int>(value_); }
long java::lang::Float::longValue()  { return static_cast<long>(value_); }
short java::lang::Float::shortValue()  { return static_cast<short>(value_); }
char java::lang::Float::byteValue()  { return static_cast<char>(value_); }
String* java::lang::Float::toString()  { return String::valueOf(value_); }
bool java::lang::Float::equals(Object* o)  {
        Float* other = dynamic_cast<Float*>(o);
        return other && other->value_ == value_;
    }
int java::lang::Float::hashCode()  {
        uint32_t bits;
        std::memcpy(&bits, &value_, sizeof(bits));
        return static_cast<int>(bits);
    }
int java::lang::Float::compareTo(Float* other)  { return compare(value_, other ? other->value_ : 0.0f); }
Float* java::lang::Float::valueOf(float v) { return new Float(v); }
Float* java::lang::Float::valueOf(String* s) { return new Float(parseFloat(s)); }
float java::lang::Float::parseFloat(String* s) {
        if (!s) return 0.0f;
        return static_cast<float>(std::strtod(s->utf8()->c_str(), nullptr));
    }
String* java::lang::Float::toString(float v) { return String::valueOf(v); }
bool java::lang::Float::isNaN(float v) { return std::isnan(v); }
bool java::lang::Float::isInfinite(float v) { return std::isinf(v); }
bool java::lang::Float::isFinite(float v) { return std::isfinite(v); }
int java::lang::Float::compare(float a, float b) {
        if (a < b) return -1;
        if (a > b) return 1;
        int32_t ab, bb;
        std::memcpy(&ab, &a, sizeof(ab));
        std::memcpy(&bb, &b, sizeof(bb));
        return ab == bb ? 0 : (ab < bb ? -1 : 1);
    }
float java::lang::Float::max(float a, float b) { return std::isnan(a) ? a : (a >= b ? a : b); }
float java::lang::Float::min(float a, float b) { return std::isnan(a) ? a : (a <= b ? a : b); }
float java::lang::Float::sum(float a, float b) { return a + b; }
int java::lang::Float::hashCode(float v) {
        uint32_t bits;
        std::memcpy(&bits, &v, sizeof(bits));
        return static_cast<int>(bits);
    }
int java::lang::Float::floatToIntBits(float v) {
        int bits;
        std::memcpy(&bits, &v, sizeof(bits));
        return bits;
    }
int java::lang::Float::floatToRawIntBits(float v) { return floatToIntBits(v); }
float java::lang::Float::intBitsToFloat(int bits) {
        float v;
        std::memcpy(&v, &bits, sizeof(v));
        return v;
    }

}//namespace lang
}//namespace java
