#pragma once

namespace java{
namespace util{
namespace function{

class IntConsumer {
public:
    virtual ~IntConsumer() = default;
    virtual void accept(int value) = 0;
};

}//namespace function
}//namespace util
}//namespace java
