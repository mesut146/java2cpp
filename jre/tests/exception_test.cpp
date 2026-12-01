#include "jre_check.h"

#include "jre/java/lang/Exception.h"
#include "jre/java/lang/IllegalStateException.h"
#include "jre/java/lang/RuntimeException.h"

#include <string>

using jre_test::s;
using jre_test::text;

namespace {

//a converted class derives from the JRE base and forwards its message; the
//stub-style constructor forwarding must keep getMessage() working
class CustomException : public java::lang::Exception {
    public:
    explicit CustomException(java::lang::String* message) : java::lang::Exception(message) {}
};

}//namespace

void exception_tests() {
    java::lang::Exception* e = new java::lang::Exception(s("boom"));
    JRE_CHECK_TEXT(e->getMessage(), "boom");
    JRE_CHECK_TEXT(e->getLocalizedMessage(), "boom");
    JRE_CHECK(e->getCause() == nullptr);
    JRE_CHECK(text(e->toString()).find("boom") != std::string::npos);

    java::lang::RuntimeException* cause = new java::lang::RuntimeException(s("inner"));
    JRE_CHECK(e->initCause(cause) == e);
    JRE_CHECK(e->getCause() == cause);

    CustomException* custom = new CustomException(s("custom message"));
    JRE_CHECK_TEXT(custom->getMessage(), "custom message");

    //throw as a value, catch through the base class
    bool caught = false;
    try {
        throw CustomException(s("thrown"));
    }
    catch (java::lang::Exception& ex) {
        caught = true;
        JRE_CHECK_TEXT(ex.getMessage(), "thrown");
    }
    JRE_CHECK(caught);

    java::lang::IllegalStateException* state =
            new java::lang::IllegalStateException(s("bad state"));
    JRE_CHECK_TEXT(state->getMessage(), "bad state");
}
