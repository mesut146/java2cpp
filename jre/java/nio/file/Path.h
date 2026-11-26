#pragma once

#include <filesystem>
#include <string>
#include "jre/java/lang/Object.h"
#include "jre/java/lang/String.h"

namespace java{
namespace nio{
namespace file{

class Path : public virtual java::lang::Object {
    std::filesystem::path path_;
    public:

    explicit Path(std::string value);
    const std::filesystem::path& native() const;
    Path* getParent();
    Path* resolve(Path* other);
    Path* resolve(java::lang::String* other);
    java::lang::String* toString() override;
};

}//namespace file
}//namespace nio
}//namespace java
