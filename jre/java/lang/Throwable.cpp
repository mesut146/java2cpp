//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/lang/Throwable.h"

//definitions for the classes declared in jre/java/lang/Throwable.h; compiled into the
//j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace lang{
java::lang::Throwable::Throwable() : message_(nullptr), cause_(nullptr) {}
java::lang::Throwable::Throwable(String* message) : message_(message), cause_(nullptr) {}
java::lang::Throwable::Throwable(String* message, Throwable* cause) : message_(message), cause_(cause) {}
java::lang::Throwable::Throwable(Throwable* cause) : message_(nullptr), cause_(cause) {}
String* java::lang::Throwable::getMessage() { return message_; }
String* java::lang::Throwable::getLocalizedMessage() { return getMessage(); }
Throwable* java::lang::Throwable::getCause() { return cause_; }
Throwable* java::lang::Throwable::initCause(Throwable* cause) { cause_ = cause; return this; }
void java::lang::Throwable::addSuppressed(Throwable* t) { if (t) suppressed_.push_back(t); }
std::vector<Throwable*>* java::lang::Throwable::getSuppressed() { return &suppressed_; }
Throwable* java::lang::Throwable::fillInStackTrace() { return this; }
const char* java::lang::Throwable::j2cppClassName() const  { return "java.lang.Throwable"; }
String* java::lang::Throwable::toString()  {
        std::string out = j2cppClassName();
        if (message_) out += ": " + *message_->utf8();
        return new String(new std::string(out));
    }
void java::lang::Throwable::printStackTrace() {
        java::io::PrintStream err(std::cerr);
        printStackTrace(err);
    }
void java::lang::Throwable::printStackTrace(java::io::PrintStream& out) {
        out.println(toString());
        for (Throwable* t : suppressed_) out.println(t->toString());
        if (cause_) out.println(cause_->toString());
    }

}//namespace lang
}//namespace java
