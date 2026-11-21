#pragma once

namespace java{
namespace util{
namespace function{

template <typename T>
class Consumer {
public:
    virtual ~Consumer() = default;
    virtual void accept(T value) = 0;
};

}//namespace function
}//namespace util
}//namespace java
