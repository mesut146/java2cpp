#pragma once

namespace java{
namespace util{
namespace function{

class DoubleUnaryOperator {
public:
    virtual ~DoubleUnaryOperator() = default;
    virtual double applyAsDouble(double value) = 0;
};

}//namespace function
}//namespace util
}//namespace java
