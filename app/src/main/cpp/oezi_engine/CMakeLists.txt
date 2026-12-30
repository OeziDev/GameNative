# The Oezi engine: OeziPlay's own build of the part that puts a game on the screen.
# The classic engine (libvulkan_renderer.so) stays as it is; the player chooses between the two.
# Built by .github/workflows/oeziplay-engine.yml, see README.md in this folder.
cmake_minimum_required(VERSION 3.22.1)
project(OeziEngine C CXX)

set(CPP ${CMAKE_CURRENT_SOURCE_DIR}/..)
add_subdirectory(${CPP}/lsfg-vk-android/thirdparty/dxbc ${CMAKE_BINARY_DIR}/dxbc EXCLUDE_FROM_ALL)
include(${CPP}/extras/adrenotools-patched.cmake)

foreach(stage vert frag)
    add_custom_command(
        OUTPUT ${CMAKE_CURRENT_BINARY_DIR}/window_${stage}.h
        COMMAND glslangValidator -V --vn window_${stage}_code -x
                -o ${CMAKE_CURRENT_BINARY_DIR}/window_${stage}.h ${CMAKE_CURRENT_SOURCE_DIR}/window.${stage}
        DEPENDS ${CMAKE_CURRENT_SOURCE_DIR}/window.${stage})
endforeach()

file(GLOB LSFG ${CPP}/lsfg/*.cpp ${CPP}/lsfg/*.c)
add_library(oezi_engine SHARED
            vulkan_jni.cpp
            VulkanRendererContext.cpp
            VulkanRendererScanout.cpp
            VulkanRendererLsfg.cpp
            ${LSFG}
            ${CMAKE_CURRENT_BINARY_DIR}/window_vert.h
            ${CMAKE_CURRENT_BINARY_DIR}/window_frag.h)
target_include_directories(oezi_engine PRIVATE ${CMAKE_CURRENT_BINARY_DIR} ${CMAKE_CURRENT_SOURCE_DIR} ${CPP}/lsfg)
set_target_properties(oezi_engine PROPERTIES CXX_STANDARD 17 CXX_STANDARD_REQUIRED ON)
# Every phone with a Snapdragon 845 or newer has these instructions
target_compile_options(oezi_engine PRIVATE -O3 -flto=thin -march=armv8.2-a+dotprod+fp16 -Wall -Wextra
                       -fvisibility=hidden -ffunction-sections -fdata-sections)
target_link_libraries(oezi_engine log android vulkan adrenotools dxbc dl atomic)
target_link_options(oezi_engine PRIVATE -flto=thin -Wl,-z,max-page-size=16384 -Wl,--gc-sections -s)
