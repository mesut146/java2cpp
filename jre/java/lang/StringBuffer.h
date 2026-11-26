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

    StringBuffer();
    explicit StringBuffer(String* s);
    StringBuffer* append(String* s);
    StringBuffer* append(const std::string& s);
    StringBuffer* append(const char* s);
    StringBuffer* append(int v);
    StringBuffer* append(long v);
    StringBuffer* append(float v);
    StringBuffer* append(double v);
    StringBuffer* append(bool v);
    StringBuffer* append(Object* o);
    template <typename T>
    StringBuffer* append(T* o) {
        return append(static_cast<Object*>(o));
    }
    StringBuffer* append(char c);
    StringBuffer* append(wchar_t c);
    StringBuffer* insert(int pos, String* s);
    StringBuffer* insert(int pos, const std::string& s);
    StringBuffer* reverse();
    StringBuffer* deleteCharAt(int pos);
    StringBuffer* delete_renamed(int start, int end);
    StringBuffer* setLength(int len);
    wchar_t charAt(int pos);
    int indexOf(String* s);
    int length();
    String* toString() override;
};

}//namespace lang
}//namespace java
