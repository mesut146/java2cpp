#pragma once

namespace java{
namespace util{
namespace function{

class LongUnaryOperator {
public:
    virtual ~LongUnaryOperator() = default;
    virtual long applyAsLong(long value) = 0;
};

}//namespace function
}//namespace util
}//namespace java
