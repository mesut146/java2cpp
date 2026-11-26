//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/lang/Double.h"

//definitions for the classes declared in jre/java/lang/Double.h; compiled into the
//j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace lang{
java::lang::Double::Double(double v) : value_(v) {}
java::lang::Double::Double(String* s) : value_(parseDouble(s)) {}
double java::lang::Double::doubleValue()  { return value_; }
float java::lang::Double::floatValue()  { return static_cast<float>(value_); }
int java::lang::Double::intValue()  { return static_cast<int>(value_); }
long java::lang::Double::longValue()  { return static_cast<long>(value_); }
short java::lang::Double::shortValue()  { return static_cast<short>(value_); }
char java::lang::Double::byteValue()  { return static_cast<char>(value_); }
String* java::lang::Double::toString()  { return String::valueOf(value_); }
bool java::lang::Double::equals(Object* o)  {
        Double* other = dynamic_cast<Double*>(o);
        return other && other->value_ == value_;
    }
int java::lang::Double::hashCode()  {
        uint64_t bits;
        std::memcpy(&bits, &value_, sizeof(bits));
        return static_cast<int>(bits ^ (bits >> 32));
    }
int java::lang::Double::compareTo(Double* other)  { return compare(value_, other ? other->value_ : 0.0); }
Double* java::lang::Double::valueOf(double v) { return new Double(v); }
Double* java::lang::Double::valueOf(String* s) { return new Double(parseDouble(s)); }
double java::lang::Double::parseDouble(String* s) {
        if (!s) return 0.0;
        return std::strtod(s->utf8()->c_str(), nullptr);
    }
String* java::lang::Double::toString(double v) { return String::valueOf(v); }
bool java::lang::Double::isNaN(double v) { return std::isnan(v); }
bool java::lang::Double::isInfinite(double v) { return std::isinf(v); }
bool java::lang::Double::isFinite(double v) { return std::isfinite(v); }
int java::lang::Double::compare(double a, double b) {
        if (a < b) return -1;
        if (a > b) return 1;
        int64_t ab, bb;
        std::memcpy(&ab, &a, sizeof(ab));
        std::memcpy(&bb, &b, sizeof(bb));
        return ab == bb ? 0 : (ab < bb ? -1 : 1);
    }
double java::lang::Double::max(double a, double b) { return std::isnan(a) ? a : (a >= b ? a : b); }
double java::lang::Double::min(double a, double b) { return std::isnan(a) ? a : (a <= b ? a : b); }
double java::lang::Double::sum(double a, double b) { return a + b; }
int java::lang::Double::hashCode(double v) {
        uint64_t bits;
        std::memcpy(&bits, &v, sizeof(bits));
        return static_cast<int>(bits ^ (bits >> 32));
    }
long long java::lang::Double::doubleToLongBits(double v) {
        long long bits;
        std::memcpy(&bits, &v, sizeof(bits));
        return bits;
    }
long long java::lang::Double::doubleToRawLongBits(double v) { return doubleToLongBits(v); }
double java::lang::Double::longBitsToDouble(long long bits) {
        double v;
        std::memcpy(&v, &bits, sizeof(v));
        return v;
    }

}//namespace lang
}//namespace java
