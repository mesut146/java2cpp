#pragma once

#include "common.h"
#include "jre/java/lang/Object.h"

namespace javax{
namespace annotation{
namespace processing{

//Only needed as a named type: Processor.getCompletions() returns
//Iterable<? extends Completion>, so the stub for Processor has to be able to
//declare Completion before any implementation exists.
class Completion : public virtual java::lang::Object {
public:
    virtual ~Completion() = default;
};

}//namespace processing
}//namespace annotation
}//namespace javax
