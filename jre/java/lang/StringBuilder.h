#pragma once

#include <algorithm>
#include <string>
#include "jre/java/lang/String.h"

namespace java{
namespace lang{

class StringBuilder : public virtual Object {
    std::string value_;
public:
    StringBuilder() {}
    explicit StringBuilder(String* s) { if (s) value_ = *s->utf8(); }

    StringBuilder* append(String* s) { if (s) value_ += *s->utf8(); return this; }
    StringBuilder* append(const std::string& s) { value_ += s; return this; }
    StringBuilder* append(const char* s) { if (s) value_ += s; return this; }
    StringBuilder* append(int v) { value_ += std::to_string(v); return this; }
    StringBuilder* append(long v) { value_ += std::to_string(v); return this; }
    StringBuilder* append(float v) { value_ += *String::valueOf(v)->utf8(); return this; }
    StringBuilder* append(double v) { value_ += *String::valueOf(v)->utf8(); return this; }
    StringBuilder* append(bool v) { value_ += v ? "true" : "false"; return this; }
    StringBuilder* append(Object* o) {
        return append(o ? o->toString() : new String(new std::string("null")));
    }
    //any other Java object; an exact T* match beats the pointer-to-bool
    //conversion, so Integer*/generated types print through toString()
    template <typename T>
    StringBuilder* append(T* o) {
        return append(static_cast<Object*>(o));
    }
    StringBuilder* append(char c) { value_.push_back(c); return this; }
    StringBuilder* append(wchar_t c) { value_.push_back(static_cast<char>(c)); return this; }

    StringBuilder* insert(int pos, String* s) {
        if (s) value_.insert(static_cast<size_t>(pos), *s->utf8());
        return this;
    }
    StringBuilder* insert(int pos, const std::string& s) {
        value_.insert(static_cast<size_t>(pos), s);
        return this;
    }
    StringBuilder* reverse() {
        std::reverse(value_.begin(), value_.end());
        return this;
    }
    StringBuilder* deleteCharAt(int pos) {
        if (pos >= 0 && pos < static_cast<int>(value_.size())) value_.erase(pos, 1);
        return this;
    }
    StringBuilder* delete_renamed(int start, int end) {
        if (start >= 0 && end >= start && start < static_cast<int>(value_.size())) {
            value_.erase(start, static_cast<size_t>(end - start));
        }
        return this;
    }
    StringBuilder* setLength(int len) {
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
