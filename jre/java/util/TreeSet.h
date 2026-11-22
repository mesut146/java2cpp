#pragma once

#include <algorithm>
#include <vector>
#include "jre/java/util/Arrays.h"
#include "jre/java/util/Comparator.h"

namespace java{
namespace util{

//java.util.TreeSet backed by a sorted vector.
template <typename E>
class TreeSet : public Set<E> {
    std::vector<E> values_;
    size_t cursor_ = 0;

    bool same(java::lang::Object* a, java::lang::Object* b) {
        if (a == nullptr || b == nullptr) return a == b;
        return a->equals(b);
    }

    int compare(E a, E b) {
        if (comparator_) return comparator_->compare(a, b);
        return arraydetail::compareValues(a, b);
    }

    Comparator<E>* comparator_ = nullptr;

public:
    TreeSet() {}

    bool add(E value) override {
        for (auto& existing : values_) {
            if (compare(existing, value) == 0) return false;
        }
        values_.push_back(value);
        std::stable_sort(values_.begin(), values_.end(),
                [this](E a, E b) { return compare(a, b) < 0; });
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
        return (index >= 0 && index < size()) ? values_[index] : E();
    }
    int size() override { return static_cast<int>(values_.size()); }
    bool isEmpty() override { return values_.empty(); }
    void clear() override { values_.clear(); }

    bool hasNext() override { return cursor_ < values_.size(); }
    java::lang::Object* next() override {
        return hasNext() ? static_cast<java::lang::Object*>(values_[cursor_++]) : nullptr;
    }

    E operator[](int index) { return get(index); }
};

}//namespace util
}//namespace java
