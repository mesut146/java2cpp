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
class Writer;
}
}

namespace java{
namespace nio{
namespace file{

class OpenOption;
class LinkOption;
namespace attribute { template <typename T> class FileAttribute; }

//Minimal java.nio.DirectoryStream: generated code iterates the stream and
//closes it; the entries themselves are produced by the caller's loop body.
template <typename T>
class DirectoryStream : public virtual java::lang::Object {
    std::vector<T>* entries_ = nullptr;
    public:
    DirectoryStream() {}
    explicit DirectoryStream(std::vector<T>* entries) : entries_(entries) {}
    java::util::Iterator* iterator() {
        if (!entries_) return (new java::util::ArrayList<T>())->iterator();
        return entries_->iterator();
    }
    void close() {}
};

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
