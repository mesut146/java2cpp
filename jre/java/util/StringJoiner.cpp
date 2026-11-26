//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/util/StringJoiner.h"

//definitions for the classes declared in jre/java/util/StringJoiner.h; compiled into the
//j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace util{
java::lang::String* java::util::StringJoiner::str(const char* text) {
        return new java::lang::String(new std::string(text));
    }
java::lang::String* java::util::StringJoiner::orEmpty(java::lang::String* value) {
        return value ? value : str("");
    }
java::util::StringJoiner::StringJoiner(java::lang::String* delimiter)
            : delimiter_(orEmpty(delimiter)), prefix_(str("")), suffix_(str("")),
              emptyValue_(nullptr), hasEmptyValue_(false) {}
java::util::StringJoiner::StringJoiner(java::lang::String* delimiter, java::lang::String* prefix,
            java::lang::String* suffix)
            : delimiter_(orEmpty(delimiter)), prefix_(orEmpty(prefix)),
              suffix_(orEmpty(suffix)), emptyValue_(nullptr), hasEmptyValue_(false) {}
StringJoiner* java::util::StringJoiner::add(java::lang::String* value) {
        if (value) parts_.push_back(value);
        return this;
    }
StringJoiner* java::util::StringJoiner::add(java::lang::Object* value) {
        if (value) parts_.push_back(value->toString());
        return this;
    }
StringJoiner* java::util::StringJoiner::setEmptyValue(java::lang::String* value) {
        emptyValue_ = value;
        hasEmptyValue_ = true;
        return this;
    }
StringJoiner* java::util::StringJoiner::merge(StringJoiner* other) {
        //Java adds the other joiner's contents (without its prefix/suffixley)
        //as a single element when it is non-empty
        if (other && !other->parts_.empty()) parts_.push_back(other->value());
        return this;
    }
int java::util::StringJoiner::length() { return toString()->length(); }
java::lang::String* java::util::StringJoiner::value() {
        std::string out;
        for (size_t i = 0; i < parts_.size(); ++i) {
            if (i > 0) out += delimiter_ ? *delimiter_->utf8() : std::string();
            if (parts_[i]) out += *parts_[i]->utf8();
        }
        return new java::lang::String(new std::string(out));
    }
java::lang::String* java::util::StringJoiner::toString()  {
        if (parts_.empty() && hasEmptyValue_) return emptyValue_;
        std::string out = prefix_ ? *prefix_->utf8() : std::string();
        for (size_t i = 0; i < parts_.size(); ++i) {
            if (i > 0) out += delimiter_ ? *delimiter_->utf8() : std::string();
            if (parts_[i]) out += *parts_[i]->utf8();
        }
        if (suffix_) out += *suffix_->utf8();
        return new java::lang::String(new std::string(out));
    }

}//namespace util
}//namespace java
