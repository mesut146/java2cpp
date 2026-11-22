#pragma once

#include <algorithm>
#include <cstring>
#include <functional>
#include <string>
#include <vector>
#include "jre/java/lang/Object.h"
#include "jre/java/lang/String.h"
#include "jre/java/util/List.h"
#include "jre/java/util/ArrayList.h"

namespace java{
namespace util{

namespace arraydetail {
inline int compareValues(int a, int b) { return a < b ? -1 : (a == b ? 0 : 1); }
inline int compareValues(long a, long b) { return a < b ? -1 : (a == b ? 0 : 1); }
inline int compareValues(short a, short b) { return a < b ? -1 : (a == b ? 0 : 1); }
inline int compareValues(char a, char b) { return a < b ? -1 : (a == b ? 0 : 1); }
inline int compareValues(bool a, bool b) { return a == b ? 0 : (a ? 1 : -1); }
inline int compareValues(float a, float b) {
    if (a < b) return -1;
    if (a > b) return 1;
    return 0;
}
inline int compareValues(double a, double b) {
    if (a < b) return -1;
    if (a > b) return 1;
    return 0;
}
inline int compareValues(std::string* a, std::string* b) {
    if (a == b) return 0;
    if (!a) return -1;
    if (!b) return 1;
    return a->compare(*b);
}
template <typename T>
inline int compareValues(T* a, T* b) {
    if (a == b) return 0;
    if (!a) return -1;
    if (!b) return 1;
    return a->compareTo(b);
}

inline std::string text(bool b) { return b ? "true" : "false"; }
inline std::string text(char c) { return std::string(1, c); }
inline std::string text(wchar_t c) { return std::string(1, static_cast<char>(c)); }
inline std::string text(int v) { return std::to_string(v); }
inline std::string text(long v) { return std::to_string(v); }
inline std::string text(short v) { return std::to_string(static_cast<int>(v)); }
inline std::string text(float v) { return *java::lang::String::valueOf(v)->utf8(); }
inline std::string text(double v) { return *java::lang::String::valueOf(v)->utf8(); }
inline std::string text(java::lang::String* s) { return s ? *s->utf8() : std::string("null"); }
inline std::string text(std::string* s) { return s ? *s : std::string("null"); }
inline std::string text(const char* s) { return s ? std::string(s) : std::string("null"); }
inline std::string text(java::lang::Object* o) { return o ? *o->toString()->utf8() : std::string("null"); }
template <typename T> std::string text(std::vector<T>* values) {
    if (!values) return std::string("null");
    std::string out = "[";
    for (size_t i = 0; i < values->size(); ++i) {
        if (i > 0) out += ", ";
        out += text(values->at(i));
    }
    out += "]";
    return out;
}
template <typename T> std::string text(T* p) { return p ? *p->toString()->utf8() : std::string("null"); }
template <typename T> std::string text(T v) { return std::to_string(v); }

inline bool equalsValues(bool a, bool b) { return a == b; }
inline bool equalsValues(char a, char b) { return a == b; }
inline bool equalsValues(wchar_t a, wchar_t b) { return a == b; }
inline bool equalsValues(int a, int b) { return a == b; }
inline bool equalsValues(long a, long b) { return a == b; }
inline bool equalsValues(short a, short b) { return a == b; }
inline bool equalsValues(float a, float b) { return a == b; }
inline bool equalsValues(double a, double b) { return a == b; }
inline bool equalsValues(std::string* a, std::string* b) { return a == b || (a && b && *a == *b); }
template <typename T> bool equalsValues(std::vector<T>* a, std::vector<T>* b) {
    if (a == b) return true;
    if (!a || !b || a->size() != b->size()) return false;
    for (size_t i = 0; i < a->size(); ++i) {
        if (!equalsValues(a->at(i), b->at(i))) return false;
    }
    return true;
}
template <typename T> inline bool equalsValues(T* a, T* b) {
    return a == b || (a && b && a->equals(b));
}

inline int hashElement(bool v) { return v ? 1231 : 1237; }
inline int hashElement(char v) { return v; }
inline int hashElement(wchar_t v) { return static_cast<int>(v); }
inline int hashElement(int v) { return v; }
inline int hashElement(long v) { return static_cast<int>(v ^ (v >> 32)); }
inline int hashElement(short v) { return v; }
inline int hashElement(float v) { return static_cast<int>(v); }
inline int hashElement(double v) { return static_cast<int>(v); }
inline int hashElement(std::string* s) {
    return s ? static_cast<int>(std::hash<std::string>{}(*s)) : 0;
}
template <typename T> int hashElement(std::vector<T>* values) {
    if (!values) return 0;
    int result = 1;
    for (T value : *values) result = 31 * result + hashElement(value);
    return result;
}
template <typename T> inline int hashElement(T* p) { return p ? p->hashCode() : 0; }
} //namespace arraydetail

//minimal IntStream used by Arrays.stream
class IntStream {
    std::vector<int> values_;
public:
    explicit IntStream(std::vector<int>* values) {
        if (values) values_ = *values;
    }
    int sum() {
        int total = 0;
        for (int value : values_) total += value;
        return total;
    }
    long count() { return static_cast<long>(values_.size()); }
    double average() {
        if (values_.empty()) return 0.0;
        return static_cast<double>(sum()) / values_.size();
    }
    int min() {
        int best = 0;
        for (size_t i = 0; i < values_.size(); ++i) {
            if (i == 0 || values_[i] < best) best = values_[i];
        }
        return best;
    }
    int max() {
        int best = 0;
        for (size_t i = 0; i < values_.size(); ++i) {
            if (i == 0 || values_[i] > best) best = values_[i];
        }
        return best;
    }
    int sumOrZero() { return sum(); }
    bool isEmpty() { return values_.empty(); }
};

class Arrays {
public:
    template <typename T>
    static List<T>* asList(std::vector<T>* values) {
        List<T>* list = new ArrayList<T>();
        if (values) for (T value : *values) list->add(value);
        return list;
    }

    template <typename T>
    static std::vector<T>* copyOf(std::vector<T>* values, int length) {
        auto* result = new std::vector<T>();
        if (values) for (int i = 0; i < length; ++i) {
            result->push_back(i < static_cast<int>(values->size()) ? values->at(i) : T());
        }
        return result;
    }

    template <typename T>
    static std::vector<T>* copyOfRange(std::vector<T>* values, int from, int to) {
        auto* result = new std::vector<T>();
        if (values) for (int i = from; i < to; ++i) {
            result->push_back(i >= 0 && i < static_cast<int>(values->size()) ? values->at(i) : T());
        }
        return result;
    }

    template <typename T>
    static void fill(std::vector<T>* values, T value) {
        if (values) std::fill(values->begin(), values->end(), value);
    }

    template <typename T>
    static void fill(std::vector<T>* values, int from, int to, T value) {
        if (!values) return;
        for (int i = from; i < to && i < static_cast<int>(values->size()); ++i) {
            (*values)[i] = value;
        }
    }

    template <typename T>
    static void sort(std::vector<T>* values) {
        if (!values) return;
        std::sort(values->begin(), values->end(), [](T a, T b) {
            return arraydetail::compareValues(a, b) < 0;
        });
    }

    template <typename T>
    static void sort(std::vector<T>* values, int from, int to) {
        if (!values) return;
        if (from < 0) from = 0;
        if (to > static_cast<int>(values->size())) to = static_cast<int>(values->size());
        if (to <= from) return;
        std::sort(values->begin() + from, values->begin() + to, [](T a, T b) {
            return arraydetail::compareValues(a, b) < 0;
        });
    }

    template <typename T>
    static int binarySearch(std::vector<T>* values, T key) {
        if (!values) return -1;
        int lo = 0, hi = static_cast<int>(values->size()) - 1;
        while (lo <= hi) {
            int mid = lo + (hi - lo) / 2;
            int cmp = arraydetail::compareValues(values->at(mid), key);
            if (cmp < 0) lo = mid + 1;
            else if (cmp > 0) hi = mid - 1;
            else return mid;
        }
        return -(lo + 1);
    }

    template <typename T>
    static bool equals(std::vector<T>* a, std::vector<T>* b) {
        if (a == b) return true;
        if (!a || !b || a->size() != b->size()) return false;
        for (size_t i = 0; i < a->size(); ++i) {
            if (!arraydetail::equalsValues(a->at(i), b->at(i))) return false;
        }
        return true;
    }

    template <typename T>
    static int hashCode(std::vector<T>* values) {
        if (!values) return 0;
        int result = 1;
        for (T value : *values) {
            result = 31 * result + arraydetail::hashElement(value);
        }
        return result;
    }

    template <typename T>
    static java::lang::String* toString(std::vector<T>* values) {
        if (!values) return new java::lang::String(new std::string("null"));
        std::string out = "[";
        for (size_t i = 0; i < values->size(); ++i) {
            if (i > 0) out += ", ";
            out += arraydetail::text(values->at(i));
        }
        out += "]";
        return new java::lang::String(new std::string(out));
    }

    template <typename T>
    static java::lang::String* deepToString(std::vector<T>* values) { return toString(values); }

    //Arrays.stream(int[]) is the common form; other element types iterate via a
    //plain vector copy so generated sum()/count() calls still compile
    static IntStream* stream(std::vector<int>* values) { return new IntStream(values); }
    template <typename T>
    static std::vector<T>* stream(std::vector<T>* values) { return values; }
};

}//namespace util
}//namespace java
