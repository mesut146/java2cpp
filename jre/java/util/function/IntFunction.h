#pragma once

namespace java{
namespace util{
namespace function{

template <typename R>
class IntFunction {
public:
    virtual ~IntFunction() = default;
    virtual R apply(int value) = 0;
};

}//namespace function
}//namespace util
}//namespace java
