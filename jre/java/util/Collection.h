#pragma once

#include <cstdint>
#include <functional>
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
    //erased element access, so equals()/hashCode() logic can work across
    //instantiations with different element types (Java's List<?>)
    virtual java::lang::Object* j2cppElementAt(int index) = 0;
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
    //erased entry test for equals(): does this map map key to an equal value?
    virtual bool j2cppEntryEquals(java::lang::Object* key, java::lang::Object* value) = 0;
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

//box an element to Object* for erased (cross-instantiation) comparisons; all
//Java generic element types map to pointers in JRE mode
template <typename E>
java::lang::Object* j2cppAsObject(E item) {
    //an array element (std::vector<T>*) is not an Object-derived pointer
    if constexpr (std::is_pointer_v<E>
            && std::is_base_of_v<java::lang::Object, std::remove_pointer_t<E>>) {
        return static_cast<java::lang::Object*>(item);
    }
    else return nullptr;
}

//null-safe element equality against the erased Object* form
template <typename E>
bool j2cppElementEquals(E a, java::lang::Object* b) {
    if constexpr (std::is_pointer_v<E>) {
        if constexpr (std::is_base_of_v<java::lang::Object, std::remove_pointer_t<E>>) {
            if (a == b) return true;
            return a && b && a->equals(b);
        }
        else {
            return static_cast<const void*>(a) == static_cast<const void*>(b);
        }
    } else {
        return false;
    }
}

//JVM-style element hashCode: null -> 0, objects -> hashCode(), bool ->
//1231/1237, other values -> std::hash
template <typename E>
int j2cppElementHash(E a) {
    if constexpr (std::is_pointer_v<E>
            && std::is_base_of_v<java::lang::Object, std::remove_pointer_t<E>>) {
        return a ? a->hashCode() : 0;
    }
    else if constexpr (std::is_pointer_v<E>) {
        return static_cast<int>(reinterpret_cast<std::uintptr_t>(a));
    }
    else if constexpr (std::is_same_v<E, bool>) return a ? 1231 : 1237;
    else return static_cast<int>(std::hash<E>{}(a));
}

template <typename E>
class Collection : public virtual java::lang::Object, public java::lang::Iterable<E>,
        public CollectionTag {
public:
    virtual bool add(E value) = 0;
    virtual bool remove(java::lang::Object* value) = 0;
    //size/isEmpty/get/clear/iterator are implemented here (not pure): a class
    //inheriting both a JRE collection and a generated Collection stub (e.g.
    //com.sun.tools.javac.util.List extends AbstractCollection and implements
    //java.util.List) would otherwise have no unique final overrider
    virtual int size() { return 0; }
    virtual bool isEmpty() { return size() == 0; }
    virtual E get(int index) { return {}; }
    virtual void clear() {}
    virtual java::util::Iterator* iterator() { return nullptr; }

protected:
    //an element may be an array (std::vector<T>*), which has no equals();
    //only a pointer to an Object-derived type supports Java equality
    static bool sameElement(E item, java::lang::Object* value) {
        if constexpr (std::is_pointer_v<E>) {
            if constexpr (std::is_base_of_v<java::lang::Object, std::remove_pointer_t<E>>) {
                return (item == nullptr && value == nullptr)
                        || (item != nullptr && item->equals(value));
            }
            else {
                return static_cast<const void*>(item) == static_cast<const void*>(value);
            }
        }
        else {
            (void) item; (void) value;
            return false;
        }
    }

public:
    virtual bool contains(java::lang::Object* value) {
        for (int i = 0; i < size(); ++i) {
            if (sameElement(get(i), value)) return true;
        }
        return false;
    }

    virtual int indexOf(java::lang::Object* value) {
        for (int i = 0; i < size(); ++i) {
            if (sameElement(get(i), value)) return i;
        }
        return -1;
    }

    virtual int lastIndexOf(java::lang::Object* value) {
        for (int i = size() - 1; i >= 0; --i) {
            if (sameElement(get(i), value)) return i;
        }
        return -1;
    }

    //java.util.Collection.removeAll/retainAll
    virtual bool removeAll(Collection<E>* values) {
        if (!values) return false;
        bool changed = false;
        for (int i = size() - 1; i >= 0; --i) {
            E item = get(i);
            if (values->contains(j2cppAsObject(item))) {
                remove(j2cppAsObject(item));
                changed = true;
            }
        }
        return changed;
    }
    virtual bool retainAll(Collection<E>* values) {
        if (!values) return false;
        bool changed = false;
        for (int i = size() - 1; i >= 0; --i) {
            E item = get(i);
            if (!values->contains(j2cppAsObject(item))) {
                remove(j2cppAsObject(item));
                changed = true;
            }
        }
        return changed;
    }

    virtual std::vector<E>* toArray(std::vector<E>* target) {
        std::vector<E>* result = target ? target : new std::vector<E>();
        result->clear();
        for (int i = 0; i < size(); ++i) result->push_back(get(i));
        return result;
    }

    //Java's Collection.toArray(): an Object[] whatever the element type
    virtual std::vector<java::lang::Object*>* toArray() {
        std::vector<java::lang::Object*>* result = new std::vector<java::lang::Object*>();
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

    //erased element access for CollectionTag (List<?>-style comparisons)
    java::lang::Object* j2cppElementAt(int index) override {
        if constexpr (std::is_pointer_v<E>) return j2cppAsObject(get(index));
        else return nullptr;
    }

    virtual bool addAll(Collection<E>* values) {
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
