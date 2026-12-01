#pragma once

#include "jre/java/lang/Object.h"

namespace java{
namespace util{
template <typename T> class Optional;
}
namespace lang{
namespace constant{

class ConstantDesc;

//java.lang.constant.Constable. describeConstable() is declared but not
//implemented: the runtime never resolves constants reflectively.
class Constable : public virtual java::lang::Object {
    public:
    virtual ~Constable() = default;
    virtual java::util::Optional<ConstantDesc*>* describeConstable() { return nullptr; }
};

}//namespace constant
}//namespace lang
}//namespace java
