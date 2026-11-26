#pragma once

#include <string>

namespace java{
namespace lang{

class String;
template <typename T> class Class;

class Object {
    public:

    virtual ~Object() = default;
    //JVM format: getClass().getName() + "@" + Integer.toHexString(hashCode()).
    //Declared here, defined in Object.cpp (String must be complete to build
    //the result); the dynamic name comes from the j2cppClassName hook.
    virtual String* toString();
    virtual bool equals(Object* o);
    virtual int hashCode();
    Class<Object*>* getClass();

    virtual const char* j2cppClassName() const;

    //collection toString() support; declared here and defined in Object.cpp
    //where String is complete (Collection.h cannot include String.h:
    //String.h -> stream/Stream.h -> Collection.h)
    static String* j2cppStringFromUtf8(const std::string& utf8);
    virtual void j2cppAppendTo(std::string& out);
};

}//namespace lang
}//namespace java
