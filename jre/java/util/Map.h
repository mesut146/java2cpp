#pragma once

#include <string>
#include <type_traits>
#include <utility>
#include <vector>
#include "common.h"
#include "jre/java/lang/Object.h"
#include "jre/java/lang/String.h"
#include "jre/java/util/ArrayList.h"
#include "jre/java/util/Collection.h"
#include "jre/java/util/HashSet.h"
#include "jre/java/util/Set.h"

namespace java{
namespace util{

template <typename K, typename V>
class Map;

//Map.Entry<K,V>; nested Java types use an underscore in generated names
template <typename K, typename V>
class Map_Entry : public virtual java::lang::Object {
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
class Map : public virtual java::lang::Object, public MapTag {
public:
    virtual V put(K key, V value) = 0;
    virtual V get(java::lang::Object* key) = 0;
    virtual V getOrDefault(java::lang::Object* key, V fallback) {
        return containsKey(key) ? get(key) : fallback;
    }
    virtual V putIfAbsent(K key, V value) {
        if (containsKey(key)) return get(key);
        put(key, value);
        return value;
    }
    virtual V remove(java::lang::Object* key) = 0;
    virtual bool remove(java::lang::Object* key, java::lang::Object* value) {
        if (!containsKey(key)) return false;
        remove(key);
        return true;
    }
    virtual bool containsKey(java::lang::Object* key) = 0;
    virtual bool containsValue(java::lang::Object* value) = 0;
    virtual int size() = 0;
    virtual bool isEmpty() = 0;
    virtual void clear() = 0;
    //java.util.Map.putAll
    virtual void putAll(Map<K, V>* other) {
        if (other == nullptr) return;
        auto& es = other->entries();
        for (auto& e : es) put(e.first, e.second);
    }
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
    V computeIfAbsent(K key, std::nullptr_t) {
        if (containsKey(key)) return get(key);
        V value = V();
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

    virtual std::vector<std::pair<K, V>>& entries() {
        static std::vector<std::pair<K, V>> empty;
        return empty;
    }

    //JVM AbstractMap.toString(): "{k1=v1, k2=v2}"; keys/values render like
    //collection elements (Object::toString(), "null" for null)
    java::lang::String* toString() override {
        std::string out = "{";
        auto& es = entries();
        for (size_t i = 0; i < es.size(); ++i) {
            if (i > 0) out += ", ";
            j2cppAppendElement(out, es[i].first);
            out += "=";
            j2cppAppendElement(out, es[i].second);
        }
        out += "}";
        return java::lang::Object::j2cppStringFromUtf8(out);
    }

    //JVM AbstractMap: equality against any Map with the same entries; hashCode
    //is the sum of the entry hashCodes (key hashCode ^ value hashCode)
    bool equals(java::lang::Object* o) override {
        if (o == this) return true;
        auto* mt = dynamic_cast<MapTag*>(o);
        if (!mt || mt->size() != size()) return false;
        for (auto& e : entries()) {
            if (!mt->j2cppEntryEquals(j2cppAsObject(e.first), j2cppAsObject(e.second))) return false;
        }
        return true;
    }
    int hashCode() override {
        int h = 0;
        for (auto& e : entries()) h += j2cppElementHash(e.first) ^ j2cppElementHash(e.second);
        return h;
    }

    //erased entry test for MapTag (Map<?,?>-style equality)
    bool j2cppEntryEquals(java::lang::Object* key, java::lang::Object* value) override {
        if (!containsKey(key)) return false;
        return j2cppElementEquals(get(key), value);
    }

    //Map.replace / replaceAll; both default methods operate on entries()
    void replace(K key, V value) { put(key, value); }

    template <typename BiMapping>
    void replaceAll(BiMapping* mapping) {
        if (!mapping) return;
        for (auto& entry : entries()) entry.second = mapping->apply(entry.first, entry.second);
    }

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

    //Java 9 Map.of/copyOf; the implementation is right below so the
    //definitions are visible whenever only Map.h is included
    static Map<K, V>* of();
    static Map<K, V>* of(K k1, V v1);
    static Map<K, V>* of(K k1, V v1, K k2, V v2);
    static Map<K, V>* of(K k1, V v1, K k2, V v2, K k3, V v3);
    static Map<K, V>* of(K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4);
    static Map<K, V>* of(K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4,
            K k5, V v5);
    static Map<K, V>* of(K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4,
            K k5, V v5, K k6, V v6);
    static Map<K, V>* copyOf(Map<K, V>* map);
};

//straightforward Java Map implementation used by HashMap and the factories
template <typename K, typename V>
class MapImpl : public Map<K, V> {
    std::vector<std::pair<K, V>> entries_;

    bool sameObject(java::lang::Object* a, java::lang::Object* b) {
        if (a == nullptr || b == nullptr) return a == b;
        return a->equals(b);
    }

    //map keys/values are Java references or runtime arrays (std::vector<T>*);
    //only Object-derived pointers have equals(), arrays compare by identity
    template <typename A>
    bool same(A a, java::lang::Object* b) {
        if constexpr (std::is_pointer_v<A>
                && std::is_base_of_v<java::lang::Object, std::remove_pointer_t<A>>) {
            return sameObject(static_cast<java::lang::Object*>(a), b);
        }
        else {
            return reinterpret_cast<const void*>(a) == reinterpret_cast<const void*>(b);
        }
    }

public:
    MapImpl() = default;
    MapImpl(Map<K, V>* m) {
        if (m == nullptr) return;
        auto* other = dynamic_cast<MapImpl<K, V>*>(m);
        if (other != nullptr) {
            entries_ = other->entries_;
            return;
        }
        //fallback: iterate via entrySet
        auto* es = m->entrySet();
        if (es == nullptr) return;
        auto* it = es->iterator();
        while (it != nullptr && it->hasNext()) {
            auto* e = dynamic_cast<Map_Entry<K, V>*>(it->next());
            if (e != nullptr) put(e->getKey(), e->getValue());
        }
    }

    V put(K key, V value) override {
        for (auto& entry : entries_) {
            if (same(entry.first, key)) {
                V old = entry.second;
                entry.second = value;
                return old;
            }
        }
        entries_.emplace_back(key, value);
        return V();
    }

    V get(java::lang::Object* key) override {
        for (auto& entry : entries_) {
            if (same(entry.first, key)) return entry.second;
        }
        return V();
    }

    V getOrDefault(java::lang::Object* key, V fallback) override {
        for (auto& entry : entries_) {
            if (same(entry.first, key)) return entry.second;
        }
        return fallback;
    }

    V putIfAbsent(K key, V value) override {
        for (auto& entry : entries_) {
            if (same(entry.first, key)) return entry.second;
        }
        entries_.emplace_back(key, value);
        return V();
    }

    V remove(java::lang::Object* key) override {
        for (auto it = entries_.begin(); it != entries_.end(); ++it) {
            if (same(it->first, key)) {
                V old = it->second;
                entries_.erase(it);
                return old;
            }
        }
        return V();
    }

    bool remove(java::lang::Object* key, java::lang::Object* value) override {
        for (auto it = entries_.begin(); it != entries_.end(); ++it) {
            if (same(it->first, key) && same(it->second, value)) {
                entries_.erase(it);
                return true;
            }
        }
        return false;
    }

    bool containsKey(java::lang::Object* key) override {
        for (auto& entry : entries_) if (same(entry.first, key)) return true;
        return false;
    }

    bool containsValue(java::lang::Object* value) override {
        for (auto& entry : entries_) if (same(entry.second, value)) return true;
        return false;
    }

    int size() override { return static_cast<int>(entries_.size()); }
    bool isEmpty() override { return entries_.empty(); }
    void clear() override { entries_.clear(); }

    Set<K>* keySet() override {
        Set<K>* keys = new HashSet<K>();
        for (auto& entry : entries_) keys->add(entry.first);
        return keys;
    }

    Collection<V>* values() override {
        Collection<V>* result = new ArrayList<V>();
        for (auto& entry : entries_) result->add(entry.second);
        return result;
    }

    Set<Map_Entry<K, V>*>* entrySet() override {
        Set<Map_Entry<K, V>*>* result = new HashSet<Map_Entry<K, V>*>();
        for (auto& entry : entries_) {
            result->add(new Map_Entry<K, V>(entry.first, entry.second));
        }
        return result;
    }

    std::vector<std::pair<K, V>>& entries() override { return entries_; }
};

//HashMap is the public concrete name; MapImpl carries the storage so the
//Java 9 factories can construct it from this header alone
template <typename K, typename V>
class HashMap : public MapImpl<K, V> {
public:
    HashMap() : MapImpl<K, V>() {}
    HashMap(Map<K, V>* m) : MapImpl<K, V>(m) {}
    //Java's capacity hints are irrelevant to this implementation
    explicit HashMap(int initialCapacity) : MapImpl<K, V>() { (void) initialCapacity; }
    HashMap(int initialCapacity, float loadFactor) : MapImpl<K, V>() {
        (void) initialCapacity;
        (void) loadFactor;
    }
};

template <typename K, typename V>
Map<K, V>* Map<K, V>::of() { return new HashMap<K, V>(); }

template <typename K, typename V>
Map<K, V>* Map<K, V>::of(K k1, V v1) {
    Map<K, V>* map = of();
    map->put(k1, v1);
    return map;
}

template <typename K, typename V>
Map<K, V>* Map<K, V>::of(K k1, V v1, K k2, V v2) {
    Map<K, V>* map = of();
    map->put(k1, v1);
    map->put(k2, v2);
    return map;
}

template <typename K, typename V>
Map<K, V>* Map<K, V>::of(K k1, V v1, K k2, V v2, K k3, V v3) {
    Map<K, V>* map = of();
    map->put(k1, v1);
    map->put(k2, v2);
    map->put(k3, v3);
    return map;
}

template <typename K, typename V>
Map<K, V>* Map<K, V>::of(K k1, V v1, K k2, V v2, K k3, V v3,
        K k4, V v4) {
    Map<K, V>* map = of();
    map->put(k1, v1);
    map->put(k2, v2);
    map->put(k3, v3);
    map->put(k4, v4);
    return map;
}

template <typename K, typename V>
Map<K, V>* Map<K, V>::of(K k1, V v1, K k2, V v2, K k3, V v3,
        K k4, V v4, K k5, V v5) {
    Map<K, V>* map = of();
    map->put(k1, v1);
    map->put(k2, v2);
    map->put(k3, v3);
    map->put(k4, v4);
    map->put(k5, v5);
    return map;
}

template <typename K, typename V>
Map<K, V>* Map<K, V>::of(K k1, V v1, K k2, V v2, K k3, V v3,
        K k4, V v4, K k5, V v5, K k6, V v6) {
    Map<K, V>* map = of();
    map->put(k1, v1);
    map->put(k2, v2);
    map->put(k3, v3);
    map->put(k4, v4);
    map->put(k5, v5);
    map->put(k6, v6);
    return map;
}

template <typename K, typename V>
Map<K, V>* Map<K, V>::copyOf(Map<K, V>* source) {
    Map<K, V>* result = of();
    if (source) {
        for (auto& entry : source->entries()) result->put(entry.first, entry.second);
    }
    return result;
}

}//namespace util
}//namespace java
