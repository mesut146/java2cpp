//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/lang/Integer.h"

//definitions for the classes declared in jre/java/lang/Integer.h; compiled into the
//j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace lang{
java::lang::Integer::Integer(int v) : value_(v) {}
java::lang::Integer::Integer(String* s) : value_(parseInt(s)) {}
int java::lang::Integer::intValue()  { return value_; }
long java::lang::Integer::longValue()  { return value_; }
float java::lang::Integer::floatValue()  { return static_cast<float>(value_); }
double java::lang::Integer::doubleValue()  { return static_cast<double>(value_); }
short java::lang::Integer::shortValue()  { return static_cast<short>(value_); }
char java::lang::Integer::byteValue()  { return static_cast<char>(value_); }
String* java::lang::Integer::toString()  { return new String(new std::string(std::to_string(value_))); }
bool java::lang::Integer::equals(Object* o)  {
        Integer* other = dynamic_cast<Integer*>(o);
        return other && other->value_ == value_;
    }
int java::lang::Integer::hashCode()  { return value_; }
int java::lang::Integer::compareTo(Integer* other)  { return compare(value_, other ? other->value_ : 0); }
Integer* java::lang::Integer::valueOf(int v) { return new Integer(v); }
Integer* java::lang::Integer::valueOf(String* s) { return new Integer(parseInt(s)); }
int java::lang::Integer::parseInt(String* s) { return parseInt(s, 10); }
int java::lang::Integer::parseInt(String* s, int radix) {
        if (!s) return 0;
        std::string text = *s->utf8();
        return static_cast<int>(std::strtol(text.c_str(), nullptr, radix));
    }
int java::lang::Integer::parseUnsignedInt(String* s) { return parseInt(s); }
int java::lang::Integer::parseUnsignedInt(String* s, int radix) { return parseInt(s, radix); }
String* java::lang::Integer::toString(int v) { return new String(new std::string(std::to_string(v))); }
String* java::lang::Integer::toHexString(int v) {
        char buf[32];
        std::snprintf(buf, sizeof(buf), "%x", static_cast<unsigned int>(v));
        return new String(new std::string(buf));
    }
String* java::lang::Integer::toOctalString(int v) {
        char buf[32];
        std::snprintf(buf, sizeof(buf), "%o", static_cast<unsigned int>(v));
        return new String(new std::string(buf));
    }
String* java::lang::Integer::toBinaryString(int v) {
        //Java prints the shortest unsigned representation (no leading zeroes)
        std::string out;
        unsigned int n = static_cast<unsigned int>(v);
        if (n == 0) out = "0";
        while (n > 0) {
            out.insert(out.begin(), (n & 1u) ? '1' : '0');
            n >>= 1;
        }
        return new String(new std::string(out));
    }
String* java::lang::Integer::toUnsignedString(int v) {
        return new String(new std::string(std::to_string(static_cast<unsigned int>(v))));
    }
int java::lang::Integer::compare(int a, int b) { return a < b ? -1 : (a == b ? 0 : 1); }
int java::lang::Integer::signum(int v) { return v < 0 ? -1 : (v == 0 ? 0 : 1); }
int java::lang::Integer::bitCount(int v) {
        unsigned int n = static_cast<unsigned int>(v);
        int count = 0;
        while (n) { n &= n - 1; ++count; }
        return count;
    }
int java::lang::Integer::numberOfLeadingZeros(int v) {
        unsigned int n = static_cast<unsigned int>(v);
        if (n == 0) return 32;
        int count = 0;
        while (!(n & 0x80000000u)) { n <<= 1; ++count; }
        return count;
    }
int java::lang::Integer::numberOfTrailingZeros(int v) {
        unsigned int n = static_cast<unsigned int>(v);
        if (n == 0) return 32;
        int count = 0;
        while (!(n & 1u)) { n >>= 1; ++count; }
        return count;
    }
int java::lang::Integer::reverse(int v) {
        unsigned int n = static_cast<unsigned int>(v);
        unsigned int out = 0;
        for (int i = 0; i < 32; ++i) {
            out = (out << 1) | (n & 1u);
            n >>= 1;
        }
        return static_cast<int>(out);
    }
int java::lang::Integer::rotateLeft(int v, int distance) {
        unsigned int n = static_cast<unsigned int>(v);
        int d = distance & 31;
        return static_cast<int>((n << d) | (n >> ((32 - d) & 31)));
    }
int java::lang::Integer::rotateRight(int v, int distance) {
        unsigned int n = static_cast<unsigned int>(v);
        int d = distance & 31;
        return static_cast<int>((n >> d) | (n << ((32 - d) & 31)));
    }
int java::lang::Integer::max(int a, int b) { return a > b ? a : b; }
int java::lang::Integer::min(int a, int b) { return a < b ? a : b; }
int java::lang::Integer::sum(int a, int b) { return a + b; }
int java::lang::Integer::hashCode(int v) { return v; }

}//namespace lang
}//namespace java
