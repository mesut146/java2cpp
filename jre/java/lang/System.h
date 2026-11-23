#pragma once

#include <chrono>
#include <cstdlib>
#include <iostream>
#include <string>
#include <vector>
#include "jre/java/io/PrintStream.h"
#include "jre/java/lang/Object.h"
#include "jre/java/lang/String.h"

namespace java{
namespace lang{

class System {
public:
    inline static java::io::PrintStream* out = new java::io::PrintStream(std::cout);
    inline static java::io::PrintStream* err = new java::io::PrintStream(std::cerr);

    static long currentTimeMillis() {
        using namespace std::chrono;
        return static_cast<long>(
                duration_cast<milliseconds>(system_clock::now().time_since_epoch()).count());
    }

    static long nanoTime() {
        using namespace std::chrono;
        return static_cast<long>(
                duration_cast<nanoseconds>(steady_clock::now().time_since_epoch()).count());
    }

    //System.arraycopy; generated arrays are std::vector<T>
    template <typename T>
    static void arraycopy(std::vector<T>* source, int sourcePos,
            std::vector<T>* destination, int destinationPos, int length) {
        if (!source || !destination || length <= 0) return;
        if (source == destination) {
            std::vector<T> snapshot(source->begin(), source->end());
            for (int i = 0; i < length; ++i) {
                int from = sourcePos + i;
                int to = destinationPos + i;
                if (from >= 0 && from < static_cast<int>(snapshot.size())
                        && to >= 0 && to < static_cast<int>(destination->size())) {
                    (*destination)[to] = snapshot[from];
                }
            }
            return;
        }
        for (int i = 0; i < length; ++i) {
            int from = sourcePos + i;
            int to = destinationPos + i;
            if (from >= 0 && from < static_cast<int>(source->size())
                    && to >= 0 && to < static_cast<int>(destination->size())) {
                (*destination)[to] = source->at(from);
            }
        }
    }

    static void exit(int status) { std::exit(status); }

    static String* getProperty(String* name) {
        if (!name) return nullptr;
        std::string key = *name->utf8();
        if (key == "line.separator") return new String(new std::string("\n"));
        if (key == "file.separator") return new String(new std::string("/"));
        if (key == "path.separator") return new String(new std::string(":"));
        if (key == "user.dir") return new String(new std::string("."));
        if (key == "os.name") return new String(new std::string("linux"));
        if (key == "java.io.tmpdir") return new String(new std::string("/tmp"));
        return nullptr;
    }

    static String* getProperty(String* name, String* defaultValue) {
        String* value = getProperty(name);
        return value ? value : defaultValue;
    }

    static String* getenv(String* name) {
        if (!name) return nullptr;
        const char* value = std::getenv(name->utf8()->c_str());
        return value ? new String(new std::string(value)) : nullptr;
    }

    static void setOut(java::io::PrintStream* stream) { out = stream; }
    static void setErr(java::io::PrintStream* stream) { err = stream; }
};

}//namespace lang
}//namespace java
