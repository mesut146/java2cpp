//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/lang/String.h"

//definitions for the classes declared in jre/java/lang/String.h; compiled into the
//j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace lang{
void java::lang::String::appendCodePoint(std::u16string& target, uint32_t cp) {
    if (cp <= 0xFFFF) {
        target.push_back(static_cast<char16_t>(cp));
    }
    else {
        cp -= 0x10000;
        target.push_back(static_cast<char16_t>(0xD800 + (cp >> 10)));
        target.push_back(static_cast<char16_t>(0xDC00 + (cp & 0x3FF)));
    }
}
std::u16string java::lang::String::fromUtf8(const std::string& bytes) {
    std::u16string out;
    size_t i = 0;
    while (i < bytes.size()) {
        unsigned char c = static_cast<unsigned char>(bytes[i]);
        uint32_t cp;
        int extra;
        if (c < 0x80) { cp = c; extra = 0; }
        else if ((c & 0xE0) == 0xC0) { cp = c & 0x1F; extra = 1; }
        else if ((c & 0xF0) == 0xE0) { cp = c & 0x0F; extra = 2; }
        else if ((c & 0xF8) == 0xF0) { cp = c & 0x07; extra = 3; }
        else { ++i; continue; }
        for (int k = 0; k < extra && i + 1 < bytes.size(); ++k) {
            cp = (cp << 6) | (static_cast<unsigned char>(bytes[++i]) & 0x3F);
        }
        ++i;
        if (cp <= 0xFFFF) out.push_back(static_cast<char16_t>(cp));
        else {
            cp -= 0x10000;
            out.push_back(static_cast<char16_t>(0xD800 + (cp >> 10)));
            out.push_back(static_cast<char16_t>(0xDC00 + (cp & 0x3FF)));
        }
    }
    return out;
}
java::lang::String::String() {}
java::lang::String::String(String* other) { if (other) value_ = other->value_; }
java::lang::String::String(std::vector<wchar_t>* chars) {
    if (chars) for (wchar_t c : *chars) appendCodePoint(value_, static_cast<uint32_t>(c));
}
java::lang::String::String(std::vector<char>* bytes) {
    if (bytes) value_ = fromUtf8(std::string(bytes->begin(), bytes->end()));
}
java::lang::String::String(std::vector<char>* bytes, const std::string* enc) { (void)enc; if (bytes) value_ = fromUtf8(std::string(bytes->begin(), bytes->end())); }
java::lang::String::String(std::vector<wchar_t>* chars, int offset, int count) {
    if (!chars) return;
    for (int i = offset; i >= 0 && i < offset + count && i < static_cast<int>(chars->size()); ++i)
        appendCodePoint(value_, static_cast<uint32_t>((*chars)[i]));
}
java::lang::String::String(const std::string* s) { if (s) value_ = fromUtf8(*s); }
int java::lang::String::length() { return static_cast<int>(value_.size()); }
bool java::lang::String::isEmpty() { return value_.empty(); }
wchar_t java::lang::String::charAt(int i) {
    return (i >= 0 && i < static_cast<int>(value_.size()))
    ? static_cast<wchar_t>(value_[i]) : 0;
}
int java::lang::String::codePointAt(int index) {
    if (index < 0 || index >= static_cast<int>(value_.size())) return 0;
    uint32_t cp = value_[index];
    //combine a UTF-16 surrogate pair like the JVM does
    if (cp >= 0xD800 && cp <= 0xDBFF && index + 1 < static_cast<int>(value_.size())) {
        uint32_t low = value_[index + 1];
        if (low >= 0xDC00 && low <= 0xDFFF) {
            return static_cast<int>(0x10000 + ((cp - 0xD800) << 10) + (low - 0xDC00));
        }
    }
    return static_cast<int>(cp);
}
std::string* java::lang::String::utf8() {
    std::string out;
    for (size_t i = 0; i < value_.size(); ++i) {
        uint32_t cp = value_[i];
        if (cp >= 0xD800 && cp <= 0xDBFF && i + 1 < value_.size()
                    && value_[i + 1] >= 0xDC00 && value_[i + 1] <= 0xDFFF) {
            cp = 0x10000 + ((cp - 0xD800) << 10) + (value_[++i] - 0xDC00);
        }
        if (cp < 0x80) out.push_back(static_cast<char>(cp));
        else if (cp < 0x800) {
            out.push_back(static_cast<char>(0xC0 | (cp >> 6)));
            out.push_back(static_cast<char>(0x80 | (cp & 0x3F)));
        }
        else if (cp < 0x10000) {
            out.push_back(static_cast<char>(0xE0 | (cp >> 12)));
            out.push_back(static_cast<char>(0x80 | ((cp >> 6) & 0x3F)));
            out.push_back(static_cast<char>(0x80 | (cp & 0x3F)));
        }
        else {
            out.push_back(static_cast<char>(0xF0 | (cp >> 18)));
            out.push_back(static_cast<char>(0x80 | ((cp >> 12) & 0x3F)));
            out.push_back(static_cast<char>(0x80 | ((cp >> 6) & 0x3F)));
            out.push_back(static_cast<char>(0x80 | (cp & 0x3F)));
        }
    }
    return new std::string(out);
}
String* java::lang::String::toString()  { return this; }
bool java::lang::String::equals(Object* o)  {
    String* other = dynamic_cast<String*>(o);
    return other && other->value_ == value_;
}
bool java::lang::String::equals(std::string* s) { return s && *utf8() == *s; }
bool java::lang::String::operator==(const char* s) const {
    if (!s) return false;
    return fromUtf8(std::string(s)) == value_;
}
bool java::lang::String::operator==(const std::string& s) const {
    return fromUtf8(s) == value_;
}
bool java::lang::String::equalsIgnoreCase(String* other) {
    return other && lower(value_) == lower(other->value_);
}
int java::lang::String::hashCode()  {
    uint32_t h = 0;
    for (char16_t c : value_) h = 31u * h + static_cast<uint16_t>(c);
    return static_cast<int32_t>(h);
}
int java::lang::String::compareTo(String* other)  {
    if (!other) return 1;
    size_t n = std::min(value_.size(), other->value_.size());
    for (size_t i = 0; i < n; ++i) {
        if (value_[i] != other->value_[i]) {
            return static_cast<int>(value_[i]) - static_cast<int>(other->value_[i]);
        }
    }
    return static_cast<int>(value_.size()) - static_cast<int>(other->value_.size());
}
int java::lang::String::compareToIgnoreCase(String* other) {
    if (!other) return 1;
    std::u16string a = lower(value_), b = lower(other->value_);
    size_t n = std::min(a.size(), b.size());
    for (size_t i = 0; i < n; ++i) {
        if (a[i] != b[i]) return static_cast<int>(a[i]) - static_cast<int>(b[i]);
    }
    return static_cast<int>(a.size()) - static_cast<int>(b.size());
}
String* java::lang::String::repeat(int count) {
    if (count <= 0) return new String();
    std::u16string out;
    for (int i = 0; i < count; ++i) out += value_;
    return fromUnits(out);
}
std::vector<char>* java::lang::String::getBytes() {
    std::string bytes = *utf8();
    return new std::vector<char>(bytes.begin(), bytes.end());
}
String* java::lang::String::substring(int begin) { return substring(begin, static_cast<int>(value_.size())); }
String* java::lang::String::substring(int begin, int end) {
    if (begin < 0) begin = 0;
    if (end > static_cast<int>(value_.size())) end = static_cast<int>(value_.size());
    if (end < begin) end = begin;
    return fromUnits(value_.substr(begin, end - begin));
}
String* java::lang::String::concat(String* other) {
    std::u16string joined = value_;
    if (other) joined += other->value_;
    return fromUnits(joined);
}
bool java::lang::String::contains(String* other) {
    return other && value_.find(other->value_) != std::u16string::npos;
}
bool java::lang::String::startsWith(String* prefix) {
    return prefix && value_.compare(0, prefix->value_.size(), prefix->value_) == 0;
}
bool java::lang::String::endsWith(String* suffix) {
    return suffix && value_.size() >= suffix->value_.size()
    && value_.compare(value_.size() - suffix->value_.size(),
                                  suffix->value_.size(), suffix->value_) == 0;
}
int java::lang::String::indexOf(wchar_t c) {
    auto pos = value_.find(static_cast<char16_t>(c));
    return pos == std::u16string::npos ? -1 : static_cast<int>(pos);
}
int java::lang::String::indexOf(String* s) {
    if (!s) return -1;
    auto pos = value_.find(s->value_);
    return pos == std::u16string::npos ? -1 : static_cast<int>(pos);
}
int java::lang::String::indexOf(wchar_t c, int fromIndex) {
    auto pos = value_.find(static_cast<char16_t>(c), fromIndex < 0 ? 0 : fromIndex);
    return pos == std::u16string::npos ? -1 : static_cast<int>(pos);
}
int java::lang::String::indexOf(String* s, int fromIndex) {
    if (!s) return -1;
    auto pos = value_.find(s->value_, fromIndex < 0 ? 0 : fromIndex);
    return pos == std::u16string::npos ? -1 : static_cast<int>(pos);
}
int java::lang::String::lastIndexOf(wchar_t c) {
    auto pos = value_.rfind(static_cast<char16_t>(c));
    return pos == std::u16string::npos ? -1 : static_cast<int>(pos);
}
int java::lang::String::lastIndexOf(String* s) {
    if (!s) return -1;
    auto pos = value_.rfind(s->value_);
    return pos == std::u16string::npos ? -1 : static_cast<int>(pos);
}
int java::lang::String::lastIndexOf(wchar_t c, int fromIndex) {
    if (fromIndex < 0) return -1;
    auto pos = value_.rfind(static_cast<char16_t>(c), static_cast<size_t>(fromIndex));
    return pos == std::u16string::npos ? -1 : static_cast<int>(pos);
}
int java::lang::String::lastIndexOf(String* s, int fromIndex) {
    if (!s) return -1;
    if (fromIndex < 0) return -1;
    auto pos = value_.rfind(s->value_, static_cast<size_t>(fromIndex));
    return pos == std::u16string::npos ? -1 : static_cast<int>(pos);
}
void java::lang::String::getChars(int srcBegin, int srcEnd, std::vector<wchar_t>* dst, int dstBegin) {
    if (!dst || srcBegin < 0 || srcEnd > static_cast<int>(value_.size()) || dstBegin < 0) return;
    for (int i = srcBegin; i < srcEnd && dstBegin + (i - srcBegin) < static_cast<int>(dst->size()); ++i) {
        (*dst)[dstBegin + (i - srcBegin)] = static_cast<wchar_t>(value_[i]);
    }
}
std::vector<wchar_t>* java::lang::String::toCharArray() {
    auto* out = new std::vector<wchar_t>();
    for (char16_t c : value_) out->push_back(static_cast<wchar_t>(c));
    return out;
}
String* java::lang::String::replace(wchar_t from, wchar_t to) {
    std::u16string out = value_;
    for (char16_t& c : out) if (c == from) c = static_cast<char16_t>(to);
    return fromUnits(out);
}
String* java::lang::String::replace(String* from, String* to) {
    if (!from || from->value_.empty()) return this;
    std::u16string out;
    size_t pos = 0;
    while (true) {
        size_t next = value_.find(from->value_, pos);
        if (next == std::u16string::npos) { out += value_.substr(pos); break; }
        out += value_.substr(pos, next - pos);
        out += to ? to->value_ : std::u16string();
        pos = next + from->value_.size();
    }
    return fromUnits(out);
}
bool java::lang::String::matches(String* regex) {
    if (!regex) return false;
    try {
        return std::regex_match(*utf8(), std::regex(*regex->utf8()));
    }
    catch (const std::regex_error&) {
        return false;
    }
}
String* java::lang::String::replaceAll(String* regex, String* replacement) {
    if (!regex) return this;
    try {
        std::string result = std::regex_replace(*utf8(), std::regex(*regex->utf8()),
                    replacement ? *replacement->utf8() : std::string());
        return new String(new std::string(result));
    }
    catch (const std::regex_error&) {
        return this;
    }
}
String* java::lang::String::replaceFirst(String* regex, String* replacement) {
    if (!regex) return this;
    try {
        std::string result = std::regex_replace(*utf8(), std::regex(*regex->utf8()),
                    replacement ? *replacement->utf8() : std::string(),
                    std::regex_constants::format_first_only);
        return new String(new std::string(result));
    }
    catch (const std::regex_error&) {
        return this;
    }
}
std::vector<String*>* java::lang::String::splitByRegex(String* regex) { return splitByRegex(regex, 0); }
std::vector<String*>* java::lang::String::splitByRegex(String* regex, int limit) {
    auto* result = new std::vector<String*>();
    if (!regex) { result->push_back(this); return result; }
    std::string text = *utf8();
    std::string pattern = *regex->utf8();
    if (pattern.empty()) {
        for (size_t i = 0; i < text.size(); ++i) {
            if (limit > 0 && static_cast<int>(result->size()) == limit - 1) {
                result->push_back(new String(new std::string(text.substr(i))));
                return result;
            }
            result->push_back(new String(new std::string(1, text[i])));
        }
        return result;
    }
    try {
        std::regex re(pattern);
        std::string rest = text;
        std::smatch match;
        while (std::regex_search(rest, match, re)) {
            if (limit > 0 && static_cast<int>(result->size()) == limit - 1) break;
            if (match.length() == 0 && match.position() == 0) {
                if (rest.empty()) break;
                result->push_back(new String(new std::string(1, rest[0])));
                rest = rest.substr(1);
                continue;
            }
            result->push_back(new String(new std::string(match.prefix().first,
                        match.prefix().second)));
            rest = match.suffix().str();
        }
        result->push_back(new String(new std::string(rest)));
    }
    catch (const std::regex_error&) {
        result->push_back(this);
        return result;
    }
    if (limit == 0) {
        while (result->size() > 1 && result->back()->isEmpty()) result->pop_back();
    }
    return result;
}
std::vector<String*>* java::lang::String::split(String* regex) { return splitByRegex(regex); }
std::vector<String*>* java::lang::String::split(String* regex, int limit) {
    return splitByRegex(regex, limit);
}
String* java::lang::String::trim() {
    size_t b = 0, e = value_.size();
    while (b < e && value_[b] <= u' ') ++b;
    while (e > b && value_[e - 1] <= u' ') --e;
    return fromUnits(value_.substr(b, e - b));
}
String* java::lang::String::strip() { return trim(); }
bool java::lang::String::isWhitespace(char16_t c) {
    return std::iswspace(static_cast<wint_t>(c)) != 0;
}
String* java::lang::String::stripLeading() {
    size_t b = 0;
    while (b < value_.size() && isWhitespace(value_[b])) ++b;
    return fromUnits(value_.substr(b));
}
String* java::lang::String::stripTrailing() {
    size_t e = value_.size();
    while (e > 0 && isWhitespace(value_[e - 1])) --e;
    return fromUnits(value_.substr(0, e));
}
String* java::lang::String::indent(int count) {
    std::u16string out;
    size_t start = 0;
    while (start < value_.size()) {
        size_t end = value_.find(u'\n', start);
        if (end == std::u16string::npos) end = value_.size();
        std::u16string line = value_.substr(start, end - start);
        if (!line.empty() && line.back() == u'\r') line.pop_back();
        bool blank = true;
        for (char16_t c : line) if (!isWhitespace(c)) { blank = false; break; }
        if (count > 0 && !blank) out.append(static_cast<size_t>(count), u' ');
        if (count < 0) {
            size_t remove = 0;
            while (remove < line.size() && remove < static_cast<size_t>(-count)
                        && isWhitespace(line[remove])) ++remove;
            line = line.substr(remove);
        }
        out += line;
        out += u'\n';
        if (end == value_.size()) break;
        start = end + 1;
    }
    return fromUnits(out);
}
String* java::lang::String::formatted(std::vector<Object*>* args) { return format(this, args); }
java::util::stream::Stream<String*>* java::lang::String::lines() {
    std::vector<String*>* result = new std::vector<String*>();
    size_t start = 0;
    while (start < value_.size()) {
        size_t end = value_.find_first_of(u"\r\n", start);
        if (end == std::u16string::npos) {
            result->push_back(fromUnits(value_.substr(start)));
            break;
        }
        result->push_back(fromUnits(value_.substr(start, end - start)));
        if (value_[end] == u'\r' && end + 1 < value_.size() && value_[end + 1] == u'\n') ++end;
        start = end + 1;
    }
    return new java::util::stream::Stream<String*>(result);
}
bool java::lang::String::isBlank() {
    for (char16_t c : value_) {
        if (c != u' ' && c != u'\t' && c != u'\n' && c != u'\r') return false;
    }
    return true;
}
String* java::lang::String::toUpperCase() {
    std::u16string out = value_;
    for (char16_t& c : out) if (c >= u'a' && c <= u'z') c = static_cast<char16_t>(c - 32);
    return fromUnits(out);
}
String* java::lang::String::toLowerCase() { return fromUnits(lower(value_)); }
String* java::lang::String::join(String* delim, std::vector<CharSequence*>* parts) {
    std::u16string out;
    bool first = true;
    if (parts) for (CharSequence* part : *parts) {
        if (!first && delim) out += delim->value_;
        first = false;
        String* s = dynamic_cast<String*>(part);
        if (s) out += s->value_;
    }
    return fromUnits(out);
}
String* java::lang::String::valueOf(int v) { return new String(new std::string(std::to_string(v))); }
String* java::lang::String::valueOf(long v) { return new String(new std::string(std::to_string(v))); }
String* java::lang::String::valueOf(long long v) { return new String(new std::string(std::to_string(v))); }
String* java::lang::String::valueOf(unsigned int v) { return new String(new std::string(std::to_string(v))); }
String* java::lang::String::valueOf(unsigned long v) { return new String(new std::string(std::to_string(v))); }
String* java::lang::String::valueOf(unsigned long long v) { return new String(new std::string(std::to_string(v))); }
String* java::lang::String::valueOf(bool b) { return new String(new std::string(b ? "true" : "false")); }
String* java::lang::String::valueOf(float v) { return new String(new std::string(doubleText(v))); }
String* java::lang::String::valueOf(double v) { return new String(new std::string(doubleText(v))); }
String* java::lang::String::valueOf(char c) {
    return fromUnits(std::u16string(1, static_cast<char16_t>(static_cast<unsigned char>(c))));
}
String* java::lang::String::valueOf(wchar_t c) {
    std::u16string s;
    uint32_t cp = static_cast<uint32_t>(c);
    if (cp <= 0xFFFF) s.push_back(static_cast<char16_t>(cp));
    else { cp -= 0x10000; s.push_back(static_cast<char16_t>(0xD800 + (cp >> 10))); s.push_back(static_cast<char16_t>(0xDC00 + (cp & 0x3FF))); }
    return fromUnits(s);
}
String* java::lang::String::valueOf(Object* o) {
    return o ? new String(o->toString()) : new String(new std::string("null"));
}
String* java::lang::String::format(String* pattern, std::vector<Object*>* args) {
    std::string out;
    std::string pat = pattern ? *pattern->utf8() : std::string();
    size_t index = 0;
    for (size_t i = 0; i < pat.size(); ++i) {
        if (pat[i] != '%' || i + 1 >= pat.size()) { out += pat[i]; continue; }
        char spec = pat[++i];
        if (spec == '%') { out += '%'; continue; }
        if (spec == 'n') { out += '\n'; continue; }
        std::string value;
        if (args && index < args->size()) {
            Object* arg = args->at(index++);
            String* s = dynamic_cast<String*>(arg);
            value = s ? *s->utf8() : (arg ? *arg->toString()->utf8() : "null");
        }
        else value = "null";
        if (spec == 's' || spec == 'd' || spec == 'f' || spec == 'c') out += value;
        else { out += '%'; out += spec; }
    }
    return new String(new std::string(out));
}
std::string java::lang::String::doubleText(double v) {
    if (std::isnan(v)) return "NaN";
    if (std::isinf(v)) return v < 0 ? "-Infinity" : "Infinity";
    char buf[64];
    auto res = std::to_chars(buf, buf + sizeof(buf), v);
    if (res.ec != std::errc()) return std::to_string(v);
    std::string s(buf, res.ptr);
    if (s.find_first_of(".eE") == std::string::npos) s += ".0";
    return s;
}
std::u16string java::lang::String::lower(const std::u16string& s) {
    std::u16string out = s;
    for (char16_t& c : out) if (c >= u'A' && c <= u'Z') c = static_cast<char16_t>(c + 32);
    return out;
}
String* java::lang::String::fromUnits(const std::u16string& units) {
    String* result = new String();
    result->value_ = units;
    return result;
}

}//namespace lang
}//namespace java
