/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
#pragma once

#include <cstdint>
#include <dlfcn.h>
#include <pthread.h>
#include <sys/resource.h>
#include <time.h>
#include <unistd.h>

/**
 * Tells Android what the drawing thread is for: it gets a display priority, and the phone hears how much work
 * each frame was, so it can pick the right processor speed for it. The hint functions exist from Android 13 on;
 * without them only the priority is set.
 */
class FramePacer {
public:
    FramePacer() {
        pthread_setname_np(pthread_self(), "OeziEngine");
        setpriority(PRIO_PROCESS, 0, -8); // THREAD_PRIORITY_URGENT_DISPLAY
        void* lib = dlopen("libandroid.so", RTLD_NOW);
        if (!lib) return;
        auto getManager = (void* (*)())dlsym(lib, "APerformanceHint_getManager");
        auto createSession = (void* (*)(void*, const int32_t*, size_t, int64_t))dlsym(lib, "APerformanceHint_createSession");
        report = (int (*)(void*, int64_t))dlsym(lib, "APerformanceHint_reportActualWorkDuration");
        closeSession = (void (*)(void*))dlsym(lib, "APerformanceHint_closeSession");
        if (!getManager || !createSession || !report || !closeSession) return;
        void* manager = getManager();
        if (!manager) return;
        const int32_t self = gettid();
        session = createSession(manager, &self, 1, TARGET_NS);
    }

    ~FramePacer() { if (session) closeSession(session); }

    FramePacer(const FramePacer&) = delete;
    FramePacer& operator=(const FramePacer&) = delete;

    void begin() { start = worked(); }

    void end() {
        if (!session) return;
        const int64_t ns = worked() - start;
        if (ns > 0) report(session, ns);
    }

private:
    // Processor time, not the time on the clock: waiting for the display is no work, and reporting it would
    // make the phone run faster and hotter for nothing
    static int64_t worked() {
        timespec t{};
        clock_gettime(CLOCK_THREAD_CPUTIME_ID, &t);
        return t.tv_sec * 1'000'000'000LL + t.tv_nsec;
    }

    static constexpr int64_t TARGET_NS = 2'000'000;
    void* session = nullptr;
    int (*report)(void*, int64_t) = nullptr;
    void (*closeSession)(void*) = nullptr;
    int64_t start = 0;
};
