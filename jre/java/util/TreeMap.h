#pragma once

#include <vector>
#include "jre/java/util/Arrays.h"
#include "jre/java/util/Comparator.h"
#include "jre/java/util/Map.h"

namespace java{
namespace util{

//TreeMap keeps entries sorted by key; natural ordering compares String* keys.
template <typename K, typename V>
class TreeMap : public Map<K, V> {
    std::vector<std::pair<K, V>> entries_;
    Comparator<K>* comparator_;

    bool same(java::lang::Object* a, java::lang::Object* b) {
        if (a == nullptr || b == nullptr) return a == b;
        return a->equals(b);
    }

    int compare(K a, K b) {
        if (comparator_) return comparator_->compare(a, b);
        return arraydetail::compareValues(a, b);
    }

public:
    TreeMap() : comparator_(nullptr) {}
    explicit TreeMap(Comparator<K>* comparator) : comparator_(comparator) {}

    V put(K key, V value) override {
        for (auto& entry : entries_) {
            if (same(entry.first, key)) {
                V old = entry.second;
                entry.second = value;
                return old;
            }
        }
        entries_.emplace_back(key, value);
        std::stable_sort(entries_.begin(), entries_.end(),
                [this](const std::pair<K, V>& a, const std::pair<K, V>& b) {
                    return compare(a.first, b.first) < 0;
                });
        return V();
    }

    V get(java::lang::Object* key) override {
        for (auto& entry : entries_) if (same(entry.first, key)) return entry.second;
        return V();
    }

    V getOrDefault(java::lang::Object* key, V fallback) override {
        for (auto& entry : entries_) if (same(entry.first, key)) return entry.second;
        return fallback;
    }

    V putIfAbsent(K key, V value) override {
        for (auto& entry : entries_) if (same(entry.first, key)) return entry.second;
        return put(key, value);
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

    K firstKey() { return entries_.empty() ? K() : entries_.front().first; }
    K lastKey() { return entries_.empty() ? K() : entries_.back().first; }

    Set<K>* keySet() override {
        Set<K>* keys = new HashSet<K>();
        for (auto& entry : entries_) keys->add(entry.first);
        return keys;
    }

    Collection<V>* values() override {
        Collection<V>* values = new ArrayList<V>();
        for (auto& entry : entries_) values->add(entry.second);
        return values;
    }

    Set<Map_Entry<K, V>*>* entrySet() override {
        Set<Map_Entry<K, V>*>* result = new HashSet<Map_Entry<K, V>*>();
        for (auto& entry : entries_) result->add(new Map_Entry<K, V>(entry.first, entry.second));
        return result;
    }

    std::vector<std::pair<K, V>>& entries() override { return entries_; }
};

}//namespace util
}//namespace java
