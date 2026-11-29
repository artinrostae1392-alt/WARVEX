cmake_minimum_required(VERSION 3.22.1)
project(warvex_node)

if(NOT NODE_MOBILE_ROOT)
    message(FATAL_ERROR "NODE_MOBILE_ROOT must point to the extracted Node.js Mobile SDK")
endif()

file(GLOB_RECURSE NODE_LIBRARIES "${NODE_MOBILE_ROOT}/*/libnode.so")

set(NODE_LIBRARY "")
foreach(candidate IN LISTS NODE_LIBRARIES)
    if(candidate MATCHES "/${ANDROID_ABI}/libnode\\.so$")
        set(NODE_LIBRARY "${candidate}")
        break()
    endif()
endforeach()

if(NOT NODE_LIBRARY)
    message(FATAL_ERROR "Node.js Mobile SDK is missing libnode.so for ${ANDROID_ABI}")
endif()

add_library(node-mobile SHARED IMPORTED)
set_target_properties(node-mobile PROPERTIES IMPORTED_LOCATION "${NODE_LIBRARY}")

add_library(warvex-node SHARED native-lib.cpp)
target_compile_options(warvex-node PRIVATE -Wall -Wextra)
target_link_options(warvex-node PRIVATE "-Wl,-z,max-page-size=16384")
target_link_libraries(warvex-node node-mobile android log)
