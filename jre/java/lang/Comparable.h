#pragma once

namespace java{
namespace lang{

//Java's Comparable contract. It deliberately does not derive from Object so
//that a class which already extends Object can implement it without a diamond.
template <typename T>
class Comparable {
public:
    virtual ~Comparable() = default;
    virtual int compareTo(T other) = 0;
};

}//namespace lang
}//namespace java
