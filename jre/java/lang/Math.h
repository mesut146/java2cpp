#pragma once

#include <cmath>
#include <cstdlib>
namespace java{ namespace lang {
class Math {
    public:

    static int max(int a, int b);
    static int min(int a, int b);
    static long max(long a, long b);
    static long min(long a, long b);
    static double max(double a, double b);
    static double min(double a, double b);
    static int abs(int v);
    static double abs(double v);
    static double pow(double a, double b);
    static double sqrt(double v);
    static double floor(double v);
    static double ceil(double v);
    static double random();
    static double PI;
    static double E;
};


}}
