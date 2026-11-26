#pragma once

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
};

}//namespace lang
}//namespace java
