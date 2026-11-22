#pragma once

#include <vector>
#include "jre/java/util/ArrayList.h"
#include "jre/java/util/Deque.h"
#include "jre/java/util/List.h"

namespace java{
namespace util{

//java.util.LinkedList. Generated code treats both List and Deque methods as
//available on the same object, so this one class serves both roles.
template <typename E>
class LinkedList : public Deque<E> {
    std::vector<E> values_;
    size_t cursor_ = 0;

    bool same(java::lang::Object* a, java::lang::Object* b) {
        if (!a || !b) return a == b;
        return a->equals(b);
    }

public:
    LinkedList() {}
    explicit LinkedList(java::util::Collection<E>* values) {
        if (values) for (int i = 0; i < values->size(); ++i) values_.push_back(values->get(i));
    }

    bool add(E value) override { values_.push_back(value); return true; }
    void add(int index, E value) override {
        if (index < 0) index = 0;
        if (index > static_cast<int>(values_.size())) index = static_cast<int>(values_.size());
        values_.insert(values_.begin() + index, value);
    }
    bool addAll(java::util::Collection<E>* values) override {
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
    void push(E value) override { addFirst(value); }

    int size() override { return static_cast<int>(values_.size()); }
    bool isEmpty() override { return values_.empty(); }
    E get(int index) override {
        return (index >= 0 && index < size()) ? values_[index] : E();
    }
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
    bool remove(java::lang::Object* value) override {
        for (auto it = values_.begin(); it != values_.end(); ++it) {
            if (same(*it, value)) { values_.erase(it); return true; }
        }
        return false;
    }
    E removeFirst() override { return remove(0); }
    E removeLast() override { return values_.empty() ? E() : remove(size() - 1); }
    E remove() override { return removeFirst(); }

    E poll() override { return pollFirst(); }
    E pollFirst() override { return removeFirst(); }
    E pollLast() override { return removeLast(); }

    E getFirst() override { return get(0); }
    E getLast() override { return get(size() - 1); }
    E element() override { return getFirst(); }

    E peek() override { return peekFirst(); }
    E peekFirst() override { return values_.empty() ? E() : values_.front(); }
    E peekLast() override { return values_.empty() ? E() : values_.back(); }
    E pop() override { return removeFirst(); }

    bool removeFirstOccurrence(java::lang::Object* value) override { return remove(value); }
    bool removeLastOccurrence(java::lang::Object* value) override {
        for (int i = size() - 1; i >= 0; --i) {
            if (same(values_[i], value)) { values_.erase(values_.begin() + i); return true; }
        }
        return false;
    }

    int indexOf(java::lang::Object* value) override {
        for (int i = 0; i < size(); ++i) if (same(values_[i], value)) return i;
        return -1;
    }
    int lastIndexOf(java::lang::Object* value) override {
        for (int i = size() - 1; i >= 0; --i) if (same(values_[i], value)) return i;
        return -1;
    }
    bool contains(java::lang::Object* value) override { return indexOf(value) >= 0; }
    std::vector<E>* toArray(std::vector<E>* target) override {
        std::vector<E>* result = target ? target : new std::vector<E>();
        *result = values_;
        return result;
    }
    void clear() override { values_.clear(); }
    List<E>* subList(int from, int to) {
        ArrayList<E>* result = new ArrayList<E>();
        if (from < 0) from = 0;
        if (to > size()) to = size();
        for (int i = from; i < to; ++i) result->add(values_[i]);
        return result;
    }

    java::util::Iterator* iterator() override { return this; }
    bool hasNext() override { return cursor_ < values_.size(); }
    java::lang::Object* next() override {
        return hasNext() ? static_cast<java::lang::Object*>(values_[cursor_++]) : nullptr;
    }
    java::util::Iterator* descendingIterator() override { return this; }

    E operator[](int index) { return get(index); }
    E at(int index) { return get(index); }
};

}//namespace util
}//namespace java
