#pragma once

#include "jre/java/lang/Object.h"

#include "jre/java/util/function/BiFunction.h"

namespace java{
namespace util{
namespace function{

template <typename T>
class BinaryOperator : public virtual BiFunction<T, T, T> {
};

}//namespace function
}//namespace util
}//namespace java
