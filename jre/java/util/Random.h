#pragma once

#include "jre/java/lang/Object.h"

#include <cstdlib>
namespace java{ namespace util {
class Random : public virtual java::lang::Object {
    public:

    Random();
    int nextInt();
    int nextInt(int bound);
    long nextLong();
    double nextDouble();
    bool nextBoolean();
};
}}
