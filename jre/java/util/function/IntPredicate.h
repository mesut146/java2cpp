#pragma once

namespace java{
namespace util{
namespace function{

class IntPredicate {
public:
    virtual ~IntPredicate() = default;
    virtual bool test(int value) = 0;
};

}//namespace function
}//namespace util
}//namespace java
