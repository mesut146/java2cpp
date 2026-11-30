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

    static long currentTimeMillis();
    static long nanoTime();
    //identity hash: stable for the lifetime of the object, value irrelevant
    static long identityHashCode(java::lang::Object* x);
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

    static void exit(int status);
    static String* getProperty(String* name);
    static String* getProperty(String* name, String* defaultValue);
    static String* getenv(String* name);
    static void setOut(java::io::PrintStream* stream);
    static void setErr(java::io::PrintStream* stream);
};

}//namespace lang
}//namespace java
