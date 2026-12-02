#pragma once

#include <filesystem>
#include <fstream>
#include <string>
#include <vector>
#include "jre/java/lang/Object.h"
#include "jre/java/lang/String.h"

namespace java{
namespace nio{
namespace file{
class Path;
}
}
namespace io{

class File : public virtual java::lang::Object {
    std::filesystem::path path_;
    public:

    //platform constants; Java exposes them as static fields
    inline static wchar_t separatorChar = L'/';
    inline static wchar_t pathSeparatorChar = L':';
    inline static java::lang::String* separator =
            new java::lang::String(new std::string("/"));
    inline static java::lang::String* pathSeparator =
            new java::lang::String(new std::string(":"));

    explicit File(java::lang::String* path);
    bool exists();
    bool isDirectory();
    bool isFile();
    long length();
    bool createNewFile();
    bool mkdir();
    bool mkdirs();
    java::lang::String* getPath();
    java::lang::String* getAbsolutePath();
    File* getAbsoluteFile();
    java::nio::file::Path* toPath();
    java::lang::String* getName();
    java::lang::String* getParent();
    bool renameTo(File* target);
    bool delete_renamed();
    std::vector<File*>* listFiles();
};

}//namespace io
}//namespace java
