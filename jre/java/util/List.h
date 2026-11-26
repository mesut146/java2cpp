#pragma once

#include <initializer_list>
#include <vector>
#include "common.h"
#include "jre/java/lang/Object.h"
#include "jre/java/util/Collection.h"
#include "jre/java/util/Iterator.h"

namespace java{
namespace util{

template <typename E> class ArrayList;
template <typename E> class ListIterator;

template <typename E>
class List : public virtual Collection<E>, public ListTag, public QueueTag {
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
    virtual int indexOf(java::lang::Object* value) = 0;
    virtual int lastIndexOf(java::lang::Object* value) = 0;
    virtual std::vector<E>* toArray(std::vector<E>* target) override = 0;
    virtual void clear() override = 0;

    //JVM AbstractList: equality is element-wise against any List; hashCode is
    //the 31-rolling element hash
    bool equals(java::lang::Object* o) override {
        if (o == this) return true;
        auto* other = dynamic_cast<ListTag*>(o);
        auto* coll = dynamic_cast<CollectionTag*>(o);
        if (!other || !coll || other->size() != size()) return false;
        for (int i = 0; i < size(); ++i) {
            if (!j2cppElementEquals(get(i), coll->j2cppElementAt(i))) return false;
        }
        return true;
    }
    int hashCode() override {
        int h = 1;
        for (int i = 0; i < size(); ++i) h = 31 * h + j2cppElementHash(get(i));
        return h;
    }

    //defined after ListIterator so it is complete
    java::util::Iterator* iterator() override;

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
    static List<E>* of();
    template <typename First, typename... Rest>
    static List<E>* of(First first, Rest... rest) {
        List<E>* list = of();
        list->add(static_cast<E>(first));
        (list->add(static_cast<E>(rest)), ...);
        return list;
    }
    static List<E>* copyOf(Collection<E>* values);

    //defined in ArrayList.h, which knows how to build a concrete list
    List<E>* subList(int from, int to);

    //indexed access used by generic helpers such as String.join
    E operator[](int index) { return get(index); }
    E at(int index) { return get(index); }
};

//Java iterators are stateful objects; a fresh one is returned per iterator()
//call so a second for-each over the same list starts at the beginning.
template <typename E>
class ListIterator : public Iterator {
    List<E>* list_;
    int index_ = 0;
public:
    explicit ListIterator(List<E>* list) : list_(list) {}
    bool hasNext() override { return list_ != nullptr && index_ < list_->size(); }
    java::lang::Object* next() override {
        if (!hasNext()) return nullptr;
        return static_cast<java::lang::Object*>(list_->get(index_++));
    }
};

template <typename E>
java::util::Iterator* List<E>::iterator() {
    return new ListIterator<E>(this);
}

}//namespace util
}//namespace java

//of()/copyOf() need the concrete implementation
#include "jre/java/util/ArrayList.h"
