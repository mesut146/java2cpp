#pragma once

#include <vector>
#include "common.h"
#include "jre/java/lang/Object.h"
#include "jre/java/util/Collection.h"
#include "jre/java/util/Iterator.h"

namespace java{
namespace util{

template <typename E> class ArrayList;

template <typename E>
class List : public Collection<E>, public Iterator {
    size_t cursor_ = 0;
public:
    virtual bool add(E value) override = 0;
    virtual void add(int index, E value) = 0;
    virtual bool addAll(Collection<E>* values) = 0;
    virtual int size() override = 0;
    virtual bool isEmpty() override = 0;

    virtual E get(int index) override = 0;
    virtual E set(int index, E value) = 0;
    virtual E remove(int index) = 0;
    virtual bool remove(java::lang::Object* value) override = 0;

    virtual bool contains(java::lang::Object* value) override {
        return indexOf(value) >= 0;
    }
    virtual int indexOf(java::lang::Object* value) override = 0;
    virtual int lastIndexOf(java::lang::Object* value) override = 0;
    virtual std::vector<E>* toArray(std::vector<E>* target) override = 0;
    virtual void clear() override = 0;
    virtual java::util::Iterator* iterator() override { return this; }

    //default methods; templated so generated lambdas with narrowed
    //parameters still bind (Comparator<? super E>, UnaryOperator<E>)
    template <typename Comparator>
    void sort(Comparator* comparator) {
        if (!comparator) return;
        for (int i = 1; i < size(); ++i) {
            for (int j = i; j > 0 && comparator->compare(get(j - 1), get(j)) > 0; --j) {
                E tmp = get(j);
                set(j, get(j - 1));
                set(j - 1, tmp);
            }
        }
    }

    template <typename Operator>
    void replaceAll(Operator* op) {
        if (!op) return;
        for (int i = 0; i < size(); ++i) set(i, op->apply(get(i)));
    }

    //Java 9 List.of/copyOf; defined in ArrayList.h where ArrayList is complete
    template <typename... Args>
    static List<E>* of(Args... args) {
        List<E>* list = new ArrayList<E>();
        (list->add(static_cast<E>(args)), ...);
        return list;
    }
    static List<E>* copyOf(Collection<E>* values);

    //defined in ArrayList.h, which knows how to build a concrete list
    List<E>* subList(int from, int to);

    bool hasNext() override { return cursor_ < static_cast<size_t>(size()); }
    java::lang::Object* next() override {
        return hasNext() ? static_cast<java::lang::Object*>(get(static_cast<int>(cursor_++))) : nullptr;
    }

    //indexed access used by generic helpers such as String.join
    E operator[](int index) { return get(index); }
    E at(int index) { return get(index); }
};

}//namespace util
}//namespace java

//of()/copyOf() need the concrete implementation
#include "jre/java/util/ArrayList.h"
