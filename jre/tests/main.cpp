#include "jre_check.h"

#include <cstdio>

//area entry points; each file exercises one part of the runtime
void string_tests();
void collections_tests();
void exception_tests();
void object_tests();
void lang_tests();
void time_io_tests();

int main() {
    string_tests();
    collections_tests();
    exception_tests();
    object_tests();
    lang_tests();
    time_io_tests();

    int failures = jre_test::failureCount();
    if (failures == 0) {
        std::printf("jre tests: all passed\n");
        return 0;
    }
    std::printf("jre tests: %d failure(s)\n", failures);
    return 1;
}
