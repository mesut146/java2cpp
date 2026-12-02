//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/nio/file/FileSystems.h"

namespace java{
namespace nio{
namespace file{
FileSystem* FileSystems::getDefault() { return nullptr; }
FileSystem* FileSystems::getFileSystem(java::net::URI* uri) { (void)uri; return nullptr; }
}//namespace file
}//namespace nio
}//namespace java
