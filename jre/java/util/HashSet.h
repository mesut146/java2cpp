#pragma once

#include <vector>
#include "jre/java/util/Set.h"

namespace java{
namespace util{

template <typename E>
class HashSet : public Set<E> {
    std::vector<E> values_;
    bool same(java::lang::Object* a, java::lang::Object* b) {
        if (!a || !b) return a == b;
        return a->equals(b);
    }
public:
    HashSet() {}
    //Java's capacity hints are irrelevant to this implementation
    explicit HashSet(int initialCapacity) { (void) initialCapacity; }
    explicit HashSet(Collection<E>* values) {
        if (values) for (int i = 0; i < values->size(); ++i) add(values->get(i));
    }
    bool add(E value) override {
        for (E existing : values_) if (same(existing, value)) return false;
        values_.push_back(value);
        return true;
    }
    bool remove(java::lang::Object* value) override {
        for (auto it = values_.begin(); it != values_.end(); ++it) {
            if (same(*it, value)) { values_.erase(it); return true; }
        }
        return false;
    }
    bool contains(java::lang::Object* value) override {
        for (E existing : values_) if (same(existing, value)) return true;
        return false;
    }
    E get(int index) override {
        return (index >= 0 && index < static_cast<int>(values_.size())) ? values_[index] : E();
    }
    int size() override { return static_cast<int>(values_.size()); }
    bool isEmpty() override { return values_.empty(); }
    void clear() override { values_.clear(); }
    java::util::Iterator* iterator() override { return new SetIterator<E>(this); }
};

}//namespace util
}//namespace java

namespace java{
namespace util{

template <typename E>
template <typename... Args>
Set<E>* Set<E>::of(Args... args) {
    Set<E>* set = new HashSet<E>();
    (set->add(static_cast<E>(args)), ...);
    return set;
}

template <typename E>
Set<E>* Set<E>::copyOf(Collection<E>* values) {
    Set<E>* set = new HashSet<E>();
    if (values) {
        for (int i = 0; i < values->size(); ++i) set->add(values->get(i));
    }
    return set;
}

}//namespace util
}//namespace java
