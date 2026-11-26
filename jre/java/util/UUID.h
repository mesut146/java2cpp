#pragma once

#include <cstdio>
#include <string>
#include "jre/java/lang/String.h"
namespace java{ namespace util {
class UUID : public virtual java::lang::Object {
    std::string value_;
    public:

    explicit UUID(std::string v);
    java::lang::String* toString() override;
    static UUID* randomUUID();
};
}}
