#pragma once

#include "jre/java/lang/Object.h"

#include "jre/java/util/function/Function.h"

namespace java{
namespace util{
namespace function{

template <typename T>
class UnaryOperator : public virtual Function<T, T> {
};

}//namespace function
}//namespace util
}//namespace java
