#pragma once

namespace java{
namespace util{
namespace function{

template <typename T>
class ToDoubleFunction {
public:
    virtual ~ToDoubleFunction() = default;
    virtual double applyAsDouble(T value) = 0;
};

}//namespace function
}//namespace util
}//namespace java
