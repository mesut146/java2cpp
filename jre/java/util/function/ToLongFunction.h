#pragma once

namespace java{
namespace util{
namespace function{

template <typename T>
class ToLongFunction {
public:
    virtual ~ToLongFunction() = default;
    virtual long applyAsLong(T value) = 0;
};

}//namespace function
}//namespace util
}//namespace java
