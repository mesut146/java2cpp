#pragma once

#include <algorithm>
#include <string>
#include "jre/java/lang/Object.h"
#include "jre/java/lang/String.h"

namespace java{
namespace lang{

//java.lang.StringBuffer is the synchronized sibling of StringBuilder. Keeping
//it a distinct type avoids redefining overloads in generated regex stubs.
class StringBuffer : public virtual Object {
    std::string value_;
public:
    StringBuffer() {}
    explicit StringBuffer(String* s) { if (s) value_ = *s->utf8(); }

    StringBuffer* append(String* s) { if (s) value_ += *s->utf8(); return this; }
    StringBuffer* append(const std::string& s) { value_ += s; return this; }
    StringBuffer* append(const char* s) { if (s) value_ += s; return this; }
    StringBuffer* append(int v) { value_ += std::to_string(v); return this; }
    StringBuffer* append(long v) { value_ += std::to_string(v); return this; }
    StringBuffer* append(float v) { value_ += *String::valueOf(v)->utf8(); return this; }
    StringBuffer* append(double v) { value_ += *String::valueOf(v)->utf8(); return this; }
    StringBuffer* append(bool v) { value_ += v ? "true" : "false"; return this; }
    StringBuffer* append(Object* o) {
        return append(o ? o->toString() : new String(new std::string("null")));
    }
    template <typename T>
    StringBuffer* append(T* o) {
        return append(static_cast<Object*>(o));
    }
    StringBuffer* append(char c) { value_.push_back(c); return this; }
    StringBuffer* append(wchar_t c) { value_.push_back(static_cast<char>(c)); return this; }

    StringBuffer* insert(int pos, String* s) {
        if (s) value_.insert(static_cast<size_t>(pos), *s->utf8());
        return this;
    }
    StringBuffer* insert(int pos, const std::string& s) {
        value_.insert(static_cast<size_t>(pos), s);
        return this;
    }
    StringBuffer* reverse() {
        std::reverse(value_.begin(), value_.end());
        return this;
    }
    StringBuffer* deleteCharAt(int pos) {
        if (pos >= 0 && pos < static_cast<int>(value_.size())) value_.erase(pos, 1);
        return this;
    }
    StringBuffer* delete_renamed(int start, int end) {
        if (start >= 0 && end >= start && start < static_cast<int>(value_.size())) {
            value_.erase(start, static_cast<size_t>(end - start));
        }
        return this;
    }
    StringBuffer* setLength(int len) {
        if (len < 0) len = 0;
        value_.resize(static_cast<size_t>(len));
        return this;
    }
    wchar_t charAt(int pos) {
        return (pos >= 0 && pos < static_cast<int>(value_.size()))
                ? static_cast<wchar_t>(value_[pos]) : 0;
    }
    int indexOf(String* s) {
        if (!s) return -1;
        auto pos = value_.find(*s->utf8());
        return pos == std::string::npos ? -1 : static_cast<int>(pos);
    }

    int length() { return static_cast<int>(value_.size()); }
    String* toString() override { return new String(new std::string(value_)); }
};

}//namespace lang
}//namespace java
