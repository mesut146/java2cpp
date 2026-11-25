#pragma once

#include "jre/java/lang/Object.h"

namespace java{
namespace util{

//java.util.Optional. The mapping methods are templates because the generated
//lambdas are distinct functor types.
template <typename T>
class Optional;

template <typename T> struct OptionalElement { using type = T; };
template <typename U> struct OptionalElement<Optional<U>*> { using type = U; };

template <typename T>
class Optional : public virtual java::lang::Object {
    T value_;
    bool present_;
public:
    Optional() : value_(), present_(false) {}
    explicit Optional(T value) : value_(value), present_(true) {}

    static Optional<T>* of(T value) { return new Optional<T>(value); }
    static Optional<T>* ofNullable(T value) {
        return value ? new Optional<T>(value) : new Optional<T>();
    }
    static Optional<T>* empty() { return new Optional<T>(); }

    bool isPresent() const { return present_; }
    bool isEmpty() const { return !present_; }
    T get() { return value_; }
    T orElse(T fallback) { return present_ ? value_ : fallback; }

    template <typename Supplier>
    T orElseGet(Supplier* supplier) {
        return present_ ? value_ : (supplier ? supplier->get() : T());
    }

    template <typename Mapping>
    auto map(Mapping* mapping) -> Optional<decltype(mapping->apply(value_))>* {
        using R = decltype(mapping->apply(value_));
        if (!present_ || !mapping) return new Optional<R>();
        return new Optional<R>(mapping->apply(value_));
    }

    template <typename Mapping>
    auto flatMap(Mapping* mapping) -> decltype(mapping->apply(value_)) {
        using R = decltype(mapping->apply(value_));
        using U = typename OptionalElement<R>::type;
        if (!present_ || !mapping) return new Optional<U>();
        return mapping->apply(value_);
    }

    template <typename Predicate>
    Optional<T>* filter(Predicate* predicate) {
        if (present_ && predicate && predicate->test(value_)) return this;
        return new Optional<T>();
    }

    template <typename Action>
    void ifPresent(Action* action) {
        if (present_ && action) action->accept(value_);
    }

    T orElseThrow() { return value_; }
};

}//namespace util
}//namespace java
