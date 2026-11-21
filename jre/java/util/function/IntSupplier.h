#pragma once

namespace java{
namespace util{
namespace function{

class IntSupplier {
public:
    virtual ~IntSupplier() = default;
    virtual int getAsInt() = 0;
};

}//namespace function
}//namespace util
}//namespace java
