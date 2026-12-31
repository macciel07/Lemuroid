#include "rewindbuffer.h"

#include <algorithm>

namespace libretrodroid {

void RewindBuffer::setInterval(unsigned value) {
    interval = value;
    clear();
}

void RewindBuffer::clear() {
    deltas.clear();
    storedBytes = 0;
    hasCurrent = false;
    steps = 0;
    stateSize = 0;
}

void RewindBuffer::capture(const SerializeSize& serializeSize, const Serialize& serialize) {
    stepsBack = 0;
    if (interval == 0 || ++steps < interval) return;
    steps = 0;

    // Asking for the size is as expensive as saving, so we only do it when the last one stops working.
    if (stateSize == 0) {
        stateSize = serializeSize();
        if (stateSize == 0) return;
        current.assign((stateSize + 7) / 8, 0);
        incoming.assign(current.size(), 0);
    }

    if (!serialize(incoming.data(), stateSize)) {
        clear();
        return;
    }

    if (hasCurrent) {
        auto delta = encode(current, incoming);
        storedBytes += delta.size() * sizeof(uint32_t);
        deltas.push_back(std::move(delta));
        while (storedBytes > MAX_BYTES && !deltas.empty()) {
            storedBytes -= deltas.front().size() * sizeof(uint32_t);
            deltas.pop_front();
        }
    }
    std::swap(current, incoming);
    hasCurrent = true;
}

bool RewindBuffer::stepBack(const Unserialize& unserialize) {
    if (interval == 0 || !hasCurrent || deltas.empty()) return false;
    if (stepsBack++ % std::max(interval / 2, 1u) != 0) return false;
    apply(deltas.back(), current);
    storedBytes -= deltas.back().size() * sizeof(uint32_t);
    deltas.pop_back();
    steps = 0;
    return unserialize(current.data(), stateSize);
}

// Layout: [equal words to skip][changed words n][n times the xor of the word, low half first]...
std::vector<uint32_t> RewindBuffer::encode(const std::vector<uint64_t>& older, const std::vector<uint64_t>& newer) {
    std::vector<uint32_t> result;
    result.reserve(4096);
    size_t count = older.size();
    size_t i = 0;
    while (i < count) {
        size_t start = i;
        while (i < count && older[i] == newer[i]) i++;
        if (i == count) break;
        result.push_back((uint32_t) (i - start));

        size_t lengthIndex = result.size();
        result.push_back(0);
        size_t changed = i;
        while (i < count && older[i] != newer[i]) {
            uint64_t value = older[i] ^ newer[i];
            result.push_back((uint32_t) value);
            result.push_back((uint32_t) (value >> 32));
            i++;
        }
        result[lengthIndex] = (uint32_t) (i - changed);
    }
    result.shrink_to_fit();
    return result;
}

void RewindBuffer::apply(const std::vector<uint32_t>& delta, std::vector<uint64_t>& state) {
    size_t position = 0;
    size_t i = 0;
    while (i + 1 < delta.size()) {
        position += delta[i++];
        uint32_t changed = delta[i++];
        for (uint32_t n = 0; n < changed; n++, i += 2) {
            state[position++] ^= (uint64_t) delta[i] | ((uint64_t) delta[i + 1] << 32);
        }
    }
}

} //namespace libretrodroid
