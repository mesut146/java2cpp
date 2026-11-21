#pragma once

namespace java{
namespace util{
namespace function{

template <typename T, typename R>
class Function {
public:
    virtual ~Function() = default;
    virtual R apply(T value) = 0;
};

}//namespace function
}//namespace util
}//namespace java
