#include "backgroundshaders.h"
#include "log.h"

#include <chrono>
#include <cstdio>
#include <cstring>
#include <fstream>

namespace libretrodroid {

namespace {

constexpr size_t WORKERS = 2;

// Loading finished programs is quick, but not when a whole new place needs them at once.
constexpr int64_t LOADING_NANOS_PER_FRAME = 3'000'000;

// Only the effects of a game read their settings from here.
constexpr char GAME_EFFECT_MARK[] = "uniform fs_data";

struct Token {
    char mark[8];
    uint64_t high;
    uint64_t low;
};

constexpr char TOKEN_MARK[8] = { 'I', 'N', 'D', 'I', 'G', 'O', 'F', 'X' };

int64_t nanosSince(std::chrono::steady_clock::time_point start) {
    return std::chrono::duration_cast<std::chrono::nanoseconds>(std::chrono::steady_clock::now() - start).count();
}

uint64_t fnv(const void* data, size_t size, uint64_t value) {
    auto bytes = static_cast<const unsigned char*>(data);
    for (size_t i = 0; i < size; i++) value = (value ^ bytes[i]) * 1099511628211ull;
    return value;
}

std::string nameOf(uint64_t high, uint64_t low) {
    char name[40];
    snprintf(name, sizeof(name), "%016llx%016llx", (unsigned long long) high, (unsigned long long) low);
    return name;
}

} // namespace

BackgroundShaders& BackgroundShaders::getInstance() {
    static BackgroundShaders instance;
    return instance;
}

void BackgroundShaders::start(const std::string& root) {
    stop();

    EGLContext engine = eglGetCurrentContext();
    display = eglGetCurrentDisplay();
    EGLint configId = 0, version = 0, count = 0;
    EGLConfig config;
    if (engine == EGL_NO_CONTEXT || !eglQueryContext(display, engine, EGL_CONFIG_ID, &configId) ||
        !eglQueryContext(display, engine, EGL_CONTEXT_CLIENT_VERSION, &version)) {
        return;
    }
    const EGLint configAttributes[] = { EGL_CONFIG_ID, configId, EGL_NONE };
    if (!eglChooseConfig(display, configAttributes, &config, 1, &count) || count != 1) return;

    GLint formats = 0;
    glGetIntegerv(GL_NUM_PROGRAM_BINARY_FORMATS, &formats);
    if (formats > 0) {
        std::vector<GLint> supported(formats);
        glGetIntegerv(GL_PROGRAM_BINARY_FORMATS, supported.data());
        tokenFormat = supported[0];
    }

    // A program only works with the driver that made it.
    uint64_t driver = 14695981039346656037ull;
    for (GLenum name : { GL_VENDOR, GL_RENDERER, GL_VERSION }) {
        auto text = reinterpret_cast<const char*>(glGetString(name));
        if (text != nullptr) driver = fnv(text, strlen(text), driver);
    }
    std::error_code error;
    folder = std::filesystem::path(root) / nameOf(driver, 1);
    std::filesystem::create_directories(folder, error);
    for (const auto& file : std::filesystem::directory_iterator(folder, error)) {
        stored.insert(file.path().filename().string());
    }

    const EGLint contextAttributes[] = { EGL_CONTEXT_CLIENT_VERSION, version, EGL_NONE };
    const EGLint surfaceAttributes[] = { EGL_WIDTH, 1, EGL_HEIGHT, 1, EGL_NONE };
    for (size_t i = 0; i < WORKERS; i++) {
        auto worker = std::make_unique<Worker>();
        worker->context = eglCreateContext(display, config, engine, contextAttributes);
        if (worker->context == EGL_NO_CONTEXT) break;
        worker->surface = eglCreatePbufferSurface(display, config, surfaceAttributes);
        workers.push_back(std::move(worker));
    }
    if (workers.empty()) {
        LOGE("Cannot create a context to build effects in the background");
        return;
    }

    active = true;
    for (auto& worker : workers) {
        worker->thread = std::thread([this, target = worker.get()] { work(*target); });
    }
    LOGI("Building effects in the background, %zu already known", stored.size());
}

void BackgroundShaders::stop() {
    {
        std::lock_guard<std::mutex> lock(mutex);
        stopping = true;
        queue.clear();
    }
    wake.notify_all();
    for (auto& worker : workers) {
        if (worker->thread.joinable()) worker->thread.join();
        if (worker->surface != EGL_NO_SURFACE) eglDestroySurface(display, worker->surface);
        eglDestroyContext(display, worker->context);
    }
    workers.clear();
    shaders.clear();
    attached.clear();
    programs.clear();
    waiting = nullptr;
    stored.clear();
    stopping = false;
    active = false;
    built = 0;
    pending = 0;
    failed = 0;
}

void BackgroundShaders::onFrame() {
    loadingBudget = LOADING_NANOS_PER_FRAME;
}

BackgroundShaders::Stats BackgroundShaders::getStats() {
    return { built, pending, failed };
}

void BackgroundShaders::work(Worker& worker) {
    if (!eglMakeCurrent(display, worker.surface, worker.surface, worker.context)) {
        LOGE("Cannot use the background context: 0x%x", eglGetError());
    }

    // Most programs share their parts with others.
    std::unordered_map<std::string, GLuint> compiled;
    while (true) {
        std::shared_ptr<Program> program;
        {
            std::unique_lock<std::mutex> lock(mutex);
            wake.wait(lock, [this] { return stopping || !queue.empty(); });
            if (stopping) break;
            program = queue.front();
            queue.pop_front();
        }

        bool done = build(*program, compiled);
        // Other contexts only see what has been finished.
        glFinish();
        {
            std::lock_guard<std::mutex> lock(mutex);
            program->state = done ? State::Ready : State::Failed;
            pending--;
            if (!done) failed++;
        }
        finished.notify_all();
    }

    for (auto& [text, shader] : compiled) glDeleteShader(shader);
    glFinish();
    eglMakeCurrent(display, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
    eglReleaseThread();
}

bool BackgroundShaders::build(Program& program, std::unordered_map<std::string, GLuint>& compiled) {
    if (load(program.handle, program.key)) return true;

    std::vector<GLuint> parts;
    for (const auto& source : program.sources) {
        auto [entry, isNew] = compiled.try_emplace(std::to_string(source.type) + *source.text, 0);
        if (isNew) {
            entry->second = glCreateShader(source.type);
            const GLchar* text = source.text->c_str();
            glShaderSource(entry->second, 1, &text, nullptr);
            glCompileShader(entry->second);
        }
        parts.push_back(entry->second);
    }

    for (GLuint part : parts) glAttachShader(program.handle, part);
    glProgramParameteri(program.handle, GL_PROGRAM_BINARY_RETRIEVABLE_HINT, GL_TRUE);
    glLinkProgram(program.handle);
    bool success = linked(program.handle);
    if (!success) {
        char message[512] = {};
        glGetProgramInfoLog(program.handle, sizeof(message), nullptr, message);
        LOGE("Cannot build an effect: %s", message);
        for (GLuint part : parts) {
            glGetShaderInfoLog(part, sizeof(message), nullptr, message);
            if (message[0] != 0) LOGE("%s", message);
        }
    }
    for (GLuint part : parts) glDetachShader(program.handle, part);

    if (success) {
        built++;
        save(program.handle, program.key);
    }
    return success;
}

bool BackgroundShaders::load(GLuint handle, const Key& key) {
    {
        std::lock_guard<std::mutex> lock(mutex);
        if (stored.count(nameOf(key.high, key.low)) == 0) return false;
    }
    std::ifstream file(fileOf(key), std::ios::binary);
    GLenum format = 0;
    if (!file.read(reinterpret_cast<char*>(&format), sizeof(format))) return false;
    std::vector<char> data((std::istreambuf_iterator<char>(file)), std::istreambuf_iterator<char>());
    if (data.empty()) return false;

    glProgramBinary(handle, format, data.data(), (GLsizei) data.size());
    if (linked(handle)) return true;

    std::error_code error;
    std::filesystem::remove(fileOf(key), error);
    std::lock_guard<std::mutex> lock(mutex);
    stored.erase(nameOf(key.high, key.low));
    return false;
}

void BackgroundShaders::save(GLuint handle, const Key& key) {
    GLint length = 0;
    glGetProgramiv(handle, GL_PROGRAM_BINARY_LENGTH, &length);
    if (length <= 0) return;

    std::vector<char> data(length);
    GLenum format = 0;
    GLsizei written = 0;
    glGetProgramBinary(handle, length, &written, &format, data.data());
    if (written <= 0) return;

    // Half a program must never be found under its final name. Two workers may also be saving the same one.
    auto partial = fileOf(key);
    partial += "." + std::to_string(handle);
    {
        std::ofstream file(partial, std::ios::binary);
        file.write(reinterpret_cast<const char*>(&format), sizeof(format));
        file.write(data.data(), written);
        if (!file.good()) return;
    }
    std::error_code error;
    std::filesystem::rename(partial, fileOf(key), error);
    if (error) return;
    std::lock_guard<std::mutex> lock(mutex);
    stored.insert(nameOf(key.high, key.low));
}

std::filesystem::path BackgroundShaders::fileOf(const Key& key) const {
    return folder / nameOf(key.high, key.low);
}

std::shared_ptr<BackgroundShaders::Program> BackgroundShaders::find(GLuint handle) const {
    auto entry = programs.find(handle);
    return entry != programs.end() ? entry->second : nullptr;
}

BackgroundShaders::Key BackgroundShaders::hash(const std::vector<Source>& sources) {
    Key key { 14695981039346656037ull, 1469598103934665603ull };
    for (const auto& source : sources) {
        for (uint64_t* value : { &key.high, &key.low }) {
            *value = fnv(&source.type, sizeof(source.type), *value);
            *value = fnv(source.text->data(), source.text->size(), *value);
        }
    }
    return key;
}

bool BackgroundShaders::linked(GLuint handle) {
    GLint status = GL_FALSE;
    glGetProgramiv(handle, GL_LINK_STATUS, &status);
    return status == GL_TRUE;
}

void BackgroundShaders::link(GLuint handle) {
    auto program = std::make_shared<Program>();
    program->handle = handle;
    program->sources = std::move(attached[handle]);
    program->key = hash(program->sources);
    attached.erase(handle);

    bool isGameEffect = false;
    for (const auto& source : program->sources) {
        isGameEffect |= source.type == GL_FRAGMENT_SHADER && source.text->find(GAME_EFFECT_MARK) != std::string::npos;
    }
    if (!isGameEffect) {
        // What the engine draws the screen with. It may ask anything about these, so they are ordinary programs.
        std::unordered_map<std::string, GLuint> compiled;
        build(*program, compiled);
        for (auto& [text, shader] : compiled) glDeleteShader(shader);
        return;
    }

    programs[handle] = program;
    if (loadingBudget > 0) {
        auto start = std::chrono::steady_clock::now();
        bool found = load(handle, program->key);
        loadingBudget -= nanosSince(start);
        if (found) {
            program->state = State::Ready;
            return;
        }
    }

    // Names made here have to reach the other contexts.
    glFlush();
    {
        std::lock_guard<std::mutex> lock(mutex);
        queue.push_back(program);
        pending++;
    }
    wake.notify_one();
}

/** Whether the program in use is there. It only becomes the current one for the driver once it is. */
bool BackgroundShaders::drawable() {
    if (!waiting) return true;
    if (waiting->state != State::Ready) return false;
    glUseProgram(waiting->handle);
    waiting = nullptr;
    return true;
}

// ---- What the engine calls. ----

void BackgroundShaders::shaderSource(GLuint shader, GLsizei count, const GLchar* const* text, const GLint* length) {
    auto& self = getInstance();
    GLint type = 0;
    glGetShaderiv(shader, GL_SHADER_TYPE, &type);
    std::string whole;
    for (GLsizei i = 0; i < count; i++) {
        if (length != nullptr && length[i] >= 0) {
            whole.append(text[i], length[i]);
        } else {
            whole.append(text[i]);
        }
    }
    self.shaders[shader] = { (GLenum) type, std::make_shared<const std::string>(std::move(whole)) };
}

void BackgroundShaders::compileShader(GLuint) {
    // Together with the rest of the program.
}

void BackgroundShaders::getShaderiv(GLuint shader, GLenum name, GLint* value) {
    if (name == GL_COMPILE_STATUS) {
        *value = GL_TRUE;
    } else if (name == GL_INFO_LOG_LENGTH) {
        *value = 0;
    } else {
        glGetShaderiv(shader, name, value);
    }
}

void BackgroundShaders::deleteShader(GLuint shader) {
    getInstance().shaders.erase(shader);
    glDeleteShader(shader);
}

void BackgroundShaders::attachShader(GLuint program, GLuint shader) {
    auto& self = getInstance();
    auto source = self.shaders.find(shader);
    if (source != self.shaders.end()) self.attached[program].push_back(source->second);
}

void BackgroundShaders::detachShader(GLuint, GLuint) {
}

void BackgroundShaders::linkProgram(GLuint program) {
    getInstance().link(program);
}

void BackgroundShaders::getProgramiv(GLuint program, GLenum name, GLint* value) {
    auto known = getInstance().find(program);
    if (!known) {
        glGetProgramiv(program, name, value);
    } else if (name == GL_LINK_STATUS) {
        *value = known->state != State::Failed;
    } else if (name == GL_PROGRAM_BINARY_LENGTH) {
        *value = sizeof(Token);
    } else {
        *value = 0;
    }
}

void BackgroundShaders::getProgramBinary(GLuint program, GLsizei size, GLsizei* length, GLenum* format, void* data) {
    auto& self = getInstance();
    auto known = self.find(program);
    if (!known) {
        glGetProgramBinary(program, size, length, format, data);
        return;
    }
    if (size < (GLsizei) sizeof(Token)) return;
    Token token {};
    memcpy(token.mark, TOKEN_MARK, sizeof(TOKEN_MARK));
    token.high = known->key.high;
    token.low = known->key.low;
    memcpy(data, &token, sizeof(token));
    *format = self.tokenFormat;
    if (length != nullptr) *length = sizeof(Token);
}

void BackgroundShaders::programBinary(GLuint program, GLenum format, const void* data, GLsizei length) {
    auto& self = getInstance();
    if (length != sizeof(Token) || memcmp(data, TOKEN_MARK, sizeof(TOKEN_MARK)) != 0) {
        glProgramBinary(program, format, data, length);
        return;
    }
    Token token {};
    memcpy(&token, data, sizeof(token));
    auto known = std::make_shared<Program>();
    known->handle = program;
    known->key = { token.high, token.low };
    known->state = self.load(program, known->key) ? State::Ready : State::Failed;
    self.programs[program] = known;
}

void BackgroundShaders::deleteProgram(GLuint program) {
    auto& self = getInstance();
    if (auto known = self.find(program)) {
        std::unique_lock<std::mutex> lock(self.mutex);
        self.finished.wait(lock, [&] { return known->state != State::Pending; });
    }
    if (self.waiting && self.waiting->handle == program) self.waiting = nullptr;
    self.programs.erase(program);
    self.attached.erase(program);
    glDeleteProgram(program);
}

void BackgroundShaders::useProgram(GLuint program) {
    auto& self = getInstance();
    auto known = self.find(program);
    if (known && known->state != State::Ready) {
        self.waiting = known;
    } else {
        self.waiting = nullptr;
        glUseProgram(program);
    }
}

void BackgroundShaders::drawArrays(GLenum mode, GLint first, GLsizei count) {
    if (getInstance().drawable()) glDrawArrays(mode, first, count);
}

void BackgroundShaders::drawElements(GLenum mode, GLsizei count, GLenum type, const void* indices) {
    if (getInstance().drawable()) glDrawElements(mode, count, type, indices);
}

void BackgroundShaders::drawRangeElements(
    GLenum mode, GLuint start, GLuint end, GLsizei count, GLenum type, const void* indices
) {
    if (getInstance().drawable()) glDrawRangeElements(mode, start, end, count, type, indices);
}

void BackgroundShaders::drawElementsBaseVertex(
    GLenum mode, GLsizei count, GLenum type, const void* indices, GLint base
) {
    if (getInstance().drawable()) glDrawElementsBaseVertex(mode, count, type, indices, base);
}

void BackgroundShaders::drawRangeElementsBaseVertex(
    GLenum mode, GLuint start, GLuint end, GLsizei count, GLenum type, const void* indices, GLint base
) {
    if (getInstance().drawable()) glDrawRangeElementsBaseVertex(mode, start, end, count, type, indices, base);
}

void (*BackgroundShaders::getProcAddress(const char* name))() {
    using Function = void (*)();
    static const std::unordered_map<std::string, Function> REPLACED = {
        { "glShaderSource", (Function) shaderSource },
        { "glCompileShader", (Function) compileShader },
        { "glGetShaderiv", (Function) getShaderiv },
        { "glDeleteShader", (Function) deleteShader },
        { "glAttachShader", (Function) attachShader },
        { "glDetachShader", (Function) detachShader },
        { "glLinkProgram", (Function) linkProgram },
        { "glGetProgramiv", (Function) getProgramiv },
        { "glGetProgramBinary", (Function) getProgramBinary },
        { "glProgramBinary", (Function) programBinary },
        { "glDeleteProgram", (Function) deleteProgram },
        { "glUseProgram", (Function) useProgram },
        { "glDrawArrays", (Function) drawArrays },
        { "glDrawElements", (Function) drawElements },
        { "glDrawRangeElements", (Function) drawRangeElements },
        { "glDrawElementsBaseVertex", (Function) drawElementsBaseVertex },
        { "glDrawRangeElementsBaseVertex", (Function) drawRangeElementsBaseVertex },
    };
    if (getInstance().active) {
        auto replaced = REPLACED.find(name);
        if (replaced != REPLACED.end()) return replaced->second;
    }
    return eglGetProcAddress(name);
}

} // namespace libretrodroid
