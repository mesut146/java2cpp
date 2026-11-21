#pragma once

#include <string>
#include <utility>
#include <vector>
#include "common.h"
#include "jre/java/lang/Object.h"
#include "jre/java/lang/String.h"
#include "jre/java/util/Collection.h"
#include "jre/java/util/Set.h"

namespace java{
namespace util{

//Map.Entry<K,V>; nested Java types use an underscore in generated names
template <typename K, typename V>
class Map_Entry : public java::lang::Object {
    K key_;
    V value_;
public:
    Map_Entry(K key, V value) : key_(key), value_(value) {}
    K getKey() { return key_; }
    V getValue() { return value_; }
    V setValue(V value) {
        V old = value_;
        value_ = value;
        return old;
    }
    bool equals(java::lang::Object* o) override {
        Map_Entry<K, V>* other = dynamic_cast<Map_Entry<K, V>*>(o);
        if (!other) return false;
        bool k = key_ == other->key_ || (key_ && other->key_ && key_->equals(other->key_));
        bool v = value_ == other->value_ || (value_ && other->value_ && value_->equals(other->value_));
        return k && v;
    }
    int hashCode() override {
        int k = key_ ? key_->hashCode() : 0;
        int v = value_ ? value_->hashCode() : 0;
        return k ^ v;
    }
    java::lang::String* toString() override {
        java::lang::String* k = key_ ? key_->toString() : nullptr;
        java::lang::String* v = value_ ? value_->toString() : nullptr;
        std::string text = k ? *k->utf8() : std::string("null");
        text += "=";
        text += v ? *v->utf8() : std::string("null");
        return new java::lang::String(new std::string(text));
    }
};

template <typename K, typename V>
class Map : public java::lang::Object {
public:
    virtual V put(K key, V value) = 0;
    virtual V get(java::lang::Object* key) = 0;
    virtual V getOrDefault(java::lang::Object* key, V fallback) = 0;
    virtual V putIfAbsent(K key, V value) = 0;
    virtual V remove(java::lang::Object* key) = 0;
    virtual bool remove(java::lang::Object* key, java::lang::Object* value) = 0;
    virtual bool containsKey(java::lang::Object* key) = 0;
    virtual bool containsValue(java::lang::Object* value) = 0;
    virtual int size() = 0;
    virtual bool isEmpty() = 0;
    virtual void clear() = 0;
    virtual Set<K>* keySet() = 0;
    virtual Collection<V>* values() = 0;
    virtual Set<Map_Entry<K, V>*>* entrySet() = 0;

    //default methods are templates so the generated functional-interface
    //structs (which expose their own argument types) can be passed directly
    template <typename Mapping>
    V computeIfAbsent(K key, Mapping* mapping) {
        if (containsKey(key)) return get(key);
        V value = mapping ? mapping->apply(key) : V();
        put(key, value);
        return value;
    }

    template <typename BiMapping>
    V computeIfPresent(K key, BiMapping* mapping) {
        if (!containsKey(key)) return V();
        V value = mapping ? mapping->apply(key, get(key)) : V();
        if (value) put(key, value);
        else remove(key);
        return value;
    }

    template <typename BiMapping>
    V compute(K key, BiMapping* mapping) {
        V value = mapping ? mapping->apply(key, containsKey(key) ? get(key) : V()) : V();
        if (value) put(key, value);
        else remove(key);
        return value;
    }

    virtual std::vector<std::pair<K, V>>& entries() = 0;

    template <typename Action>
    void forEach(Action* action) {
        if (!action) return;
        for (auto& entry : entries()) action->accept(entry.first, entry.second);
    }

    template <typename BiMapping>
    V merge(K key, V value, BiMapping* remap) {
        if (!containsKey(key)) {
            if (value) put(key, value);
            else remove(key);
            return value;
        }
        V old = get(key);
        V merged = remap ? remap->apply(old, value) : value;
        if (merged) put(key, merged);
        else remove(key);
        return merged;
    }
};

}//namespace util
}//namespace java
