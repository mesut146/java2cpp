#pragma once

#include <vector>
#include "common.h"
#include "jre/java/lang/Iterable.h"
#include "jre/java/lang/Object.h"
#include "jre/java/util/Iterator.h"

namespace java{
namespace util{
namespace stream{
template <typename T> class Stream;
}
}
}

namespace java{
namespace util{

template <typename E>
class Collection : public java::lang::Object, public java::lang::Iterable<E> {
public:
    virtual bool add(E value) = 0;
    virtual bool remove(java::lang::Object* value) = 0;
    virtual int size() = 0;
    virtual bool isEmpty() = 0;
    virtual E get(int index) = 0;
    virtual void clear() = 0;
    virtual java::util::Iterator* iterator() override = 0;

    virtual bool contains(java::lang::Object* value) {
        for (int i = 0; i < size(); ++i) {
            E item = get(i);
            if (item == value || (item && value && item->equals(value))) return true;
        }
        return false;
    }

    virtual int indexOf(java::lang::Object* value) {
        for (int i = 0; i < size(); ++i) {
            E item = get(i);
            if (item == value || (item && value && item->equals(value))) return i;
        }
        return -1;
    }

    virtual int lastIndexOf(java::lang::Object* value) {
        for (int i = size() - 1; i >= 0; --i) {
            E item = get(i);
            if (item == value || (item && value && item->equals(value))) return i;
        }
        return -1;
    }

    virtual std::vector<E>* toArray(std::vector<E>* target) {
        std::vector<E>* result = target ? target : new std::vector<E>();
        result->clear();
        for (int i = 0; i < size(); ++i) result->push_back(get(i));
        return result;
    }

    bool addAll(Collection<E>* values) {
        if (!values) return false;
        bool changed = false;
        for (int i = 0; i < values->size(); ++i) changed |= add(values->get(i));
        return changed;
    }

    template <typename Action>
    void forEach(Action* action) {
        if (!action) return;
        for (int i = 0; i < size(); ++i) action->accept(get(i));
    }

    //java.util.Collection.stream(); the Stream header includes this one, so
    //the body is only instantiated once Stream<T> is complete at the call site
    stream::Stream<E>* stream() {
        auto* values = new std::vector<E>();
        for (int i = 0; i < size(); ++i) values->push_back(get(i));
        return new stream::Stream<E>(values);
    }

    template <typename Predicate>
    bool removeIf(Predicate* predicate) {
        if (!predicate) return false;
        std::vector<E> keep;
        bool removed = false;
        for (int i = 0; i < size(); ++i) {
            E value = get(i);
            if (predicate->test(value)) removed = true;
            else keep.push_back(value);
        }
        if (!removed) return false;
        clear();
        for (E value : keep) add(value);
        return true;
    }
};

}//namespace util
}//namespace java
