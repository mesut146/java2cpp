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

    static java::lang::String* str(const char* text) {
        return new java::lang::String(new std::string(text));
    }

    static java::lang::String* orEmpty(java::lang::String* value) {
        return value ? value : str("");
    }

public:
    explicit StringJoiner(java::lang::String* delimiter)
            : delimiter_(orEmpty(delimiter)), prefix_(str("")), suffix_(str("")),
              emptyValue_(nullptr), hasEmptyValue_(false) {}

    StringJoiner(java::lang::String* delimiter, java::lang::String* prefix,
            java::lang::String* suffix)
            : delimiter_(orEmpty(delimiter)), prefix_(orEmpty(prefix)),
              suffix_(orEmpty(suffix)), emptyValue_(nullptr), hasEmptyValue_(false) {}

    StringJoiner* add(java::lang::String* value) {
        if (value) parts_.push_back(value);
        return this;
    }

    StringJoiner* add(java::lang::Object* value) {
        if (value) parts_.push_back(value->toString());
        return this;
    }

    StringJoiner* setEmptyValue(java::lang::String* value) {
        emptyValue_ = value;
        hasEmptyValue_ = true;
        return this;
    }

    StringJoiner* merge(StringJoiner* other) {
        //Java adds the other joiner's contents (without its prefix/suffixley)
        //as a single element when it is non-empty
        if (other && !other->parts_.empty()) parts_.push_back(other->value());
        return this;
    }

    int length() { return toString()->length(); }

    //delimiter-joined contents, ignoring prefix/suffix
    java::lang::String* value() {
        std::string out;
        for (size_t i = 0; i < parts_.size(); ++i) {
            if (i > 0) out += delimiter_ ? *delimiter_->utf8() : std::string();
            if (parts_[i]) out += *parts_[i]->utf8();
        }
        return new java::lang::String(new std::string(out));
    }

    java::lang::String* toString() override {
        if (parts_.empty() && hasEmptyValue_) return emptyValue_;
        std::string out = prefix_ ? *prefix_->utf8() : std::string();
        for (size_t i = 0; i < parts_.size(); ++i) {
            if (i > 0) out += delimiter_ ? *delimiter_->utf8() : std::string();
            if (parts_[i]) out += *parts_[i]->utf8();
        }
        if (suffix_) out += *suffix_->utf8();
        return new java::lang::String(new std::string(out));
    }
};

}//namespace util
}//namespace java
