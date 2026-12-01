#pragma once

#include "jre/java/lang/constant/Constable.h"

namespace java{
namespace lang{
namespace constant{

//java.lang.constant.ConstantDesc extends Constable. The edge is virtual so a
//generated class that implements both interfaces still has one Constable base.
class ConstantDesc : public virtual Constable {
    public:
    virtual ~ConstantDesc() = default;
};

}//namespace constant
}//namespace lang
}//namespace java
