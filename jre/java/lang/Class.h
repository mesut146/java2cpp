#pragma once

#include <functional>
#include <string>
#include <unordered_map>
#include "jre/java/lang/Object.h"
#include "jre/java/lang/String.h"

namespace java{
namespace lang{

class ClassLoader;
namespace reflect{
template <typename T> class Constructor;
class Method;
}

//Minimal Class object: class literals, getClass() and Class.forName keep the
//Java binary name. Full reflection (fields/methods/constructors) is not
//implemented.
template <typename T>
class Class : public virtual Object {
    std::string name_;

    public:
    explicit Class(const std::string& name) : name_(name) {}

    static Class<T>* forName(const std::string& name) {
        static std::unordered_map<std::string, Class<T>*> cache;
        auto it = cache.find(name);
        if (it != cache.end()) return it->second;
        Class<T>* created = new Class<T>(name);
        cache[name] = created;
        return created;
    }
    static Class<T>* forName(String* name) {
        return forName(name ? *name->utf8() : std::string());
    }
    static Class<T>* forName(String* name, bool initialize, ClassLoader* loader) {
        (void) initialize; (void) loader;
        return forName(name);
    }
    static Class<T>* forName(const std::string& name, bool initialize, ClassLoader* loader) {
        (void) initialize; (void) loader;
        return forName(name);
    }

    String* getName() {
        return new String(new std::string(name_));
    }
    String* getTypeName() { return getName(); }
    String* getCanonicalName() { return getName(); }
    String* getSimpleName() {
        size_t pos = name_.find_last_of(".$");
        return new String(new std::string(pos == std::string::npos ? name_ : name_.substr(pos + 1)));
    }

    //not real reflection; enough nearby API to compile and compare
    bool isInstance(Object* o) {
        return o && std::string(o->j2cppClassName()) == name_;
    }
    bool isAssignableFrom(Class<T>* other) {
        return other && other->name_ == name_;
    }
    bool isInterface() { return false; }
    bool isEnum() { return false; }
    bool isArray() { return false; }
    bool isPrimitive() { return false; }
    bool isAnnotation() { return false; }
    //reflection is not implemented; a class literal has no annotation data
    template <typename A>
    bool isAnnotationPresent(Class<A>* annotationClass) { (void) annotationClass; return false; }
    ClassLoader* getClassLoader() { return nullptr; }
    //reflection is not implemented; the lookup returns null and callers in
    //javac only reach it through dead reflective paths
    reflect::Method* getMethod(String* name, std::vector<Class<Object*>*>* parameterTypes) {
        (void) name; (void) parameterTypes; return nullptr;
    }
    reflect::Constructor<T>* getConstructor(std::vector<Class<Object*>*>* parameterTypes) {
        (void) parameterTypes; return nullptr;
    }
    //reflection is not implemented; the class keeps only its name
    template <typename U>
    Class<U>* asSubclass(Class<U>* clazz) {
        (void) clazz;
        return new Class<U>(name_);
    }
    bool isSynthetic() { return false; }

    //java.lang.Class.cast: dynamic downcast to this class's type argument
    template <typename U>
    U cast(Object* o) { return dynamic_cast<U>(o); }
    template <typename U>
    U cast(Object& o) { return dynamic_cast<U>(&o); }

    String* toString() override {
        return new String(new std::string("class " + name_));
    }
    bool equals(Object* o) override {
        Class<T>* other = dynamic_cast<Class<T>*>(o);
        return other != nullptr && other->name_ == name_;
    }
    int hashCode() override {
        return static_cast<int>(std::hash<std::string>{}(name_) & 0x7fffffffu);
    }
};

//java.lang.Object.getClass() is defined in Object.cpp; the dynamic class name
//comes from the virtual j2cppClassName hook that generated classes override.

}//namespace lang
}//namespace java
