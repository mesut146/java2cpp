# Hand-written Java runtime (default JRE mode), built as its own static
# library: a generated project adds this directory with add_subdirectory(jre)
# and links j2cppjre into mylib.
#
# The runtime sources include the generated common.h and the lib/ stubs, both
# provided by the project root one level up. When this directory is configured
# standalone (no generated project around it) an empty common.h stub is
# generated instead, so the jre headers still compile on their own.
#
# Standalone configuration also builds the C++-only test suite in tests/:
#   cmake -S jre -B build && cmake --build build -j && ctest --test-dir build
# Those tests never invoke the Java converter; they link j2cppjre directly.
cmake_minimum_required(VERSION 3.10)

if (CMAKE_CURRENT_SOURCE_DIR STREQUAL CMAKE_SOURCE_DIR)
    project(j2cppjre CXX)
    set(CMAKE_CXX_STANDARD 17)
    set(CMAKE_CXX_STANDARD_REQUIRED ON)
    set(CMAKE_CXX_EXTENSIONS OFF)
endif ()

file(GLOB_RECURSE J2CPP_JRE_SOURCES "${CMAKE_CURRENT_SOURCE_DIR}/*.cpp")
# the test suite has its own main(); never compile it into the runtime library
list(FILTER J2CPP_JRE_SOURCES EXCLUDE REGEX "/tests/")

add_library(j2cppjre STATIC ${J2CPP_JRE_SOURCES})
target_include_directories(j2cppjre PUBLIC
    "${CMAKE_CURRENT_SOURCE_DIR}/.."
    "${CMAKE_CURRENT_SOURCE_DIR}/../cppRt")

if (NOT EXISTS "${CMAKE_CURRENT_SOURCE_DIR}/../common.h")
    file(WRITE "${CMAKE_CURRENT_BINARY_DIR}/j2cppjre_stub_common/common.h" "#pragma once\n")
    target_include_directories(j2cppjre PUBLIC
        "${CMAKE_CURRENT_BINARY_DIR}/j2cppjre_stub_common")
endif ()

if (CMAKE_CURRENT_SOURCE_DIR STREQUAL CMAKE_SOURCE_DIR)
    include(CTest)
    option(J2CPP_JRE_HEADER_CHECK "compile every jre header in isolation" OFF)
    if (J2CPP_JRE_HEADER_CHECK)
        #one translation unit per header: catches a header that misses its own
        #includes instead of only failing in whatever includes it first
        set(_j2cpp_header_dir "${CMAKE_CURRENT_BINARY_DIR}/header_check")
        file(MAKE_DIRECTORY "${_j2cpp_header_dir}")
        file(GLOB_RECURSE J2CPP_JRE_HEADERS RELATIVE
            "${CMAKE_CURRENT_SOURCE_DIR}/.." "${CMAKE_CURRENT_SOURCE_DIR}/*.h")
        set(_j2cpp_header_tus "")
        foreach (header IN LISTS J2CPP_JRE_HEADERS)
            string(MAKE_C_IDENTIFIER "${header}" _id)
            set(_tu "${_j2cpp_header_dir}/${_id}.cpp")
            file(WRITE "${_tu}" "#include \"${header}\"\n")
            list(APPEND _j2cpp_header_tus "${_tu}")
        endforeach ()
        add_library(j2cppjre_headers OBJECT ${_j2cpp_header_tus})
        target_link_libraries(j2cppjre_headers PRIVATE j2cppjre)
    endif ()

    if (BUILD_TESTING)
        add_subdirectory(tests)
    endif ()
endif ()
