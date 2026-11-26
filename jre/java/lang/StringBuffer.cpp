//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/lang/StringBuffer.h"

//definitions for the classes declared in jre/java/lang/StringBuffer.h; compiled into the
//j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace lang{
java::lang::StringBuffer::StringBuffer() {}
java::lang::StringBuffer::StringBuffer(String* s) { if (s) value_ = *s->utf8(); }
StringBuffer* java::lang::StringBuffer::append(String* s) { if (s) value_ += *s->utf8(); return this; }
StringBuffer* java::lang::StringBuffer::append(const std::string& s) { value_ += s; return this; }
StringBuffer* java::lang::StringBuffer::append(const char* s) { if (s) value_ += s; return this; }
StringBuffer* java::lang::StringBuffer::append(int v) { value_ += std::to_string(v); return this; }
StringBuffer* java::lang::StringBuffer::append(long v) { value_ += std::to_string(v); return this; }
StringBuffer* java::lang::StringBuffer::append(float v) { value_ += *String::valueOf(v)->utf8(); return this; }
StringBuffer* java::lang::StringBuffer::append(double v) { value_ += *String::valueOf(v)->utf8(); return this; }
StringBuffer* java::lang::StringBuffer::append(bool v) { value_ += v ? "true" : "false"; return this; }
StringBuffer* java::lang::StringBuffer::append(Object* o) {
        return append(o ? o->toString() : new String(new std::string("null")));
    }
StringBuffer* java::lang::StringBuffer::append(char c) { value_.push_back(c); return this; }
StringBuffer* java::lang::StringBuffer::append(wchar_t c) { value_.push_back(static_cast<char>(c)); return this; }
StringBuffer* java::lang::StringBuffer::insert(int pos, String* s) {
        if (s) value_.insert(static_cast<size_t>(pos), *s->utf8());
        return this;
    }
StringBuffer* java::lang::StringBuffer::insert(int pos, const std::string& s) {
        value_.insert(static_cast<size_t>(pos), s);
        return this;
    }
StringBuffer* java::lang::StringBuffer::reverse() {
        std::reverse(value_.begin(), value_.end());
        return this;
    }
StringBuffer* java::lang::StringBuffer::deleteCharAt(int pos) {
        if (pos >= 0 && pos < static_cast<int>(value_.size())) value_.erase(pos, 1);
        return this;
    }
StringBuffer* java::lang::StringBuffer::delete_renamed(int start, int end) {
        if (start >= 0 && end >= start && start < static_cast<int>(value_.size())) {
            value_.erase(start, static_cast<size_t>(end - start));
        }
        return this;
    }
StringBuffer* java::lang::StringBuffer::setLength(int len) {
        if (len < 0) len = 0;
        value_.resize(static_cast<size_t>(len));
        return this;
    }
wchar_t java::lang::StringBuffer::charAt(int pos) {
        return (pos >= 0 && pos < static_cast<int>(value_.size()))
                ? static_cast<wchar_t>(value_[pos]) : 0;
    }
int java::lang::StringBuffer::indexOf(String* s) {
        if (!s) return -1;
        auto pos = value_.find(*s->utf8());
        return pos == std::string::npos ? -1 : static_cast<int>(pos);
    }
int java::lang::StringBuffer::length() { return static_cast<int>(value_.size()); }
String* java::lang::StringBuffer::toString()  { return new String(new std::string(value_)); }

}//namespace lang
}//namespace java
