#pragma once

#include <algorithm>
#include <vector>
#include "jre/java/util/Deque.h"

namespace java{
namespace util{

//java.util.ArrayDeque backed by a contiguous vector.
template <typename E>
class ArrayDeque : public Deque<E> {
    std::vector<E> values_;

    bool same(java::lang::Object* a, java::lang::Object* b) {
        if (!a || !b) return a == b;
        return a->equals(b);
    }

public:
    ArrayDeque() {}
    //Java's capacity hints are irrelevant to this implementation
    explicit ArrayDeque(int initialCapacity) { (void) initialCapacity; }
    explicit ArrayDeque(java::util::Collection<E>* values) {
        if (values) for (int i = 0; i < values->size(); ++i) add(values->get(i));
    }

    bool add(E value) { values_.push_back(value); return true; }
    void add(int index, E value) {
        if (index < 0) index = 0;
        if (index > static_cast<int>(values_.size())) index = static_cast<int>(values_.size());
        values_.insert(values_.begin() + index, value);
    }
    bool addAll(java::util::Collection<E>* values) {
        if (!values) return false;
        int n = values->size();
        for (int i = 0; i < n; ++i) values_.push_back(values->get(i));
        return n > 0;
    }

    void addFirst(E value) override { values_.insert(values_.begin(), value); }
    void addLast(E value) override { values_.push_back(value); }

    bool offer(E value) override { values_.push_back(value); return true; }
    bool offerFirst(E value) override { values_.insert(values_.begin(), value); return true; }
    bool offerLast(E value) override { values_.push_back(value); return true; }

    E remove() override { return removeFirst(); }
    E removeFirst() override {
        if (values_.empty()) return E();
        E value = values_.front();
        values_.erase(values_.begin());
        return value;
    }
    E removeLast() override {
        if (values_.empty()) return E();
        E value = values_.back();
        values_.pop_back();
        return value;
    }

    E poll() override { return pollFirst(); }
    E pollFirst() override {
        if (values_.empty()) return E();
        E value = values_.front();
        values_.erase(values_.begin());
        return value;
    }
    E pollLast() override {
        if (values_.empty()) return E();
        E value = values_.back();
        values_.pop_back();
        return value;
    }

    E getFirst() override { return values_.empty() ? E() : values_.front(); }
    E getLast() override { return values_.empty() ? E() : values_.back(); }

    E element() override { return getFirst(); }
    E peek() override { return peekFirst(); }
    E peekFirst() override { return values_.empty() ? E() : values_.front(); }
    E peekLast() override { return values_.empty() ? E() : values_.back(); }

    void push(E value) override { addFirst(value); }
    E pop() override { return removeFirst(); }

    bool remove(java::lang::Object* value) override {
        for (auto it = values_.begin(); it != values_.end(); ++it) {
            if (same(*it, value)) { values_.erase(it); return true; }
        }
        return false;
    }
    bool removeFirstOccurrence(java::lang::Object* value) override { return remove(value); }
    bool removeLastOccurrence(java::lang::Object* value) override {
        for (int i = static_cast<int>(values_.size()) - 1; i >= 0; --i) {
            if (same(values_[i], value)) { values_.erase(values_.begin() + i); return true; }
        }
        return false;
    }

    int size() override { return static_cast<int>(values_.size()); }
    bool isEmpty() override { return values_.empty(); }
    bool contains(java::lang::Object* value) override {
        for (E existing : values_) if (same(existing, value)) return true;
        return false;
    }
    void clear() override { values_.clear(); }

    E get(int index) override { return (index >= 0 && index < size()) ? values_[index] : E(); }
    E set(int index, E value) override {
        if (index < 0 || index >= size()) return E();
        E old = values_[index];
        values_[index] = value;
        return old;
    }
    E remove(int index) override {
        if (index < 0 || index >= size()) return E();
        E old = values_[index];
        values_.erase(values_.begin() + index);
        return old;
    }
    int indexOf(java::lang::Object* value) override {
        for (int i = 0; i < size(); ++i) if (same(values_[i], value)) return i;
        return -1;
    }
    int lastIndexOf(java::lang::Object* value) override {
        for (int i = size() - 1; i >= 0; --i) if (same(values_[i], value)) return i;
        return -1;
    }
    using java::util::Collection<E>::toArray;
    std::vector<E>* toArray(std::vector<E>* target) override {
        std::vector<E>* result = target ? target : new std::vector<E>();
        *result = values_;
        return result;
    }
    E operator[](int index) { return get(index); }

    java::util::Iterator* iterator() override { return new ListIterator<E>(this); }
    java::util::Iterator* descendingIterator() override { return new ListIterator<E>(this); }
};

}//namespace util
}//namespace java
