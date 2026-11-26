//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/io/File.h"

//definitions for the classes declared in jre/java/io/File.h; compiled into the
//j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace io{
java::io::File::File(java::lang::String* path)
        : path_(path ? std::filesystem::path(*path->utf8()) : std::filesystem::path()) {}
bool java::io::File::exists() { return std::filesystem::exists(path_); }
bool java::io::File::isDirectory() { return std::filesystem::is_directory(path_); }
bool java::io::File::isFile() { return std::filesystem::is_regular_file(path_); }
long java::io::File::length() {
        std::error_code ec;
        auto size = std::filesystem::file_size(path_, ec);
        return ec ? 0 : static_cast<long>(size);
    }
bool java::io::File::createNewFile() {
        std::error_code ec;
        if (std::filesystem::exists(path_, ec)) return false;
        std::ofstream out(path_);
        return static_cast<bool>(out);
    }
bool java::io::File::mkdir() {
        std::error_code ec;
        return std::filesystem::create_directory(path_, ec);
    }
bool java::io::File::mkdirs() {
        std::error_code ec;
        std::filesystem::create_directories(path_, ec);
        return std::filesystem::is_directory(path_, ec);
    }
java::lang::String* java::io::File::getPath() {
        return new java::lang::String(new std::string(path_.string()));
    }
java::lang::String* java::io::File::getAbsolutePath() {
        std::error_code ec;
        return new java::lang::String(new std::string(std::filesystem::absolute(path_, ec).string()));
    }
File* java::io::File::getAbsoluteFile() { return new File(getAbsolutePath()); }
java::lang::String* java::io::File::getName() {
        return new java::lang::String(new std::string(path_.filename().string()));
    }
java::lang::String* java::io::File::getParent() {
        return new java::lang::String(new std::string(path_.parent_path().string()));
    }
bool java::io::File::renameTo(File* target) {
        if (!target) return false;
        std::error_code ec;
        std::filesystem::rename(path_, target->path_, ec);
        return !ec;
    }
bool java::io::File::delete_renamed() {
        std::error_code ec;
        return std::filesystem::remove(path_, ec);
    }
std::vector<File*>* java::io::File::listFiles() {
        auto* result = new std::vector<File*>();
        std::error_code ec;
        for (const auto& entry : std::filesystem::directory_iterator(path_, ec)) {
            result->push_back(new File(new java::lang::String(
                    new std::string(entry.path().string()))));
        }
        return result;
    }

}//namespace io
}//namespace java
