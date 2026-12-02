#pragma once

#include "jre/java/lang/Object.h"
#include "jre/java/lang/String.h"

namespace java{
namespace net{ class URI; }
namespace nio{
namespace file{

class FileSystem;
class Path;

class FileSystems {
public:
    static FileSystem* getDefault();
    static FileSystem* getFileSystem(java::net::URI* uri);
};

}//namespace file
}//namespace nio
}//namespace java
