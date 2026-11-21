#pragma once

namespace java{
namespace util{
namespace function{

template <typename T>
class ToIntFunction {
public:
    virtual ~ToIntFunction() = default;
    virtual int applyAsInt(T value) = 0;
};

}//namespace function
}//namespace util
}//namespace java
