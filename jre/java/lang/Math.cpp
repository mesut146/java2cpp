//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/lang/Math.h"

//definitions for the classes declared in jre/java/lang/Math.h; compiled into the
//j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace lang{
int java::lang::Math::max(int a, int b) { return a > b ? a : b; }
int java::lang::Math::min(int a, int b) { return a < b ? a : b; }
long java::lang::Math::max(long a, long b) { return a > b ? a : b; }
long java::lang::Math::min(long a, long b) { return a < b ? a : b; }
double java::lang::Math::max(double a, double b) { return a > b ? a : b; }
double java::lang::Math::min(double a, double b) { return a < b ? a : b; }
int java::lang::Math::abs(int v) { return v < 0 ? -v : v; }
double java::lang::Math::abs(double v) { return std::fabs(v); }
double java::lang::Math::pow(double a, double b) { return std::pow(a, b); }
double java::lang::Math::sqrt(double v) { return std::sqrt(v); }
double java::lang::Math::floor(double v) { return std::floor(v); }
double java::lang::Math::ceil(double v) { return std::ceil(v); }
double java::lang::Math::random() { return static_cast<double>(std::rand()) / (RAND_MAX + 1.0); }
double java::lang::Math::PI = 3.141592653589793;
double java::lang::Math::E = 2.718281828459045;

}//namespace lang
}//namespace java
