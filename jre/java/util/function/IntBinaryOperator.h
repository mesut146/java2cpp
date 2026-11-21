#pragma once

namespace java{
namespace util{
namespace function{

class IntBinaryOperator {
public:
    virtual ~IntBinaryOperator() = default;
    virtual int applyAsInt(int first, int second) = 0;
};

}//namespace function
}//namespace util
}//namespace java
