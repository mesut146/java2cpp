#pragma once

#include <cctype>
#include <string>
#include "jre/java/lang/Object.h"
#include "jre/java/lang/Comparable.h"
#include "jre/java/lang/String.h"

namespace java{
namespace lang{

class Boolean : public virtual Object, public Comparable<Boolean*> {
    bool value_;
public:
    //Java exposes these as boxed Boolean constants; keep them pointers too
    static Boolean* TRUE;
    static Boolean* FALSE;

    explicit Boolean(bool v) : value_(v) {}
    explicit Boolean(String* s) : value_(parseBoolean(s)) {}

    bool booleanValue() { return value_; }
    String* toString() override { return new String(new std::string(value_ ? "true" : "false")); }
    bool equals(Object* o) override {
        Boolean* other = dynamic_cast<Boolean*>(o);
        return other && other->value_ == value_;
    }
    int hashCode() override { return value_ ? 1231 : 1237; }
    int compareTo(Boolean* other) override { return compare(value_, other && other->value_); }

    static Boolean* valueOf(bool v) { return new Boolean(v); }
    static Boolean* valueOf(String* s) { return new Boolean(parseBoolean(s)); }
    static bool parseBoolean(String* s) {
        //Java is case-insensitive and ignores surrounding whitespace
        if (!s) return false;
        std::string text = *s->utf8();
        size_t begin = 0;
        size_t end = text.size();
        while (begin < end && std::isspace(static_cast<unsigned char>(text[begin]))) ++begin;
        while (end > begin && std::isspace(static_cast<unsigned char>(text[end - 1]))) --end;
        std::string trimmed = text.substr(begin, end - begin);
        if (trimmed.size() != 4) return false;
        return std::tolower(static_cast<unsigned char>(trimmed[0])) == 't'
                && std::tolower(static_cast<unsigned char>(trimmed[1])) == 'r'
                && std::tolower(static_cast<unsigned char>(trimmed[2])) == 'u'
                && std::tolower(static_cast<unsigned char>(trimmed[3])) == 'e';
    }
    static String* toString(bool v) {
        return new String(new std::string(v ? "true" : "false"));
    }
    static int compare(bool a, bool b) { return a == b ? 0 : (a ? 1 : -1); }
    static bool logicalAnd(bool a, bool b) { return a && b; }
    static bool logicalOr(bool a, bool b) { return a || b; }
    static bool logicalXor(bool a, bool b) { return a != b; }
    static int hashCode(bool v) { return v ? 1231 : 1237; }
};

inline Boolean* Boolean::TRUE = new Boolean(true);
inline Boolean* Boolean::FALSE = new Boolean(false);

}//namespace lang
}//namespace java
