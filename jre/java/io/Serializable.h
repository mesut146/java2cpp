#pragma once

#include "jre/java/lang/Object.h"

namespace java{
namespace io{

//java.io.Serializable is a marker interface: it has no members at all.
class Serializable : public virtual java::lang::Object {
    public:
    virtual ~Serializable() = default;
};

}//namespace io
}//namespace java
