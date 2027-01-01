#ifndef LIBRETRODROID_FRAMEMETER_H
#define LIBRETRODROID_FRAMEMETER_H

#include <algorithm>
#include <chrono>
#include <cstddef>
#include <cstdint>
#include <vector>

#include <dlfcn.h>
#include <sys/resource.h>
#include <unistd.h>

namespace libretrodroid {

/**
 * Times what the emulated console takes per frame, and tells Android about it. Otherwise the system sees a thread
 * that sleeps most of the time and gives it a slow core, right until a heavy frame comes and arrives late.
 */
class FrameMeter {
public:
    using Clock = std::chrono::steady_clock;

    /** [share] is the part of the time of a frame that Android should aim for. */
    explicit FrameMeter(double share) : share(share) {}
    FrameMeter(const FrameMeter&) = delete;
    FrameMeter& operator=(const FrameMeter&) = delete;
    ~FrameMeter() { closeSession(); }

    void begin() { started = Clock::now(); }

    /** [budget] is how long the frame may take, in nanoseconds. */
    void end(int64_t budget) {
        int64_t spent = std::chrono::duration_cast<std::chrono::nanoseconds>(Clock::now() - started).count();
        report(std::max<int64_t>(spent, 1), budget);

        recentFrame += ((double) spent - recentFrame) / 16;

        // The first frames include the loading of the game.
        if (++seen <= WARM_UP_FRAMES) return;
        frames++;
        total += spent;
        worst = std::max(worst, spent);
        if (spent > budget * 2) stalls++;
    }

    /** What the last frames took, in nanoseconds. */
    double recent() const { return recentFrame; }

    /** Average and worst frame in milliseconds, long pauses, and frames counted. */
    std::vector<float> stats() const {
        float average = frames > 0 ? (float) total / (float) frames / 1e6f : 0.0f;
        return { average, (float) worst / 1e6f, (float) stalls, (float) frames };
    }

private:
    static constexpr int64_t WARM_UP_FRAMES = 300;

    // Android 13 and newer. Looked up by name because the app also runs on older versions.
    using GetManager = void* (*)();
    using CreateSession = void* (*)(void*, const int32_t*, size_t, int64_t);
    using ReportDuration = int (*)(void*, int64_t);
    using CloseSession = void (*)(void*);

    void report(int64_t spent, int64_t budget) {
        if (session == nullptr || thread != gettid()) openSession(budget);
        if (session != nullptr) reportDuration(session, spent);
    }

    void openSession(int64_t budget) {
        int32_t current = gettid();
        if (thread == current) return;
        closeSession();
        thread = current;
        // The game comes before everything else the app does, like the display does for the system.
        setpriority(PRIO_PROCESS, 0, -8);

        void* library = dlopen("libandroid.so", RTLD_NOW);
        if (library == nullptr) return;
        auto getManager = (GetManager) dlsym(library, "APerformanceHint_getManager");
        auto createSession = (CreateSession) dlsym(library, "APerformanceHint_createSession");
        reportDuration = (ReportDuration) dlsym(library, "APerformanceHint_reportActualWorkDuration");
        closeFunction = (CloseSession) dlsym(library, "APerformanceHint_closeSession");
        if (getManager == nullptr || createSession == nullptr || reportDuration == nullptr || closeFunction == nullptr) {
            return;
        }

        void* manager = getManager();
        if (manager != nullptr) session = createSession(manager, &current, 1, std::max<int64_t>((int64_t) ((double) budget * share), 1));
    }

    void closeSession() {
        if (session != nullptr) closeFunction(session);
        session = nullptr;
    }

    const double share;
    Clock::time_point started;
    int64_t seen = 0;
    int64_t frames = 0;
    int64_t total = 0;
    int64_t worst = 0;
    int64_t stalls = 0;
    double recentFrame = 0;

    int32_t thread = 0;
    void* session = nullptr;
    ReportDuration reportDuration = nullptr;
    CloseSession closeFunction = nullptr;
};

} // namespace libretrodroid

#endif // LIBRETRODROID_FRAMEMETER_H
