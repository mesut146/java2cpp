#pragma once

#include "jre/java/lang/Object.h"

#include "jre/java/util/Iterator.h"

namespace java{
namespace lang{

//Java's Iterable. List/Set derive from it; forEach is provided here through
//iterator() so code typed as Iterable<T> still works.
template <typename T>
class Iterable : public virtual java::lang::Object {
public:
    virtual ~Iterable() = default;
    virtual java::util::Iterator* iterator() = 0;

    template <typename Action>
    void forEach(Action* action) {
        if (!action) return;
        java::util::Iterator* it = iterator();
        while (it && it->hasNext()) {
            action->accept(dynamic_cast<T>(it->next()));
        }
    }
};

}//namespace lang
}//namespace java
