#pragma once

namespace java{
namespace util{

//Java's Comparator contract. Kept independent of Object so implementing
//classes do not inherit two Object bases.
template <typename T>
class Comparator {
public:
    virtual ~Comparator() = default;
    virtual int compare(T a, T b) = 0;
};

}//namespace util
}//namespace java
