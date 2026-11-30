#pragma once

#include "jre/java/lang/Object.h"

#include "jre/java/util/List.h"

namespace java{
namespace util{

//java.util.Queue. In this runtime the queue contract builds on List so the
//concrete classes need only one set of container primitives.
template <typename E>
class Queue : public virtual List<E> {
public:
    virtual bool offer(E value) = 0;
    virtual E poll() = 0;
    virtual E peek() = 0;

    //Queue.remove() has no index argument; keep the inherited overloads visible
    using Collection<E>::remove;
    virtual E remove() = 0;
    virtual E element() = 0;
};

}//namespace util
}//namespace java
