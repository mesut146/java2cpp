#pragma once

#include "jre/java/util/HashMap.h"

namespace java{
namespace util{

//LinkedHashMap preserves insertion order. MapImpl already stores entries in a
//vector and only appends new keys, so the base class provides the contract.
template <typename K, typename V>
class LinkedHashMap : public HashMap<K, V> {
public:
    LinkedHashMap() : HashMap<K, V>() {}
    LinkedHashMap(Map<K, V>* m) : HashMap<K, V>(m) {}
    explicit LinkedHashMap(int initialCapacity) : HashMap<K, V>(initialCapacity) {}
    LinkedHashMap(int initialCapacity, float loadFactor)
            : HashMap<K, V>(initialCapacity, loadFactor) {}
};

}//namespace util
}//namespace java
