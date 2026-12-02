//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/lang/StringBuilder.h"

//definitions for the classes declared in jre/java/lang/StringBuilder.h; compiled into the
//j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace lang{
java::lang::StringBuilder::StringBuilder() {}
java::lang::StringBuilder::StringBuilder(String* s) { if (s) value_ = *s->utf8(); }
StringBuilder* java::lang::StringBuilder::append(String* s) { if (s) value_ += *s->utf8(); return this; }
StringBuilder* java::lang::StringBuilder::append(const std::string& s) { value_ += s; return this; }
StringBuilder* java::lang::StringBuilder::append(const char* s) { if (s) value_ += s; return this; }
StringBuilder* java::lang::StringBuilder::append(int v) { value_ += std::to_string(v); return this; }
StringBuilder* java::lang::StringBuilder::append(long v) { value_ += std::to_string(v); return this; }
StringBuilder* java::lang::StringBuilder::append(float v) { value_ += *String::valueOf(v)->utf8(); return this; }
StringBuilder* java::lang::StringBuilder::append(double v) { value_ += *String::valueOf(v)->utf8(); return this; }
StringBuilder* java::lang::StringBuilder::append(bool v) { value_ += v ? "true" : "false"; return this; }
StringBuilder* java::lang::StringBuilder::append(Object* o) {
    return append(o ? o->toString() : new String(new std::string("null")));
}
void java::lang::StringBuilder::setCharAt(int pos, wchar_t c) {
    if (pos >= 0 && pos < static_cast<int>(value_.size())) {
        value_[static_cast<size_t>(pos)] = static_cast<char>(c);
    }
}

StringBuilder* java::lang::StringBuilder::appendCodePoint(int codePoint) {
    //the buffer holds UTF-8 bytes
    if (codePoint < 0) return this;
    if (codePoint < 0x80) {
        value_.push_back(static_cast<char>(codePoint));
    }
    else if (codePoint < 0x800) {
        value_.push_back(static_cast<char>(0xC0 | (codePoint >> 6)));
        value_.push_back(static_cast<char>(0x80 | (codePoint & 0x3F)));
    }
    else if (codePoint < 0x10000) {
        value_.push_back(static_cast<char>(0xE0 | (codePoint >> 12)));
        value_.push_back(static_cast<char>(0x80 | ((codePoint >> 6) & 0x3F)));
        value_.push_back(static_cast<char>(0x80 | (codePoint & 0x3F)));
    }
    else {
        value_.push_back(static_cast<char>(0xF0 | (codePoint >> 18)));
        value_.push_back(static_cast<char>(0x80 | ((codePoint >> 12) & 0x3F)));
        value_.push_back(static_cast<char>(0x80 | ((codePoint >> 6) & 0x3F)));
        value_.push_back(static_cast<char>(0x80 | (codePoint & 0x3F)));
    }
    return this;
}

StringBuilder* java::lang::StringBuilder::append(char c) { value_.push_back(c); return this; }
StringBuilder* java::lang::StringBuilder::append(wchar_t c) { value_.push_back(static_cast<char>(c)); return this; }
StringBuilder* java::lang::StringBuilder::insert(int pos, String* s) {
    if (s) value_.insert(static_cast<size_t>(pos), *s->utf8());
    return this;
}
StringBuilder* java::lang::StringBuilder::insert(int pos, const std::string& s) {
    value_.insert(static_cast<size_t>(pos), s);
    return this;
}
StringBuilder* java::lang::StringBuilder::reverse() {
    std::reverse(value_.begin(), value_.end());
    return this;
}
StringBuilder* java::lang::StringBuilder::deleteCharAt(int pos) {
    if (pos >= 0 && pos < static_cast<int>(value_.size())) value_.erase(pos, 1);
    return this;
}
StringBuilder* java::lang::StringBuilder::delete_renamed(int start, int end) {
    if (start >= 0 && end >= start && start < static_cast<int>(value_.size())) {
        value_.erase(start, static_cast<size_t>(end - start));
    }
    return this;
}
StringBuilder* java::lang::StringBuilder::setLength(int len) {
    if (len < 0) len = 0;
    value_.resize(static_cast<size_t>(len));
    return this;
}
wchar_t java::lang::StringBuilder::charAt(int pos) {
    return (pos >= 0 && pos < static_cast<int>(value_.size()))
    ? static_cast<wchar_t>(value_[pos]) : 0;
}
int java::lang::StringBuilder::indexOf(String* s) {
    if (!s) return -1;
    auto pos = value_.find(*s->utf8());
    return pos == std::string::npos ? -1 : static_cast<int>(pos);
}
int java::lang::StringBuilder::length() { return static_cast<int>(value_.size()); }
String* java::lang::StringBuilder::toString()  { return new String(new std::string(value_)); }

}//namespace lang
}//namespace java
