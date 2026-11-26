#pragma once

#include <string>
#include <vector>
#include "jre/java/lang/String.h"
#include "jre/java/nio/file/Path.h"

namespace java{
namespace nio{
namespace file{

class Paths {
    public:

    static Path* get(java::lang::String* first, std::vector<java::lang::String*>* more);
};

}//namespace file
}//namespace nio
}//namespace java
