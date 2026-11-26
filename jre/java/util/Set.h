#pragma once

#include <vector>
#include "common.h"
#include "jre/java/lang/Object.h"
#include "jre/java/util/Collection.h"
#include "jre/java/util/Iterator.h"

namespace java{
namespace util{

template <typename E> class SetIterator;

template <typename E>
class Set : public virtual Collection<E>, public SetTag {
public:
    bool add(E value) override = 0;
    bool remove(java::lang::Object* value) override = 0;
    bool contains(java::lang::Object* value) override = 0;
    E get(int index) override = 0;
    int size() override = 0;
    bool isEmpty() override = 0;
    void clear() override = 0;

    //a fresh iterator per call, so repeating for-each starts from the beginning
    java::util::Iterator* iterator() override { return new SetIterator<E>(this); }

    //JVM AbstractSet: equality against any Set with the same elements
    //(order-independent); hashCode is the sum of the element hashCodes
    bool equals(java::lang::Object* o) override {
        if (o == this) return true;
        auto* st = dynamic_cast<SetTag*>(o);
        auto* coll = dynamic_cast<CollectionTag*>(o);
        if (!st || !coll || st->size() != size()) return false;
        for (int i = 0; i < size(); ++i) {
            java::lang::Object* e = this->j2cppElementAt(i);
            bool found = false;
            for (int j = 0; j < st->size() && !found; ++j) {
                found = j2cppElementEquals(e, coll->j2cppElementAt(j));
            }
            if (!found) return false;
        }
        return true;
    }
    int hashCode() override {
        int h = 0;
        for (int i = 0; i < size(); ++i) h += j2cppElementHash(get(i));
        return h;
    }

    E operator[](int index) { return get(index); }
    E at(int index) { return get(index); }

    //Java 9 Set.of/copyOf; defined out of line in HashSet.h
    template <typename... Args>
    static Set<E>* of(Args... args);
    static Set<E>* copyOf(Collection<E>* values);
};

//indexes through Set::get(), which every concrete set implements
template <typename E>
class SetIterator : public Iterator {
    Set<E>* set_;
    int index_ = 0;
public:
    explicit SetIterator(Set<E>* set) : set_(set) {}
    bool hasNext() override { return set_ != nullptr && index_ < set_->size(); }
    java::lang::Object* next() override {
        if (!hasNext()) return nullptr;
        return static_cast<java::lang::Object*>(set_->get(index_++));
    }
};

}//namespace util
}//namespace java

//Set::of/copyOf are defined in HashSet.h
#include "jre/java/util/HashSet.h"
