#pragma once

//Minimal java.lang.Class replacement used by the bundled mappers. Reflection is
//not implemented; class literals and Class.forName keep the Java type name.
#include <functional>
#include <string>

namespace j2cpp {

template <typename T>
class Class {
public:
    std::string name;

    explicit Class(const std::string &n) : name(n) {}

    static Class<T> *forName(const std::string &n) {
        return new Class<T>(n);
    }

    std::string *getName() {
        return new std::string(name);
    }

    std::string *toString() {
        return new std::string("class " + name);
    }

    bool equals(Class<T> *other) {
        return other != nullptr && other->name == name;
    }

    int hashCode() {
        return static_cast<int>(std::hash<std::string>{}(name) & 0x7fffffffu);
    }
};

}//namespace j2cpp
