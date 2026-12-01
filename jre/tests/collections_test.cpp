#include "jre_check.h"

#include "jre/java/lang/Integer.h"
#include "jre/java/lang/String.h"
#include "jre/java/util/ArrayList.h"
#include "jre/java/util/Arrays.h"
#include "jre/java/util/Collections.h"
#include "jre/java/util/HashMap.h"
#include "jre/java/util/HashSet.h"
#include "jre/java/util/Iterator.h"
#include "jre/java/util/LinkedList.h"
#include "jre/java/util/TreeMap.h"
#include "jre/java/util/TreeSet.h"

#include <initializer_list>
#include <vector>

using jre_test::s;

namespace {

java::util::ArrayList<java::lang::Integer*>* ints(std::initializer_list<int> values) {
    java::util::ArrayList<java::lang::Integer*>* list =
            new java::util::ArrayList<java::lang::Integer*>();
    for (int value : values) list->add(java::lang::Integer::valueOf(value));
    return list;
}

}//namespace

void collections_tests() {
    java::util::ArrayList<java::lang::Integer*>* list = ints({3, 1, 2});
    JRE_CHECK(list->size() == 3);
    JRE_CHECK(list->get(0)->intValue() == 3);
    JRE_CHECK(list->contains(java::lang::Integer::valueOf(2)));
    JRE_CHECK(list->indexOf(java::lang::Integer::valueOf(1)) == 1);
    JRE_CHECK_TEXT(list->toString(), "[3, 1, 2]");

    list->set(1, java::lang::Integer::valueOf(9));
    JRE_CHECK(list->get(1)->intValue() == 9);
    list->add(1, java::lang::Integer::valueOf(7));
    JRE_CHECK(list->size() == 4);
    JRE_CHECK(list->remove(1)->intValue() == 7);
    JRE_CHECK(list->size() == 3);

    java::util::Collections::sort(list);
    JRE_CHECK(list->get(0)->intValue() == 2);
    JRE_CHECK(list->get(2)->intValue() == 9);
    java::util::Collections::reverse(list);
    JRE_CHECK(list->get(0)->intValue() == 9);

    java::util::ArrayList<java::lang::Integer*>* copy = ints({9, 3, 2});
    JRE_CHECK(list->equals(copy));
    JRE_CHECK(list->hashCode() == copy->hashCode());

    int count = 0;
    for (java::util::Iterator* it = list->iterator(); it->hasNext(); ) {
        java::lang::Object* item = it->next();
        JRE_CHECK(item != nullptr);
        ++count;
    }
    JRE_CHECK(count == 3);

    java::util::LinkedList<java::lang::String*>* deque =
            new java::util::LinkedList<java::lang::String*>();
    deque->addLast(s("b"));
    deque->addFirst(s("a"));
    deque->addLast(s("c"));
    JRE_CHECK_TEXT(deque->getFirst(), "a");
    JRE_CHECK_TEXT(deque->getLast(), "c");
    JRE_CHECK_TEXT(deque->removeFirst(), "a");
    JRE_CHECK_TEXT(deque->peek(), "b");
    JRE_CHECK(deque->size() == 2);

    java::util::HashSet<java::lang::String*>* set =
            new java::util::HashSet<java::lang::String*>();
    JRE_CHECK(set->add(s("x")));
    JRE_CHECK(!set->add(s("x")));
    JRE_CHECK(set->add(s("y")));
    JRE_CHECK(set->size() == 2);
    JRE_CHECK(set->contains(s("y")));
    JRE_CHECK(set->remove(s("x")));
    JRE_CHECK(set->size() == 1);

    java::util::TreeSet<java::lang::Integer*>* sorted =
            new java::util::TreeSet<java::lang::Integer*>();
    sorted->add(java::lang::Integer::valueOf(5));
    sorted->add(java::lang::Integer::valueOf(1));
    sorted->add(java::lang::Integer::valueOf(3));
    JRE_CHECK(sorted->get(0)->intValue() == 1);
    JRE_CHECK(sorted->get(2)->intValue() == 5);

    java::util::HashMap<java::lang::String*, java::lang::Integer*>* map =
            new java::util::HashMap<java::lang::String*, java::lang::Integer*>();
    JRE_CHECK(map->put(s("one"), java::lang::Integer::valueOf(1)) == nullptr);
    map->put(s("two"), java::lang::Integer::valueOf(2));
    JRE_CHECK(map->size() == 2);
    JRE_CHECK(map->containsKey(s("one")));
    JRE_CHECK(map->get(s("two"))->intValue() == 2);
    JRE_CHECK(map->getOrDefault(s("missing"), java::lang::Integer::valueOf(0))->intValue() == 0);
    JRE_CHECK(map->putIfAbsent(s("one"), java::lang::Integer::valueOf(11))->intValue() == 1);
    JRE_CHECK(map->keySet()->size() == 2);
    JRE_CHECK(map->values()->size() == 2);
    JRE_CHECK(map->entrySet()->size() == 2);
    JRE_CHECK(map->remove(s("one"))->intValue() == 1);
    JRE_CHECK(map->size() == 1);

    java::util::TreeMap<java::lang::Integer*, java::lang::String*>* tree =
            new java::util::TreeMap<java::lang::Integer*, java::lang::String*>();
    tree->put(java::lang::Integer::valueOf(2), s("b"));
    tree->put(java::lang::Integer::valueOf(1), s("a"));
    tree->put(java::lang::Integer::valueOf(3), s("c"));
    JRE_CHECK(tree->firstKey()->intValue() == 1);
    JRE_CHECK_TEXT(tree->get(java::lang::Integer::valueOf(3)), "c");

    JRE_CHECK(java::util::Collections::disjoint(ints({1, 2, 3}), ints({4, 5})));
    JRE_CHECK(!java::util::Collections::disjoint(ints({1, 2, 3}), ints({3, 4})));

    std::vector<java::lang::Integer*>* values =
            new std::vector<java::lang::Integer*>{java::lang::Integer::valueOf(2),
                    java::lang::Integer::valueOf(1)};
    java::util::List<java::lang::Integer*>* wrapped = java::util::Arrays::asList(values);
    java::util::Collections::sort(wrapped);
    JRE_CHECK(wrapped->get(0)->intValue() == 1);
    JRE_CHECK(wrapped->get(1)->intValue() == 2);
}
