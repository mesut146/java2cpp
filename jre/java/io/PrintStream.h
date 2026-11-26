#pragma once

#include <iostream>
#include <sstream>
#include <string>
#include <vector>
#include "jre/java/lang/String.h"

namespace java{
namespace io{

class PrintStream {
    std::ostream& out_;
    public:

    explicit PrintStream(std::ostream& out);
    void print(bool v);
    void print(wchar_t v);
    void print(char v);
    void print(int v);
    void print(long v);
    void print(float v);
    void print(double v);
    void print(std::vector<wchar_t>* v);
    void print(java::lang::String* v);
    void print(java::lang::Object* v);
    void println();
    void println(bool v);
    void println(wchar_t v);
    void println(char v);
    void println(int v);
    void println(long v);
    void println(float v);
    void println(double v);
    void println(std::vector<wchar_t>* v);
    void println(java::lang::String* v);
    void println(java::lang::Object* v);
    PrintStream* printf(java::lang::String* format, std::vector<java::lang::Object*>* args);
    PrintStream* printf(java::lang::String* format);
    PrintStream* format(java::lang::String* format, std::vector<java::lang::Object*>* args);
};

}//namespace io
}//namespace java
