#pragma once

#include <string>
#include "jre/java/lang/Object.h"
#include "jre/java/lang/Comparable.h"
#include "jre/java/lang/String.h"

namespace java{
namespace lang{

class Boolean : public Object, public Comparable<Boolean*> {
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
        return s && *s->utf8() == "true";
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
