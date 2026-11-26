# Hand-written Java runtime (default JRE mode), built as its own static
# library: a generated project adds this directory with add_subdirectory(jre)
# and links j2cppjre into mylib.
#
# The runtime sources include the generated common.h and the lib/ stubs, both
# provided by the project root one level up. When this directory is configured
# standalone (no generated project around it) an empty common.h stub is
# generated instead, so the jre headers still compile on their own.
cmake_minimum_required(VERSION 3.10)
if (CMAKE_CURRENT_SOURCE_DIR STREQUAL CMAKE_SOURCE_DIR)
    project(j2cppjre CXX)
    set(CMAKE_CXX_STANDARD 17)
    set(CMAKE_CXX_STANDARD_REQUIRED ON)
    set(CMAKE_CXX_EXTENSIONS OFF)
endif ()

file(GLOB_RECURSE J2CPP_JRE_SOURCES "${CMAKE_CURRENT_SOURCE_DIR}/*.cpp")

add_library(j2cppjre STATIC ${J2CPP_JRE_SOURCES})
target_include_directories(j2cppjre PUBLIC
    "${CMAKE_CURRENT_SOURCE_DIR}/.."
    "${CMAKE_CURRENT_SOURCE_DIR}/../cppRt")

if (NOT EXISTS "${CMAKE_CURRENT_SOURCE_DIR}/../common.h")
    file(WRITE "${CMAKE_CURRENT_BINARY_DIR}/j2cppjre_stub_common/common.h" "#pragma once\n")
    target_include_directories(j2cppjre PRIVATE "${CMAKE_CURRENT_BINARY_DIR}/j2cppjre_stub_common")
endif ()
