//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/nio/file/Files.h"
#include "jre/java/nio/file/Paths.h"

//definitions for the classes declared in jre/java/nio/file/Files.h; compiled into the
//j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace nio{
namespace file{
bool java::nio::file::Files::exists(Path* path, std::vector<LinkOption*>*) {
    return path && std::filesystem::exists(path->native());
}
Path* java::nio::file::Files::createDirectories(Path* path,
            std::vector<attribute::FileAttribute<java::lang::Object*>*>*) {
    if (path) std::filesystem::create_directories(path->native());
    return path;
}
Path* java::nio::file::Files::writeString(Path* path, java::lang::String* text,
            std::vector<OpenOption*>*) {
    if (!path) return path;
    std::ofstream out(path->native(), std::ios::binary);
    if (text) out.write(text->utf8()->data(), static_cast<std::streamsize>(text->utf8()->size()));
    return path;
}
java::lang::String* java::nio::file::Files::readString(Path* path) {
    if (!path) return new java::lang::String(new std::string());
    std::ifstream in(path->native(), std::ios::binary);
    std::ostringstream ss;
    ss << in.rdbuf();
    return new java::lang::String(new std::string(ss.str()));
}
long java::nio::file::Files::size(Path* path) {
    if (!path) return 0;
    std::error_code ec;
    return static_cast<long>(std::filesystem::file_size(path->native(), ec));
}
java::util::List<java::lang::String*>* java::nio::file::Files::readAllLines(Path* path) {
    auto* lines = new java::util::ArrayList<java::lang::String*>();
    if (!path) return lines;
    std::ifstream in(path->native());
    std::string line;
    while (std::getline(in, line)) {
        if (!line.empty() && line.back() == '\r') line.pop_back();
        lines->add(new java::lang::String(new std::string(line)));
    }
    return lines;
}
bool java::nio::file::Files::deleteIfExists(Path* path) {
    if (!path) return false;
    std::error_code ec;
    return std::filesystem::remove(path->native(), ec);
}
java::io::InputStream* java::nio::file::Files::newInputStream(Path*, std::vector<OpenOption*>*) {
    return nullptr;
}
java::io::Writer* java::nio::file::Files::newBufferedWriter(Path*, std::vector<OpenOption*>*) {
    return nullptr;
}
java::nio::file::DirectoryStream<java::nio::file::Path*>* java::nio::file::Files::newDirectoryStream(
        Path* dir) {
    return newDirectoryStream(dir, nullptr);
}
java::nio::file::DirectoryStream<java::nio::file::Path*>* java::nio::file::Files::newDirectoryStream(
        Path* dir, java::lang::String* glob) {
    auto* entries = new std::vector<Path*>();
    (void)glob;
    std::error_code ec;
    if (dir && std::filesystem::is_directory(dir->native(), ec)) {
        for (const auto& e : std::filesystem::directory_iterator(dir->native(), ec)) {
            entries->push_back(java::nio::file::Paths::get(
                    new java::lang::String(new std::string(e.path().string())), nullptr));
        }
    }
    return new DirectoryStream<Path*>(entries);
}

}//namespace file
}//namespace nio
}//namespace java
