#pragma once

#include <functional>
#include <string>
#include <unordered_map>
#include "jre/java/lang/Object.h"

namespace java {
namespace lang {

// Minimal Class object: class literals and Class.forName keep the Java binary
// name. Reflection is not implemented, but identity and getName work.
template <typename T>
class Class : public Object {
public:
    std::string name_;

    explicit Class(const std::string& name) : name_(name) {}

    //Java class literals are canonical: the same name must yield the same object
    static Class<T>* forName(const std::string& name) {
        static std::unordered_map<std::string, Class<T>*> cache;
        auto it = cache.find(name);
        if (it != cache.end()) return it->second;
        Class<T>* created = new Class<T>(name);
        cache[name] = created;
        return created;
    }

    std::string getName() const {
        return name_;
    }

    bool equals(Object* o) override {
        Class<T>* other = dynamic_cast<Class<T>*>(o);
        return other != nullptr && other->name_ == name_;
    }

    int hashCode() override {
        return static_cast<int>(std::hash<std::string>{}(name_) & 0x7fffffffu);
    }
};

}//namespace lang
}//namespace java
