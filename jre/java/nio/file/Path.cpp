//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/nio/file/Path.h"

//definitions for the classes declared in jre/java/nio/file/Path.h; compiled into the
//j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace nio{
namespace file{
java::nio::file::Path::Path(std::string value) : path_(value) {}
const std::filesystem::path& java::nio::file::Path::native() const { return path_; }
Path* java::nio::file::Path::getParent() { return new Path(path_.parent_path().string()); }
Path* java::nio::file::Path::resolve(Path* other) {
        return new Path(other ? (path_ / other->native()).string() : path_.string());
    }
Path* java::nio::file::Path::resolve(java::lang::String* other) {
        return new Path(other ? (path_ / std::filesystem::path(*other->utf8())).string() : path_.string());
    }
java::lang::String* java::nio::file::Path::toString()  {
        return new java::lang::String(new std::string(path_.string()));
    }

}//namespace file
}//namespace nio
}//namespace java
