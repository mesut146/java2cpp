#pragma once

#include <filesystem>
#include <fstream>
#include <sstream>
#include <string>
#include <vector>
#include "jre/java/lang/String.h"
#include "jre/java/nio/file/Path.h"
#include "jre/java/util/List.h"
#include "jre/java/util/ArrayList.h"

namespace java{
namespace io{
class InputStream;
class OutputStream;
class Writer;
}
}

namespace java{
namespace nio{
namespace file{

class OpenOption;
class LinkOption;
namespace attribute { template <typename T> class FileAttribute; class FileTime; class BasicFileAttributes; }
//the class itself comes from the generated stub; only the factory below needs it
template <typename T> class DirectoryStream;

class Files {
    public:

    static bool exists(Path* path, std::vector<LinkOption*>*);
    static Path* createDirectories(Path* path,
            std::vector<attribute::FileAttribute<java::lang::Object*>*>*);
    static Path* writeString(Path* path, java::lang::String* text,
            std::vector<OpenOption*>*);
    static java::lang::String* readString(Path* path);
    static long size(Path* path);
    static java::util::List<java::lang::String*>* readAllLines(Path* path);
    static bool deleteIfExists(Path* path);
    static bool delete_renamed(Path* path);
    static void delete_(Path* path);
    static bool isDirectory(Path* path, std::vector<LinkOption*>* options);
    static bool isSymbolicLink(Path* path);
    static bool isRegularFile(Path* path, std::vector<LinkOption*>* options);
    static Path* readSymbolicLink(Path* path);
    static attribute::FileTime* getLastModifiedTime(Path* path, std::vector<LinkOption*>* options);
    static java::io::OutputStream* newOutputStream(Path* path, std::vector<OpenOption*>* options);
    template <typename A>
    static A* readAttributes(Path* path, java::lang::Class<A>* type, std::vector<LinkOption*>* options) {
        (void) path; (void) type; (void) options;
        return nullptr;
    }
    //stream/opening family: the returned io types live in the generated stubs,
    //so the runtime library only hands out nulls; generated code is complete
    static java::io::InputStream* newInputStream(Path* path, std::vector<OpenOption*>* options);
    static java::io::Writer* newBufferedWriter(Path* path, std::vector<OpenOption*>* options);
    static DirectoryStream<Path*>* newDirectoryStream(Path* dir);
    static DirectoryStream<Path*>* newDirectoryStream(Path* dir, java::lang::String* glob);
};

}//namespace file
}//namespace nio
}//namespace java
