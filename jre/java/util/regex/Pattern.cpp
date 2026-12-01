//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/util/regex/Pattern.h"

//definitions for the classes declared in jre/java/util/regex/Pattern.h; compiled into the
//j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace util{
namespace regex{
java::util::regex::Pattern::Pattern(const std::string& source)
: source_(source), regex_(source) {}
Pattern* java::util::regex::Pattern::compile(java::lang::String* regex) {
    return new Pattern(regex ? *regex->utf8() : std::string());
}
Pattern* java::util::regex::Pattern::compile(java::lang::String* regex, int) {
    return compile(regex);
}
bool java::util::regex::Pattern::matches(java::lang::String* regex, java::lang::String* input) {
    if (!regex || !input) return false;
    try {
        return std::regex_match(*input->utf8(), std::regex(*regex->utf8()));
    }
    catch (const std::regex_error&) {
        return false;
    }
}
java::lang::String* java::util::regex::Pattern::pattern() {
    return new java::lang::String(new std::string(source_));
}
java::lang::String* java::util::regex::Pattern::quote(java::lang::String* value) {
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
std::vector<java::lang::String*>* java::util::regex::Pattern::split(java::lang::String* input) {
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
const std::regex& java::util::regex::Pattern::native() const { return regex_; }
void java::util::regex::Matcher::adopt(const std::smatch& match, size_t offset) {
    groups_.clear();
    for (size_t i = 0; i < match.size(); ++i) {
        groups_.push_back(match[i].matched ? match.str(i) : std::string());
    }
    matchStart_ = offset + static_cast<size_t>(match.position(0));
}
java::util::regex::Matcher::Matcher(const std::string& input, const std::regex& regex)
: input_(input), regex_(regex) {}
bool java::util::regex::Matcher::find() {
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
bool java::util::regex::Matcher::matches() {
    std::smatch match;
    found_ = std::regex_match(input_, match, regex_);
    if (found_) adopt(match, 0);
    return found_;
}
bool java::util::regex::Matcher::lookingAt() {
    std::smatch match;
    found_ = std::regex_search(input_, match, regex_,
                std::regex_constants::match_continuous);
    if (found_) adopt(match, 0);
    return found_;
}
java::lang::String* java::util::regex::Matcher::group() { return group(0); }
java::lang::String* java::util::regex::Matcher::group(int index) {
    if (!found_ || index < 0 || index >= static_cast<int>(groups_.size())) {
        return new java::lang::String(new std::string());
    }
    return new java::lang::String(new std::string(groups_[index]));
}
int java::util::regex::Matcher::groupCount() {
    return found_ && !groups_.empty() ? static_cast<int>(groups_.size()) - 1 : 0;
}
int java::util::regex::Matcher::start() { return found_ ? static_cast<int>(matchStart_) : -1; }
int java::util::regex::Matcher::end() {
    return found_ ? static_cast<int>(matchStart_ + groups_[0].size()) : -1;
}
java::lang::String* java::util::regex::Matcher::replaceAll(java::lang::String* replacement) {
    found_ = false;
    pos_ = 0;
    std::string result = std::regex_replace(input_, regex_,
                replacement ? *replacement->utf8() : std::string());
    return new java::lang::String(new std::string(result));
}
java::lang::String* java::util::regex::Matcher::replaceFirst(java::lang::String* replacement) {
    found_ = false;
    pos_ = 0;
    std::string result = std::regex_replace(input_, regex_,
                replacement ? *replacement->utf8() : std::string(),
                std::regex_constants::format_first_only);
    return new java::lang::String(new std::string(result));
}
Matcher* java::util::regex::Matcher::reset(java::lang::String* input) {
    if (input) input_ = *input->utf8();
    pos_ = 0;
    found_ = false;
    return this;
}
Matcher* java::util::regex::Matcher::reset() { return reset(nullptr); }
bool java::util::regex::Matcher::find(int start) {
    if (start < 0 || static_cast<size_t>(start) > input_.size()) {
        found_ = false;
        return false;
    }
    pos_ = static_cast<size_t>(start);
    return find();
}
java::lang::String* java::util::regex::Matcher::quoteReplacement(java::lang::String* s) {
    std::string out;
    if (s) {
        for (char c : *s->utf8()) {
            if (c == '\\' || c == '$') out += '\\';
            out += c;
        }
    }
    return new java::lang::String(new std::string(out));
}

}//namespace regex
}//namespace util
}//namespace java
