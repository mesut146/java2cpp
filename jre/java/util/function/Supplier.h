#pragma once

namespace java{
namespace util{
namespace function{

template <typename T>
class Supplier {
public:
    virtual ~Supplier() = default;
    virtual T get() = 0;
};

}//namespace function
}//namespace util
}//namespace java
