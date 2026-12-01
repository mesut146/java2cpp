#pragma once

#include "jre/java/util/HashSet.h"

namespace java{
namespace util{

//LinkedHashSet preserves insertion order; HashSet is already linear and does.
template <typename E>
class LinkedHashSet : public HashSet<E> {
public:
    LinkedHashSet() : HashSet<E>() {}
    explicit LinkedHashSet(int initialCapacity) : HashSet<E>(initialCapacity) {}
    explicit LinkedHashSet(Collection<E>* values) : HashSet<E>() {
        if (values) for (int i = 0; i < values->size(); ++i) this->add(values->get(i));
    }
};

}//namespace util
}//namespace java
