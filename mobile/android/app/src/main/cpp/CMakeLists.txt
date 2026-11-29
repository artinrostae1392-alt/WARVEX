cmake_minimum_required(VERSION 3.22.1)
project(warvex_node)

if(NOT NODE_MOBILE_ROOT)
    message(FATAL_ERROR "NODE_MOBILE_ROOT must point to the extracted Node.js Mobile SDK")
endif()

file(GLOB_RECURSE NODE_LIBRARIES "${NODE_MOBILE_ROOT}/*/libnode.so")
file(GLOB_RECURSE NODE_HEADERS "${NODE_MOBILE_ROOT}/*/node.h")

set(NODE_LIBRARY "")
foreach(candidate IN LISTS NODE_LIBRARIES)
    if(candidate MATCHES "/${ANDROID_ABI}/libnode\\.so$")
        set(NODE_LIBRARY "${candidate}")
        break()
    endif()
endforeach()

list(LENGTH NODE_HEADERS NODE_HEADER_COUNT)
if(NOT NODE_LIBRARY OR NODE_HEADER_COUNT LESS 1)
    message(FATAL_ERROR "Node.js Mobile SDK is missing libnode.so for ${ANDROID_ABI} or node.h")
endif()

list(GET NODE_HEADERS 0 NODE_HEADER)
get_filename_component(NODE_INCLUDE_DIR "${NODE_HEADER}" DIRECTORY)

add_library(node-mobile SHARED IMPORTED)
set_target_properties(node-mobile PROPERTIES IMPORTED_LOCATION "${NODE_LIBRARY}")

add_library(warvex-node SHARED native-lib.cpp)
target_include_directories(warvex-node PRIVATE "${NODE_INCLUDE_DIR}")
target_compile_options(warvex-node PRIVATE -Wall -Wextra)
target_link_options(warvex-node PRIVATE "-Wl,-z,max-page-size=16384")
target_link_libraries(warvex-node node-mobile android log)
