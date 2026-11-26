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

    explicit Boolean(bool v);
    explicit Boolean(String* s);
    bool booleanValue();
    String* toString() override;
    bool equals(Object* o) override;
    int hashCode() override;
    int compareTo(Boolean* other) override;
    static Boolean* valueOf(bool v);
    static Boolean* valueOf(String* s);
    static bool parseBoolean(String* s);
    static String* toString(bool v);
    static int compare(bool a, bool b);
    static bool logicalAnd(bool a, bool b);
    static bool logicalOr(bool a, bool b);
    static bool logicalXor(bool a, bool b);
    static int hashCode(bool v);
};



}//namespace lang
}//namespace java
