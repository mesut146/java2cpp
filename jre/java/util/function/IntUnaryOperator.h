#pragma once

namespace java{
namespace util{
namespace function{

class IntUnaryOperator {
public:
    virtual ~IntUnaryOperator() = default;
    virtual int applyAsInt(int value) = 0;
};

}//namespace function
}//namespace util
}//namespace java
