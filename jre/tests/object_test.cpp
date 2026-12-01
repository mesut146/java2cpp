#include "jre_check.h"

#include "jre/java/lang/Class.h"
#include "jre/java/lang/Integer.h"
#include "jre/java/lang/Object.h"
#include "jre/java/lang/String.h"

#include <string>

using jre_test::s;

namespace {

class Base : public virtual java::lang::Object {
    public:
    virtual int value() { return 1; }
    const char* j2cppClassName() const override { return "test.Base"; }
};

class Derived : public Base {
    public:
    int value() override { return 2; }
};

}//namespace

void object_tests() {
    Base* base = new Derived();
    JRE_CHECK(base->value() == 2);

    java::lang::String* str = s("abc");
    java::lang::Object* obj = str;
    JRE_CHECK(obj->equals(str));
    JRE_CHECK(obj->hashCode() == str->hashCode());
    JRE_CHECK_TEXT(obj->toString(), "abc");
    JRE_CHECK(obj->getClass() != nullptr);
    JRE_CHECK(obj->clone() == obj);

    //Class.forName/getName round trip and the name-based isInstance check
    java::lang::Class<java::lang::Object*>* cls =
            java::lang::Class<java::lang::Object*>::forName(s("java.util.ArrayList"));
    JRE_CHECK_TEXT(cls->getName(), "java.util.ArrayList");
    JRE_CHECK_TEXT(cls->getSimpleName(), "ArrayList");
    JRE_CHECK(!cls->isInstance(str));

    //the j2cppClassName hook converted classes override is what getClass reports
    JRE_CHECK_TEXT(base->getClass()->getName(), "test.Base");

    java::lang::Integer* boxed = java::lang::Integer::valueOf(7);
    JRE_CHECK(boxed->intValue() == 7);
    JRE_CHECK_TEXT(boxed->toString(), "7");
    JRE_CHECK(boxed->equals(java::lang::Integer::valueOf(7)));
    JRE_CHECK(boxed->hashCode() == java::lang::Integer::valueOf(7)->hashCode());
}
