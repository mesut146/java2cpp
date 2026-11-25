#pragma once

#include "jre/java/lang/Object.h"

#include "jre/java/util/Queue.h"

namespace java{
namespace util{

//java.util.Deque: a double-ended Queue.
template <typename E>
class Deque : public virtual Queue<E> {
public:
    virtual void addFirst(E value) = 0;
    virtual void addLast(E value) = 0;

    virtual bool offerFirst(E value) = 0;
    virtual bool offerLast(E value) = 0;

    virtual E removeFirst() = 0;
    virtual E removeLast() = 0;

    virtual E pollFirst() = 0;
    virtual E pollLast() = 0;

    virtual E getFirst() = 0;
    virtual E getLast() = 0;

    virtual E peekFirst() = 0;
    virtual E peekLast() = 0;

    virtual void push(E value) = 0;
    virtual E pop() = 0;

    virtual bool removeFirstOccurrence(java::lang::Object* value) = 0;
    virtual bool removeLastOccurrence(java::lang::Object* value) = 0;

    virtual java::util::Iterator* descendingIterator() = 0;
};

}//namespace util
}//namespace java
