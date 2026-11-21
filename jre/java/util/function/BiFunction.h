#pragma once

namespace java{
namespace util{
namespace function{

template <typename T, typename U, typename R>
class BiFunction {
public:
    virtual ~BiFunction() = default;
    virtual R apply(T first, U second) = 0;
};

}//namespace function
}//namespace util
}//namespace java
