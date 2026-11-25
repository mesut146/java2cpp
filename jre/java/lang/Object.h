#pragma once

namespace java{
namespace lang{

class String;
template <typename T> class Class;

class Object {
public:
    virtual ~Object() = default;
    //JVM format: getClass().getName() + "@" + Integer.toHexString(hashCode()).
    //Declared here, defined at the bottom of String.h (String must be complete
    //to build the result); the dynamic name comes from the j2cppClassName hook.
    virtual String* toString();
    virtual bool equals(Object* o) { return this == o; }
    virtual int hashCode() { return static_cast<int>(reinterpret_cast<unsigned long>(this) & 0x7fffffffu); }

    //java.lang.Object.getClass is final; generated classes override the name
    //hook so reflection still sees the dynamic type. Defined in Class.h.
    Class<Object*>* getClass();

    virtual const char* j2cppClassName() const { return "java.lang.Object"; }
};

}//namespace lang
}//namespace java
