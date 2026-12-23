cmake_minimum_required(VERSION 3.16)
project(NexusCore VERSION 1.0.0 LANGUAGES CXX)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)
if(MSVC)
    add_compile_options(/utf-8)
endif()
add_library(nexus_core INTERFACE)
target_include_directories(nexus_core INTERFACE ${CMAKE_CURRENT_SOURCE_DIR}/include)
add_library(nexus_infra STATIC
    src/infra/ConsoleLogger.cpp
    src/infra/SyncEventBus.cpp
    src/infra/InMemoryDeviceRepo.cpp
)
target_link_libraries(nexus_infra PUBLIC nexus_core)
add_library(nexus_services STATIC
    src/services/TelemetryService.cpp
)
target_link_libraries(nexus_services PUBLIC nexus_core)
add_library(nexus_plugins STATIC
    src/plugins/ThresholdAlertPlugin.cpp
)
target_link_libraries(nexus_plugins PUBLIC nexus_core)
add_executable(nexus_app src/app/main.cpp)
target_link_libraries(nexus_app PRIVATE
    nexus_core
    nexus_infra
    nexus_services
    nexus_plugins
)
