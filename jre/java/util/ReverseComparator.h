#pragma once

#include "jre/java/lang/Object.h"

#include <vector>
#include "jre/java/util/Arrays.h"
#include "jre/java/util/Comparator.h"

namespace java{
namespace util{

//Collections.reverseOrder(): inverts the natural order, or the given inner
//comparator when reverseOrder(inner) is used.
template <typename T>
class ReverseComparator : public virtual Comparator<T> {
    Comparator<T>* inner_;
public:
    ReverseComparator() : inner_(nullptr) {}
    explicit ReverseComparator(Comparator<T>* inner) : inner_(inner) {}
    int compare(T a, T b) override {
        if (inner_) return inner_->compare(b, a);
        return arraydetail::compareValues(b, a);
    }
};

}//namespace util
}//namespace java
