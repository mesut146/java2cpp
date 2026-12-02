#pragma once

#include <type_traits>
#include <utility>
#include <vector>
#include "jre/java/lang/Object.h"
#include "jre/java/util/ArrayList.h"
#include "jre/java/util/Collection.h"
#include "jre/java/util/List.h"

namespace java{
namespace lang{
class String;//only used as a pointer; including String.h here would cycle
}
}

namespace java{
namespace util{
namespace stream{

//Minimal eager java.util.stream.Stream over std::vector. Generated code calls
//filter/map in sequence, so each stage materialises immediately.
template <typename T>
class Stream : public virtual java::lang::Object {
    std::vector<T> values_;
    bool hasOne_ = false;
    T one_ = T();

public:
    using value_type = T;
    const std::vector<T>& j2cppValues() const { return values_; }

    Stream() {}
    explicit Stream(std::vector<T>* values) {
        if (values) values_ = *values;
    }
    explicit Stream(T value) : hasOne_(true), one_(value) {}

    //java.util.stream.Stream.of(T), Stream.of(T[]) and Collectors.toList()
    //shaped calls; arrays arrive as vectors and List arguments bind to the
    //Collection overload (List is not a std::vector subclass)
    static Stream<T>* of(T value) { return new Stream<T>(value); }
    static Stream<T>* of(std::vector<T>* values) { return new Stream<T>(values); }
    static Stream<T>* of(java::util::Collection<T>* values) { return new Stream<T>(values); }

    //java.util.stream.Stream.iterator(): the stage is already materialised
    java::util::Iterator* iterator() {
        auto* list = new java::util::ArrayList<T>();
        for (T value : values_) list->add(value);
        return list->iterator();
    }

    template <typename Predicate>
    Stream<T>* filter(Predicate* predicate) {
        auto* result = new Stream<T>();
        for (T value : values_) {
            if (predicate && predicate->test(value)) result->values_.push_back(value);
        }
        if (hasOne_ && predicate && predicate->test(one_)) {
            result->values_.push_back(one_);
        }
        return result;
    }

    template <typename Mapping>
    auto map(Mapping* mapping) -> Stream<decltype(mapping->apply(std::declval<T>()))>* {
        using R = decltype(mapping->apply(std::declval<T>()));
        auto* result = new Stream<R>();
        for (T value : values_) result->values_.push_back(mapping->apply(value));
        if (hasOne_) result->values_.push_back(mapping->apply(one_));
        return result;
    }

    //java.util.stream.Stream.flatMap; the mapper returns a Stream<R>*
    template <typename Mapping>
    auto flatMap(Mapping* mapping)
            -> Stream<typename std::remove_pointer_t<decltype(mapping->apply(std::declval<T>()))>::value_type>* {
        using Inner = std::remove_pointer_t<decltype(mapping->apply(std::declval<T>()))>;
        using R = typename Inner::value_type;
        auto* result = new Stream<R>();
        for (T value : values_) {
            Inner* inner = mapping ? mapping->apply(value) : nullptr;
            if (inner != nullptr) {
                for (const R& item : inner->j2cppValues()) result->values_.push_back(item);
            }
        }
        if (hasOne_ && mapping) {
            Inner* inner = mapping->apply(one_);
            if (inner != nullptr) {
                for (const R& item : inner->j2cppValues()) result->values_.push_back(item);
            }
        }
        return result;
    }

    Stream<T>* findFirst() {
        if (hasOne_) return new Stream<T>(one_);
        return values_.empty() ? new Stream<T>() : new Stream<T>(values_.front());
    }

    bool isPresent() { return !values_.empty() || hasOne_; }
    bool isEmpty() { return values_.empty() && !hasOne_; }
    T get() { return values_.empty() ? one_ : values_.front(); }
    T orElse(T fallback) { return isPresent() ? get() : fallback; }

    template <typename Supplier>
    T orElseGet(Supplier* supplier) {
        return isPresent() ? get() : (supplier ? supplier->get() : T());
    }

    int count() { return static_cast<int>(values_.size()) + (hasOne_ ? 1 : 0); }

    List<T>* collect(void* = nullptr) { return toList(); }

    template <typename Predicate>
    bool anyMatch(Predicate* predicate) {
        if (hasOne_ && predicate && predicate->test(one_)) return true;
        for (T value : values_) if (predicate && predicate->test(value)) return true;
        return false;
    }

    template <typename Predicate>
    bool allMatch(Predicate* predicate) {
        if (hasOne_ && !(predicate && predicate->test(one_))) return false;
        for (T value : values_) if (!(predicate && predicate->test(value))) return false;
        return true;
    }

    template <typename Action>
    void forEach(Action* action) {
        if (!action) return;
        if (hasOne_) action->accept(one_);
        for (T value : values_) action->accept(value);
    }

    List<T>* toList() {
        List<T>* result = new ArrayList<T>();
        if (hasOne_) result->add(one_);
        for (T value : values_) result->add(value);
        return result;
    }

    std::vector<T>* toArray(std::vector<T>* target) {
        std::vector<T>* result = target ? target : new std::vector<T>();
        result->clear();
        *result = values_;
        if (hasOne_) result->push_back(one_);
        return result;
    }
};

//Collectors.toList() placeholder used as the argument of Stream.collect().
//collect() ignores the collector and materialises a List, which the generated
//code then narrows with dynamic_cast where Java would have produced a Set.
struct Collectors {
    static void* toList() { return nullptr; }
    static void* toSet() { return nullptr; }
    static void* joining(java::lang::String* delimiter) { (void)delimiter; return nullptr; }
};

}//namespace stream
}//namespace util
}//namespace java
