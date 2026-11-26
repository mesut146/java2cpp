//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/io/PrintStream.h"

//definitions for the classes declared in jre/java/io/PrintStream.h; compiled into the
//j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace io{
java::io::PrintStream::PrintStream(std::ostream& out) : out_(out) {}
void java::io::PrintStream::print(bool v) { out_ << (v ? "true" : "false"); }
void java::io::PrintStream::print(wchar_t v) { out_ << static_cast<char>(v); }
void java::io::PrintStream::print(char v) { out_ << v; }
void java::io::PrintStream::print(int v) { out_ << v; }
void java::io::PrintStream::print(long v) { out_ << v; }
void java::io::PrintStream::print(float v) { out_ << v; }
void java::io::PrintStream::print(double v) { out_ << v; }
void java::io::PrintStream::print(std::vector<wchar_t>* v) {
        if (!v) return;
        for (wchar_t c : *v) out_ << static_cast<char>(c);
    }
void java::io::PrintStream::print(java::lang::String* v) { out_ << (v ? *v->utf8() : std::string("null")); }
void java::io::PrintStream::print(java::lang::Object* v) {
        if (!v) out_ << "null";
        else print(v->toString());
    }
void java::io::PrintStream::println() { out_ << '\n'; }
void java::io::PrintStream::println(bool v) { print(v); println(); }
void java::io::PrintStream::println(wchar_t v) { print(v); println(); }
void java::io::PrintStream::println(char v) { print(v); println(); }
void java::io::PrintStream::println(int v) { print(v); println(); }
void java::io::PrintStream::println(long v) { print(v); println(); }
void java::io::PrintStream::println(float v) { print(v); println(); }
void java::io::PrintStream::println(double v) { print(v); println(); }
void java::io::PrintStream::println(std::vector<wchar_t>* v) { print(v); println(); }
void java::io::PrintStream::println(java::lang::String* v) { print(v); println(); }
void java::io::PrintStream::println(java::lang::Object* v) { print(v); println(); }
PrintStream* java::io::PrintStream::printf(java::lang::String* format, std::vector<java::lang::Object*>* args) {
        if (format) {
            java::lang::String* text = java::lang::String::format(format, args);
            if (text) out_ << *text->utf8();
        }
        return this;
    }
PrintStream* java::io::PrintStream::printf(java::lang::String* format) {
        if (format) out_ << *format->utf8();
        return this;
    }
PrintStream* java::io::PrintStream::format(java::lang::String* format, std::vector<java::lang::Object*>* args) {
        return printf(format, args);
    }

}//namespace io
}//namespace java
