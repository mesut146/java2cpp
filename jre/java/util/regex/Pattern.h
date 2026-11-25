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

    explicit Pattern(const std::string& source)
            : source_(source), regex_(source) {}

public:
    static Pattern* compile(java::lang::String* regex) {
        return new Pattern(regex ? *regex->utf8() : std::string());
    }
    static Pattern* compile(java::lang::String* regex, int) {
        return compile(regex);
    }

    Matcher* matcher(java::lang::String* input);

    static bool matches(java::lang::String* regex, java::lang::String* input) {
        if (!regex || !input) return false;
        try {
            return std::regex_match(*input->utf8(), std::regex(*regex->utf8()));
        }
        catch (const std::regex_error&) {
            return false;
        }
    }

    java::lang::String* pattern() {
        return new java::lang::String(new std::string(source_));
    }

    static java::lang::String* quote(java::lang::String* value) {
        std::string out;
        std::string text = value ? *value->utf8() : std::string();
        for (char c : text) {
            if (std::string("\\^$.|?*+()[]{}").find(c) != std::string::npos) {
                out += '\\';
            }
            out += c;
        }
        return new java::lang::String(new std::string(out));
    }

    std::vector<java::lang::String*>* split(java::lang::String* input) {
        auto* result = new std::vector<java::lang::String*>();
        if (!input) {
            result->push_back(new java::lang::String(new std::string()));
            return result;
        }
        std::string text = *input->utf8();
        try {
            std::sregex_token_iterator it(text.begin(), text.end(), regex_, -1);
            std::sregex_token_iterator end;
            for (; it != end; ++it) {
                result->push_back(new java::lang::String(new std::string(*it)));
            }
        }
        catch (const std::regex_error&) {
            result->push_back(input);
        }
        return result;
    }

    const std::regex& native() const { return regex_; }
};

class Matcher : public virtual java::lang::Object {
    std::string input_;
    std::regex regex_;
    //copies, so they stay valid after find()'s temporary search string dies
    std::vector<std::string> groups_;
    size_t matchStart_ = 0;
    size_t pos_ = 0;
    bool found_ = false;

    void adopt(const std::smatch& match, size_t offset) {
        groups_.clear();
        for (size_t i = 0; i < match.size(); ++i) {
            groups_.push_back(match[i].matched ? match.str(i) : std::string());
        }
        matchStart_ = offset + static_cast<size_t>(match.position(0));
    }

public:
    Matcher(const std::string& input, const std::regex& regex)
            : input_(input), regex_(regex) {}

    bool find() {
        if (pos_ > input_.size()) {
            found_ = false;
            return false;
        }
        std::string rest = input_.substr(pos_);
        std::smatch match;
        if (!std::regex_search(rest, match, regex_)) {
            found_ = false;
            return false;
        }
        found_ = true;
        adopt(match, pos_);
        size_t length = static_cast<size_t>(match.length(0));
        pos_ += static_cast<size_t>(match.position(0)) + (length == 0 ? 1 : length);
        return true;
    }

    bool matches() {
        std::smatch match;
        found_ = std::regex_match(input_, match, regex_);
        if (found_) adopt(match, 0);
        return found_;
    }

    bool lookingAt() {
        std::smatch match;
        found_ = std::regex_search(input_, match, regex_,
                std::regex_constants::match_continuous);
        if (found_) adopt(match, 0);
        return found_;
    }

    java::lang::String* group() { return group(0); }

    java::lang::String* group(int index) {
        if (!found_ || index < 0 || index >= static_cast<int>(groups_.size())) {
            return new java::lang::String(new std::string());
        }
        return new java::lang::String(new std::string(groups_[index]));
    }

    int groupCount() {
        return found_ && !groups_.empty() ? static_cast<int>(groups_.size()) - 1 : 0;
    }
    int start() { return found_ ? static_cast<int>(matchStart_) : -1; }
    int end() {
        return found_ ? static_cast<int>(matchStart_ + groups_[0].size()) : -1;
    }
    java::lang::String* replaceAll(java::lang::String* replacement) {
        found_ = false;
        pos_ = 0;
        std::string result = std::regex_replace(input_, regex_,
                replacement ? *replacement->utf8() : std::string());
        return new java::lang::String(new std::string(result));
    }

    java::lang::String* replaceFirst(java::lang::String* replacement) {
        found_ = false;
        pos_ = 0;
        std::string result = std::regex_replace(input_, regex_,
                replacement ? *replacement->utf8() : std::string(),
                std::regex_constants::format_first_only);
        return new java::lang::String(new std::string(result));
    }

    Matcher* reset(java::lang::String* input) {
        if (input) input_ = *input->utf8();
        pos_ = 0;
        found_ = false;
        return this;
    }

    Matcher* reset() { return reset(nullptr); }
};

inline Matcher* Pattern::matcher(java::lang::String* input) {
    return new Matcher(input ? *input->utf8() : std::string(), regex_);
}

}//namespace regex
}//namespace util
}//namespace java
