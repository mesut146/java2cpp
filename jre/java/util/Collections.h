#pragma once

#include <algorithm>
#include <cstdlib>
#include <vector>
#include "jre/java/lang/Object.h"
#include "jre/java/util/Arrays.h"
#include "jre/java/util/ArrayList.h"
#include "jre/java/util/Collection.h"
#include "jre/java/util/Comparator.h"
#include "jre/java/util/ReverseComparator.h"
#include "jre/java/util/HashMap.h"
#include "jre/java/util/HashSet.h"
#include "jre/java/util/List.h"
#include "jre/java/util/Map.h"
#include "jre/java/util/Set.h"

namespace java{
namespace util{

class Collections {
public:
    template <typename T>
    static void sort(List<T>* list) {
        if (!list) return;
        std::vector<T> values;
        for (int i = 0; i < list->size(); ++i) values.push_back(list->get(i));
        std::stable_sort(values.begin(), values.end(), [](T a, T b) {
            return arraydetail::compareValues(a, b) < 0;
        });
        for (int i = 0; i < static_cast<int>(values.size()); ++i) list->set(i, values[i]);
    }

    template <typename T, typename C>
    static void sort(List<T>* list, C* comparator) {
        if (!list) return;
        std::vector<T> values;
        for (int i = 0; i < list->size(); ++i) values.push_back(list->get(i));
        std::stable_sort(values.begin(), values.end(), [comparator](T a, T b) {
            return comparator && comparator->compare(a, b) < 0;
        });
        for (int i = 0; i < static_cast<int>(values.size()); ++i) list->set(i, values[i]);
    }

    template <typename T>
    static void reverse(List<T>* list) {
        if (!list) return;
        int left = 0, right = list->size() - 1;
        while (left < right) {
            T tmp = list->get(left);
            list->set(left, list->get(right));
            list->set(right, tmp);
            ++left;
            --right;
        }
    }

    template <typename T, typename C>
    static T max(Collection<T>* collection, C* comparator) {
        T best = T();
        if (!collection) return best;
        for (int i = 0; i < collection->size(); ++i) {
            T value = collection->get(i);
            if (i == 0 || comparator->compare(value, best) > 0) best = value;
        }
        return best;
    }

    template <typename T, typename C>
    static T min(Collection<T>* collection, C* comparator) {
        T best = T();
        if (!collection) return best;
        for (int i = 0; i < collection->size(); ++i) {
            T value = collection->get(i);
            if (i == 0 || comparator->compare(value, best) < 0) best = value;
        }
        return best;
    }

    template <typename T>
    static T max(Collection<T>* collection) {
        T best = T();
        if (!collection) return best;
        for (int i = 0; i < collection->size(); ++i) {
            T value = collection->get(i);
            if (i == 0 || arraydetail::compareValues(value, best) > 0) best = value;
        }
        return best;
    }

    template <typename T>
    static T min(Collection<T>* collection) {
        T best = T();
        if (!collection) return best;
        for (int i = 0; i < collection->size(); ++i) {
            T value = collection->get(i);
            if (i == 0 || arraydetail::compareValues(value, best) < 0) best = value;
        }
        return best;
    }

    //Collections.disjoint: true when no element is equal across the two collections
    template <typename T>
    static bool disjoint(Collection<T>* first, Collection<T>* second) {
        if (!first || !second) return true;
        for (int i = 0; i < first->size(); ++i) {
            T value = first->get(i);
            for (int j = 0; j < second->size(); ++j) {
                T other = second->get(j);
                if (value == other || (value && other && value->equals(other))) return false;
            }
        }
        return true;
    }

    template <typename T>
    static int frequency(Collection<T>* collection, java::lang::Object* value) {
        int count = 0;
        if (!collection) return count;
        for (int i = 0; i < collection->size(); ++i) {
            T item = collection->get(i);
            if (item == value || (item && value && item->equals(value))) ++count;
        }
        return count;
    }

    template <typename T>
    static List<T>* singletonList(T value) {
        List<T>* list = new ArrayList<T>();
        list->add(value);
        return list;
    }

    template <typename T>
    static List<T>* emptyList() { return new ArrayList<T>(); }

    template <typename K, typename V>
    static Map<K, V>* singletonMap(K key, V value) {
        Map<K, V>* map = new HashMap<K, V>();
        map->put(key, value);
        return map;
    }

    template <typename T>
    static Set<T>* singleton(T value) {
        Set<T>* set = new HashSet<T>();
        set->add(value);
        return set;
    }

    template <typename T>
    static Set<T>* emptySet() { return new HashSet<T>(); }

    template <typename K, typename V>
    static Map<K, V>* emptyMap() { return new HashMap<K, V>(); }

    template <typename T>
    static List<T>* nCopies(int count, T value) {
        List<T>* list = new ArrayList<T>();
        for (int i = 0; i < count; ++i) list->add(value);
        return list;
    }

    template <typename T>
    static void swap(List<T>* list, int i, int j) {
        if (!list) return;
        T tmp = list->get(i);
        list->set(i, list->get(j));
        list->set(j, tmp);
    }

    template <typename T>
    static void shuffle(List<T>* list) {
        if (!list) return;
        for (int i = list->size() - 1; i > 0; --i) {
            int j = std::rand() % (i + 1);
            swap(list, i, j);
        }
    }

    template <typename T>
    static void rotate(List<T>* list, int distance) {
        if (!list || list->isEmpty()) return;
        int n = list->size();
        int d = ((distance % n) + n) % n;
        if (d == 0) return;
        std::vector<T> values;
        for (int i = 0; i < n; ++i) values.push_back(list->get(i));
        for (int i = 0; i < n; ++i) list->set(i, values[(i + n - d) % n]);
    }

    template <typename T>
    static void fill(List<T>* list, T value) {
        if (!list) return;
        for (int i = 0; i < list->size(); ++i) list->set(i, value);
    }

    template <typename T>
    static void copy(List<T>* destination, List<T>* source) {
        if (!destination || !source) return;
        for (int i = 0; i < source->size(); ++i) {
            if (i < destination->size()) destination->set(i, source->get(i));
            else destination->add(source->get(i));
        }
    }

    template <typename T>
    static bool replaceAll(List<T>* list, T oldValue, T newValue) {
        if (!list) return false;
        bool changed = false;
        for (int i = 0; i < list->size(); ++i) {
            T value = list->get(i);
            if (value == oldValue || (value && oldValue && value->equals(oldValue))) {
                list->set(i, newValue);
                changed = true;
            }
        }
        return changed;
    }

    template <typename T>
    static bool addAll(List<T>* list, std::vector<T>* values) {
        if (!list || !values) return false;
        bool changed = false;
        for (T value : *values) changed |= list->add(value);
        return changed;
    }

    template <typename T>
    static bool addAll(Set<T>* set, std::vector<T>* values) {
        if (!set || !values) return false;
        bool changed = false;
        for (T value : *values) changed |= set->add(value);
        return changed;
    }

    template <typename T>
    static int binarySearch(List<T>* list, T key) {
        if (!list) return -1;
        int lo = 0, hi = list->size() - 1;
        while (lo <= hi) {
            int mid = lo + (hi - lo) / 2;
            int cmp = arraydetail::compareValues(list->get(mid), key);
            if (cmp < 0) lo = mid + 1;
            else if (cmp > 0) hi = mid - 1;
            else return mid;
        }
        return -(lo + 1);
    }

    //the JRE collections are already mutable and unguarded; these wrappers
    //preserve the Java API surface without changing the representation
    template <typename T>
    static List<T>* unmodifiableList(List<T>* list) { return list; }
    template <typename T>
    static Set<T>* unmodifiableSet(Set<T>* set) { return set; }
    template <typename T>
    static Collection<T>* unmodifiableCollection(Collection<T>* collection) { return collection; }
    template <typename K, typename V>
    static Map<K, V>* unmodifiableMap(Map<K, V>* map) { return map; }

    template <typename T>
    static Comparator<T>* reverseOrder() { return new ReverseComparator<T>(); }
    template <typename T>
    static Comparator<T>* reverseOrder(Comparator<T>* inner) { return new ReverseComparator<T>(inner); }
    template <typename T>
    static List<T>* synchronizedList(List<T>* list) { return list; }
    template <typename T>
    static Set<T>* synchronizedSet(Set<T>* set) { return set; }
    template <typename K, typename V>
    static Map<K, V>* synchronizedMap(Map<K, V>* map) { return map; }
    template <typename T>
    static List<T>* checkedList(List<T>* list, java::lang::Object*) { return list; }
    template <typename T>
    static Set<T>* checkedSet(Set<T>* set, java::lang::Object*) { return set; }
    template <typename K, typename V>
    static Map<K, V>* checkedMap(Map<K, V>* map, java::lang::Object*, java::lang::Object*) { return map; }
};

}//namespace util
}//namespace java
