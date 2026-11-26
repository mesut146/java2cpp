//common.h first: jre headers expect the generated forward declarations
#include "common.h"
#include "jre/java/util/Arrays.h"

//definitions for the classes declared in jre/java/util/Arrays.h; compiled into the
//j2cppjre runtime library (see CMakeLists.txt)

namespace java{
namespace util{
java::util::IntStream::IntStream(std::vector<int>* values) {
        if (values) values_ = *values;
    }
int java::util::IntStream::sum() {
        int total = 0;
        for (int value : values_) total += value;
        return total;
    }
long java::util::IntStream::count() { return static_cast<long>(values_.size()); }
double java::util::IntStream::average() {
        if (values_.empty()) return 0.0;
        return static_cast<double>(sum()) / values_.size();
    }
int java::util::IntStream::min() {
        int best = 0;
        for (size_t i = 0; i < values_.size(); ++i) {
            if (i == 0 || values_[i] < best) best = values_[i];
        }
        return best;
    }
int java::util::IntStream::max() {
        int best = 0;
        for (size_t i = 0; i < values_.size(); ++i) {
            if (i == 0 || values_[i] > best) best = values_[i];
        }
        return best;
    }
int java::util::IntStream::sumOrZero() { return sum(); }
bool java::util::IntStream::isEmpty() { return values_.empty(); }
IntStream* java::util::Arrays::stream(std::vector<int>* values) { return new IntStream(values); }

}//namespace util
}//namespace java
