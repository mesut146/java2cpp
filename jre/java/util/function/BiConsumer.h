#pragma once

namespace java{
namespace util{
namespace function{

template <typename T, typename U>
class BiConsumer {
public:
    virtual ~BiConsumer() = default;
    virtual void accept(T first, U second) = 0;
};

}//namespace function
}//namespace util
}//namespace java
