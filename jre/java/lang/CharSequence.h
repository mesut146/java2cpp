#pragma once

#include <string>
#include "jre/java/lang/Object.h"

namespace java{
namespace lang{

//java.lang.CharSequence. Concrete default bodies so a generated class that
//implements the interface but overrides only part of it is not left abstract
//(the same policy the generated classpath stubs use).
class CharSequence : public virtual Object {
    public:
    virtual ~CharSequence() = default;

    virtual int length() { return 0; }
    virtual wchar_t charAt(int) { return 0; }
    virtual CharSequence* subSequence(int, int) { return this; }

    virtual bool isEmpty() { return length() == 0; }
};

}//namespace lang
}//namespace java
