#pragma once

namespace java{
namespace util{
namespace function{

template <typename T, typename U>
class BiPredicate {
public:
    virtual ~BiPredicate() = default;
    virtual bool test(T first, U second) = 0;
};

}//namespace function
}//namespace util
}//namespace java
