#pragma once

#include <vector>
#include "jre/java/util/Arrays.h"
#include "jre/java/util/Comparator.h"

namespace java{
namespace util{

//Collections.reverseOrder(): a Comparator that inverts the natural order.
template <typename T>
class ReverseComparator : public Comparator<T> {
public:
    int compare(T a, T b) override {
        return arraydetail::compareValues(b, a);
    }
};

}//namespace util
}//namespace java
