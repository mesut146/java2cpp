//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/nio/file/Paths.h"

//definitions for the classes declared in jre/java/nio/file/Paths.h; compiled into the
//j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace nio{
namespace file{
Path* java::nio::file::Paths::get(java::lang::String* first, std::vector<java::lang::String*>* more) {
        std::string value = first ? *first->utf8() : std::string();
        if (more) for (java::lang::String* part : *more) {
            if (!part) continue;
            if (!value.empty() && value.back() != '/') value += '/';
            value += *part->utf8();
        }
        return new Path(value);
    }

}//namespace file
}//namespace nio
}//namespace java
