# C++-only runtime tests: no Java sources and no converter involved, they link
# the hand-written runtime directly.
add_executable(jre_tests
    main.cpp
    string_test.cpp
    collections_test.cpp
    exception_test.cpp
    object_test.cpp
    lang_test.cpp
    time_io_test.cpp)

target_link_libraries(jre_tests PRIVATE j2cppjre)

add_test(NAME jre_tests COMMAND jre_tests)
