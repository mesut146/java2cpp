//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/nio/file/Path.h"
#include "jre/java/io/File.h"

#include <iterator>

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
Path* Path::toAbsolutePath() {
    std::error_code ec;
    auto absolute = std::filesystem::absolute(path_, ec);
    return new Path(ec ? path_.string() : absolute.string());
}
Path* Path::subpath(int begin, int end) {
    std::filesystem::path result;
    int i = 0;
    for (auto it = path_.begin(); it != path_.end() && i < end; ++it, ++i) {
        if (i >= begin) result /= *it;
    }
    return new Path(result.string());
}
Path* Path::relativize(Path* other) {
    if (other == nullptr) return new Path(path_.string());
    return new Path(std::filesystem::relative(other->native(), path_).string());
}
Path* Path::getFileName() {
    auto name = path_.filename();
    return name.empty() ? nullptr : new Path(name.string());
}
Path* Path::resolveSibling(Path* other) {
    return new Path((path_.parent_path() / (other ? other->native() : std::filesystem::path())).string());
}
Path* Path::resolveSibling(java::lang::String* other) {
    return new Path((path_.parent_path()
            / (other ? std::filesystem::path(*other->utf8()) : std::filesystem::path())).string());
}
Path* Path::normalize() { return new Path(path_.lexically_normal().string()); }
Path* Path::toRealPath() {
    std::error_code ec;
    auto canonical = std::filesystem::weakly_canonical(path_, ec);
    return new Path(ec ? path_.lexically_normal().string() : canonical.string());
}
Path* Path::toRealPath(std::vector<LinkOption*>* options) {
    (void) options;
    return toRealPath();
}
bool Path::startsWith(Path* other) {
    if (other == nullptr) return false;
    auto p = path_.lexically_normal();
    auto o = other->native().lexically_normal();
    auto pit = p.begin();
    auto oit = o.begin();
    for (; oit != o.end(); ++oit, ++pit) {
        if (pit == p.end() || *pit != *oit) return false;
    }
    return true;
}
bool Path::startsWith(java::lang::String* other) {
    if (other == nullptr) return false;
    return startsWith(new Path(*other->utf8()));
}
FileSystem* Path::getFileSystem() { return nullptr; }
java::net::URI* Path::toUri() { return nullptr; }
int Path::compareTo(Path* other) {
    if (!other) return 1;
    return path_.string().compare(other->path_.string());
}
int Path::getNameCount() { return static_cast<int>(std::distance(path_.begin(), path_.end())); }
java::io::File* Path::toFile() { return new java::io::File(new java::lang::String(new std::string(path_.string()))); }
Path* Path::of(java::lang::String* first, std::vector<java::lang::String*>* more) {
    std::filesystem::path p = first ? std::filesystem::path(*first->utf8()) : std::filesystem::path();
    if (more) for (auto* s : *more) if (s) p /= *s->utf8();
    return new Path(p.string());
}
Path* Path::of(java::net::URI* uri) {
    (void) uri;
    return nullptr;
}
java::lang::String* java::nio::file::Path::toString()  {
    return new java::lang::String(new std::string(path_.string()));
}

}//namespace file
}//namespace nio
}//namespace java
