#pragma once

#include <filesystem>
#include <string>
#include "jre/java/lang/Object.h"
#include "jre/java/lang/String.h"

namespace java{
namespace io{
class File;
}
namespace net{
class URI;
}
namespace nio{
namespace file{

class FileSystem;
class LinkOption;

class Path : public virtual java::lang::Object {
    std::filesystem::path path_;
    public:

    explicit Path(std::string value);
    const std::filesystem::path& native() const;
    Path* getParent();
    Path* resolve(Path* other);
    Path* resolve(java::lang::String* other);
    Path* getFileName();
    Path* relativize(Path* other);
    Path* toAbsolutePath();
    Path* subpath(int begin, int end);
    Path* resolveSibling(Path* other);
    Path* resolveSibling(java::lang::String* other);
    Path* normalize();
    Path* toRealPath();
    Path* toRealPath(std::vector<LinkOption*>* options);
    bool startsWith(Path* other);
    bool startsWith(java::lang::String* other);
    //the filesystem and URI types are generated stubs, so these stay
    //incomplete here and return null in the runtime
    FileSystem* getFileSystem();
    java::net::URI* toUri();
    int getNameCount();
    int compareTo(Path* other);
    java::io::File* toFile();
    static Path* of(java::lang::String* first, std::vector<java::lang::String*>* more);
    static Path* of(java::net::URI* uri);
    java::lang::String* toString() override;
};

}//namespace file
}//namespace nio
}//namespace java
