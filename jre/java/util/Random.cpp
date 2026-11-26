//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/util/Random.h"

//definitions for the classes declared in jre/java/util/Random.h; compiled into the
//j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace util{
java::util::Random::Random() {}
int java::util::Random::nextInt() { return std::rand(); }
int java::util::Random::nextInt(int bound) { return bound <= 0 ? 0 : std::rand() % bound; }
long java::util::Random::nextLong() { return static_cast<long>(std::rand()) << 31 | std::rand(); }
double java::util::Random::nextDouble() { return static_cast<double>(std::rand()) / (RAND_MAX + 1.0); }
bool java::util::Random::nextBoolean() { return (std::rand() & 1) != 0; }

}//namespace util
}//namespace java
