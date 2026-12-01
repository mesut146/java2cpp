#pragma once

#include <iostream>
#include <string>
#include <vector>
#include "jre/java/lang/String.h"
#include "jre/java/io/PrintStream.h"

namespace java{
namespace lang{

class Throwable : public virtual Object {
    String* message_;
    Throwable* cause_;
    std::vector<Throwable*> suppressed_;
    public:

    Throwable();
    explicit Throwable(String* message);
    Throwable(String* message, Throwable* cause);
    explicit Throwable(Throwable* cause);
    //virtual: subclasses in converted sources mark these 'override'
    //(e.g. Symbol$CompletionFailure), and a non-virtual base declaration
    //makes 'override' ill-formed
    virtual String* getMessage();
    virtual String* getLocalizedMessage();
    virtual Throwable* getCause();
    virtual Throwable* initCause(Throwable* cause);
    void addSuppressed(Throwable* t);
    std::vector<Throwable*>* getSuppressed();
    virtual Throwable* fillInStackTrace();
    const char* j2cppClassName() const override;
    String* toString() override;
    void printStackTrace();
    void printStackTrace(java::io::PrintStream& out);
};

}//namespace lang
}//namespace java
