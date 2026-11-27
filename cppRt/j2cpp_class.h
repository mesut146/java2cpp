#pragma once

//runtime helpers called from GENERATED code (the converter emits these names in
//converted .cpp files and mapper JSONs), not from hand-written sources

//Minimal java.lang.Class replacement used by the bundled mappers. Reflection is
//not implemented; class literals and Class.forName keep the Java type name.
#include <functional>
#include <string>
#include <unordered_map>

namespace j2cpp {

template <typename T>
class Class {
public:
    std::string name;

    explicit Class(const std::string &n) : name(n) {}

    //Java class literals are canonical: the same name must yield the same object
    static Class<T> *forName(const std::string &n) {
        static std::unordered_map<std::string, Class<T> *> cache;
        auto it = cache.find(n);
        if (it != cache.end()) return it->second;
        Class<T> *created = new Class<T>(n);
        cache[n] = created;
        return created;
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
