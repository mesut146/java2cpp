#pragma once

namespace java{
namespace util{
namespace function{

template <typename T>
class Predicate {
public:
    virtual ~Predicate() = default;
    virtual bool test(T value) = 0;
};

}//namespace function
}//namespace util
}//namespace java
