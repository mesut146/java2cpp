#pragma once

#include <regex>
#include <string>
#include <vector>
#include "jre/java/lang/Object.h"
#include "jre/java/lang/String.h"

namespace java{
namespace util{
namespace regex{

//java.util.regex.Pattern/Matcher backed by std::regex. Java and C++ regex
//syntax agree for the common character classes and quantifiers.

class Matcher;

class Pattern : public virtual java::lang::Object {
    std::string source_;
    std::regex regex_;

    explicit Pattern(const std::string& source);
    public:

    static Pattern* compile(java::lang::String* regex);
    static Pattern* compile(java::lang::String* regex, int);
    Matcher* matcher(java::lang::String* input);

    static bool matches(java::lang::String* regex, java::lang::String* input);
    java::lang::String* pattern();
    static java::lang::String* quote(java::lang::String* value);
    std::vector<java::lang::String*>* split(java::lang::String* input);
    const std::regex& native() const;
};

class Matcher : public virtual java::lang::Object {
    std::string input_;
    std::regex regex_;
    //copies, so they stay valid after find()'s temporary search string dies
    std::vector<std::string> groups_;
    size_t matchStart_ = 0;
    size_t pos_ = 0;
    bool found_ = false;

    void adopt(const std::smatch& match, size_t offset);
    public:

    Matcher(const std::string& input, const std::regex& regex);
    bool find();
    bool find(int start);
    bool matches();
    bool lookingAt();
    java::lang::String* group();
    java::lang::String* group(int index);
    int groupCount();
    int start();
    int end();
    java::lang::String* replaceAll(java::lang::String* replacement);
    java::lang::String* replaceFirst(java::lang::String* replacement);
    Matcher* reset(java::lang::String* input);
    Matcher* reset();
    //java.util.regex.Matcher.quoteReplacement: escapes backslash and dollar
    static java::lang::String* quoteReplacement(java::lang::String* s);
};

inline Matcher* Pattern::matcher(java::lang::String* input) {
    return new Matcher(input ? *input->utf8() : std::string(), regex_);
}

}//namespace regex
}//namespace util
}//namespace java
