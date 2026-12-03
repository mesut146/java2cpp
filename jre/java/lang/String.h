#pragma once

#include <algorithm>
#include <charconv>
#include <cmath>
#include <cstdint>
#include <cstdio>
#include <cwctype>
#include <regex>
#include "jre/java/util/stream/Stream.h"
#include <string>
#include <vector>
#include "jre/java/io/Serializable.h"
#include "jre/java/lang/Comparable.h"
#include "jre/java/lang/CharSequence.h"
#include "jre/java/lang/constant/ConstantDesc.h"
#include "jre/java/lang/Object.h"

namespace java{ namespace util { class Locale; } }

namespace java{
namespace lang{

class String : public virtual Object, public java::io::Serializable,
        public Comparable<String*>, public CharSequence,
        public java::lang::constant::ConstantDesc {
    std::u16string value_;

    static void appendCodePoint(std::u16string& target, uint32_t cp);
    static std::u16string fromUtf8(const std::string& bytes);
    public:

    String();
    String(String* other);
    explicit String(std::vector<wchar_t>* chars);
    String(std::vector<wchar_t>* chars, int offset, int count);
    explicit String(std::vector<char>* bytes);
    String(std::vector<char>* bytes, const std::string* enc);
    explicit String(const std::string* s);
    int length() override;
    bool isEmpty() override;
    wchar_t charAt(int i) override;
    int codePointAt(int index);
    CharSequence* subSequence(int begin, int end) override { return substring(begin, end); }
    std::string* utf8();
    String* toString() override;
    bool equals(Object* o) override;
    bool equals(std::string* s);
    bool equalsIgnoreCase(String* other);
    bool operator==(const char* s) const;
    bool operator==(const std::string& s) const;
    bool operator!=(const char* s) const { return !(*this == s); }
    bool operator!=(const std::string& s) const { return !(*this == s); }
    int hashCode() override;
    int compareTo(String* other) override;
    int compareToIgnoreCase(String* other);
    String* repeat(int count);
    std::vector<char>* getBytes();
    String* substring(int begin);
    String* substring(int begin, int end);
    String* concat(String* other);
    bool contains(String* other);
    bool startsWith(String* prefix);
    bool endsWith(String* suffix);
    int indexOf(wchar_t c);
    int indexOf(String* s);
    int indexOf(wchar_t c, int fromIndex);
    int indexOf(String* s, int fromIndex);
    int lastIndexOf(wchar_t c);
    int lastIndexOf(String* s);
    int lastIndexOf(wchar_t c, int fromIndex);
    int lastIndexOf(String* s, int fromIndex);
    std::vector<wchar_t>* toCharArray();
    void getChars(int srcBegin, int srcEnd, std::vector<wchar_t>* dst, int dstBegin);
    String* replace(wchar_t from, wchar_t to);
    String* replace(String* from, String* to);
    bool matches(String* regex);
    String* replaceAll(String* regex, String* replacement);
    String* replaceFirst(String* regex, String* replacement);
    std::vector<String*>* splitByRegex(String* regex);
    std::vector<String*>* splitByRegex(String* regex, int limit);
    std::vector<String*>* split(String* regex);
    std::vector<String*>* split(String* regex, int limit);
    String* trim();
    String* strip();
    static bool isWhitespace(char16_t c);
    String* stripLeading();
    String* stripTrailing();
    String* indent(int count);
    String* formatted(std::vector<Object*>* args);
    java::util::stream::Stream<String*>* lines();
    bool isBlank();
    String* toUpperCase();
    String* toLowerCase();
    //the locale is accepted but not applied: the runtime only folds ASCII
    String* toUpperCase(java::util::Locale* locale) { return toUpperCase(); }
    String* toLowerCase(java::util::Locale* locale) { return toLowerCase(); }
    static String* join(String* delim, std::vector<CharSequence*>* parts);
    template <typename Container>
    static String* join(String* delim, Container* parts) {
        std::u16string out;
        bool first = true;
        int n = parts ? static_cast<int>(parts->size()) : 0;
        for (int i = 0; i < n; ++i) {
            if (!first && delim) out += delim->value_;
            first = false;
            String* s = (*parts)[i];
            if (s) out += s->value_;
        }
        return fromUnits(out);
    }

    static String* valueOf(int v);
    static String* valueOf(long v);
    static String* valueOf(long long v);
    static String* valueOf(unsigned int v);
    static String* valueOf(unsigned long v);
    static String* valueOf(unsigned long long v);
    static String* valueOf(bool b);
    static String* valueOf(float v);
    static String* valueOf(double v);
    static String* valueOf(char c);
    static String* valueOf(wchar_t c);
    static String* valueOf(Object* o);
    static String* valueOf(Object& o) { return valueOf(&o); }
    static String* format(String* pattern, std::vector<Object*>* args);
    private:

    //shortest round-trip representation, matching Java for the common cases
    static std::string doubleText(double v);
    static std::u16string lower(const std::u16string& s);
    static String* fromUnits(const std::u16string& units);
};

//java.lang.Object.toString() is defined in Object.cpp (it needs a complete
//String to build the "ClassName@hexhash" result, exactly like the JVM's
//getClass().getName() + "@" + Integer.toHexString(hashCode())).

}//namespace lang
}//namespace java
