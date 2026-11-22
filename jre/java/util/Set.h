#pragma once

#include "common.h"
#include "jre/java/lang/Object.h"
#include "jre/java/util/Collection.h"
#include "jre/java/util/Iterator.h"

namespace java{
namespace util{

template <typename E>
class Set : public Collection<E>, public Iterator {
    size_t cursor_ = 0;
public:
    bool add(E value) override = 0;
    bool remove(java::lang::Object* value) override = 0;
    bool contains(java::lang::Object* value) override = 0;
    E get(int index) override = 0;
    int size() override = 0;
    bool isEmpty() override = 0;
    void clear() override = 0;

    java::util::Iterator* iterator() override { return this; }
    bool hasNext() override { return cursor_ < static_cast<size_t>(size()); }
    java::lang::Object* next() override {
        return hasNext() ? static_cast<java::lang::Object*>(get(static_cast<int>(cursor_++))) : nullptr;
    }

    E operator[](int index) { return get(index); }
    E at(int index) { return get(index); }

    //Java 9 Set.of/copyOf; defined out of line in HashSet.h
    template <typename... Args>
    static Set<E>* of(Args... args);
    static Set<E>* copyOf(Collection<E>* values);
};

}//namespace util
}//namespace java

//Set::of/copyOf are defined in HashSet.h
#include "jre/java/util/HashSet.h"
