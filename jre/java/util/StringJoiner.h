#pragma once

#include <string>
#include <vector>
#include "jre/java/lang/Object.h"
#include "jre/java/lang/String.h"

namespace java{
namespace util{

//java.util.StringJoiner.
class StringJoiner : public virtual java::lang::Object {
    java::lang::String* delimiter_;
    java::lang::String* prefix_;
    java::lang::String* suffix_;
    java::lang::String* emptyValue_;
    std::vector<java::lang::String*> parts_;
    bool hasEmptyValue_;

    static java::lang::String* str(const char* text);
    static java::lang::String* orEmpty(java::lang::String* value);
    public:

    explicit StringJoiner(java::lang::String* delimiter);
    StringJoiner(java::lang::String* delimiter, java::lang::String* prefix,
            java::lang::String* suffix);
    StringJoiner* add(java::lang::String* value);
    StringJoiner* add(java::lang::Object* value);
    StringJoiner* setEmptyValue(java::lang::String* value);
    StringJoiner* merge(StringJoiner* other);
    int length();
    java::lang::String* value();
    java::lang::String* toString() override;
};

}//namespace util
}//namespace java
