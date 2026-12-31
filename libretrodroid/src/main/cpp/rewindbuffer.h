#ifndef LIBRETRODROID_REWINDBUFFER_H
#define LIBRETRODROID_REWINDBUFFER_H

#include <cstddef>
#include <cstdint>
#include <deque>
#include <functional>
#include <vector>

namespace libretrodroid {

/**
 * Remembers the recent past of a game. Only the newest state is kept whole; every older one is stored as its
 * difference from the next, which for a handheld console is a tiny fraction of the full state.
 */
class RewindBuffer {
public:
    using Serialize = std::function<bool(void*, size_t)>;
    using SerializeSize = std::function<size_t()>;
    using Unserialize = std::function<bool(const void*, size_t)>;

    /** How many steps go between two remembered states. Zero turns rewinding off. */
    void setInterval(unsigned value);
    void clear();

    /** Call once per step. It decides by itself when a state is worth keeping. */
    void capture(const SerializeSize& serializeSize, const Serialize& serialize);

    /**
     * Call once per frame while going back. Loads an older state whenever it is time for one, so that time runs
     * backwards at twice the normal speed. Returns false when the picture should stay as it is.
     */
    bool stepBack(const Unserialize& unserialize);

private:
    static constexpr size_t MAX_BYTES = 160u * 1024u * 1024u;

    static std::vector<uint32_t> encode(const std::vector<uint64_t>& older, const std::vector<uint64_t>& newer);
    static void apply(const std::vector<uint32_t>& delta, std::vector<uint64_t>& state);

    unsigned interval = 0;
    unsigned steps = 0;
    unsigned stepsBack = 0;
    size_t stateSize = 0;
    size_t storedBytes = 0;
    bool hasCurrent = false;
    std::vector<uint64_t> current;
    std::vector<uint64_t> incoming;
    std::deque<std::vector<uint32_t>> deltas;
};

} //namespace libretrodroid

#endif //LIBRETRODROID_REWINDBUFFER_H
