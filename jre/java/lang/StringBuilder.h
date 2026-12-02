#pragma once

#include <algorithm>
#include <string>
#include "jre/java/lang/String.h"

namespace java{
namespace lang{

class StringBuilder : public virtual Object {
    std::string value_;
    public:

    StringBuilder();
    explicit StringBuilder(String* s);
    StringBuilder* append(String* s);
    StringBuilder* append(const std::string& s);
    StringBuilder* append(const char* s);
    StringBuilder* append(int v);
    StringBuilder* append(long v);
    StringBuilder* append(float v);
    StringBuilder* append(double v);
    StringBuilder* append(bool v);
    StringBuilder* append(Object* o);
    template <typename T>
    StringBuilder* append(T* o) {
        return append(static_cast<Object*>(o));
    }
    StringBuilder* append(char c);
    StringBuilder* append(wchar_t c);
    StringBuilder* appendCodePoint(int codePoint);
    void setCharAt(int pos, wchar_t c);
    StringBuilder* insert(int pos, String* s);
    StringBuilder* insert(int pos, const std::string& s);
    StringBuilder* reverse();
    StringBuilder* deleteCharAt(int pos);
    StringBuilder* delete_renamed(int start, int end);
    StringBuilder* setLength(int len);
    wchar_t charAt(int pos);
    int indexOf(String* s);
    int length();
    String* toString() override;
};

}//namespace lang
}//namespace java
