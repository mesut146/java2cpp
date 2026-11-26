#pragma once

#include <string>
#include <type_traits>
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

//Non-template family markers. C++ generics are invariant, while Java's
//`x instanceof List<?>` matches a List of any element type. Generated code
//tests these instead of a parameterization it cannot express. They are all
//independent and share the virtual Object root, so multiple inheritance
//never creates a second Object subobject.
class CollectionTag : public virtual java::lang::Object {
public:
    virtual ~CollectionTag() = default;
    virtual int size() = 0;
    virtual bool isEmpty() = 0;
};
class ListTag : public virtual java::lang::Object {
public:
    virtual ~ListTag() = default;
    virtual int size() = 0;
    virtual bool isEmpty() = 0;
};
class SetTag : public virtual java::lang::Object {
public:
    virtual ~SetTag() = default;
    virtual int size() = 0;
    virtual bool isEmpty() = 0;
};
class QueueTag : public virtual java::lang::Object {
public:
    virtual ~QueueTag() = default;
    virtual int size() = 0;
    virtual bool isEmpty() = 0;
};
class MapTag : public virtual java::lang::Object {
public:
    virtual ~MapTag() = default;
    virtual int size() = 0;
    virtual bool isEmpty() = 0;
};

//render one collection element the way Java's AbstractCollection.toString()
//does: objects via Object::toString() ("null" for a null element), bool as
//true/false, other value types via std::to_string
template <typename E>
void j2cppAppendElement(std::string& out, E item) {
    if constexpr (std::is_pointer_v<E>) {
        if (item) item->j2cppAppendTo(out);
        else out += "null";
    } else if constexpr (std::is_same_v<E, bool>) {
        out += item ? "true" : "false";
    } else if constexpr (std::is_same_v<E, std::string>) {
        out += item;
    } else {
        out += std::to_string(item);
    }
}

template <typename E>
class Collection : public virtual java::lang::Object, public java::lang::Iterable<E>,
        public CollectionTag {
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

    //JVM AbstractCollection.toString(): "[e1, e2, ...]"
    java::lang::String* toString() override {
        std::string out = "[";
        for (int i = 0; i < size(); ++i) {
            if (i > 0) out += ", ";
            j2cppAppendElement(out, get(i));
        }
        out += "]";
        return java::lang::Object::j2cppStringFromUtf8(out);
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
