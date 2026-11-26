//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/lang/Long.h"

//definitions for the classes declared in jre/java/lang/Long.h; compiled into the
//j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace lang{
java::lang::Long::Long(long v) : value_(v) {}
java::lang::Long::Long(String* s) : value_(parseLong(s)) {}
long java::lang::Long::longValue()  { return value_; }
int java::lang::Long::intValue()  { return static_cast<int>(value_); }
float java::lang::Long::floatValue()  { return static_cast<float>(value_); }
double java::lang::Long::doubleValue()  { return static_cast<double>(value_); }
short java::lang::Long::shortValue()  { return static_cast<short>(value_); }
char java::lang::Long::byteValue()  { return static_cast<char>(value_); }
String* java::lang::Long::toString()  { return new String(new std::string(std::to_string(value_))); }
bool java::lang::Long::equals(Object* o)  {
        Long* other = dynamic_cast<Long*>(o);
        return other && other->value_ == value_;
    }
int java::lang::Long::hashCode()  { return static_cast<int>(value_ ^ (value_ >> 32)); }
int java::lang::Long::compareTo(Long* other)  { return compare(value_, other ? other->value_ : 0); }
Long* java::lang::Long::valueOf(long v) { return new Long(v); }
Long* java::lang::Long::valueOf(String* s) { return new Long(parseLong(s)); }
long java::lang::Long::parseLong(String* s) { return parseLong(s, 10); }
long java::lang::Long::parseLong(String* s, int radix) {
        if (!s) return 0;
        std::string text = *s->utf8();
        return std::strtol(text.c_str(), nullptr, radix);
    }
String* java::lang::Long::toString(long v) { return new String(new std::string(std::to_string(v))); }
String* java::lang::Long::toHexString(long v) {
        char buf[32];
        std::snprintf(buf, sizeof(buf), "%lx", static_cast<unsigned long>(v));
        return new String(new std::string(buf));
    }
String* java::lang::Long::toBinaryString(long v) {
        std::string out;
        unsigned long n = static_cast<unsigned long>(v);
        if (n == 0) out = "0";
        while (n > 0) {
            out.insert(out.begin(), (n & 1ul) ? '1' : '0');
            n >>= 1;
        }
        return new String(new std::string(out));
    }
String* java::lang::Long::toUnsignedString(long v) {
        return new String(new std::string(std::to_string(static_cast<unsigned long>(v))));
    }
int java::lang::Long::compare(long a, long b) { return a < b ? -1 : (a == b ? 0 : 1); }
int java::lang::Long::signum(long v) { return v < 0 ? -1 : (v == 0 ? 0 : 1); }
int java::lang::Long::bitCount(long v) {
        unsigned long n = static_cast<unsigned long>(v);
        int count = 0;
        while (n) { n &= n - 1; ++count; }
        return count;
    }
int java::lang::Long::numberOfLeadingZeros(long v) {
        unsigned long n = static_cast<unsigned long>(v);
        if (n == 0) return 64;
        int count = 0;
        while (!(n & 0x8000000000000000ull)) { n <<= 1; ++count; }
        return count;
    }
int java::lang::Long::numberOfTrailingZeros(long v) {
        unsigned long n = static_cast<unsigned long>(v);
        if (n == 0) return 64;
        int count = 0;
        while (!(n & 1ull)) { n >>= 1; ++count; }
        return count;
    }
long java::lang::Long::rotateLeft(long v, int distance) {
        unsigned long n = static_cast<unsigned long>(v);
        int d = distance & 63;
        return static_cast<long>((n << d) | (n >> ((64 - d) & 63)));
    }
long java::lang::Long::rotateRight(long v, int distance) {
        unsigned long n = static_cast<unsigned long>(v);
        int d = distance & 63;
        return static_cast<long>((n >> d) | (n << ((64 - d) & 63)));
    }
long java::lang::Long::max(long a, long b) { return a > b ? a : b; }
long java::lang::Long::min(long a, long b) { return a < b ? a : b; }
long java::lang::Long::sum(long a, long b) { return a + b; }
int java::lang::Long::hashCode(long v) { return static_cast<int>(v ^ (v >> 32)); }

}//namespace lang
}//namespace java
