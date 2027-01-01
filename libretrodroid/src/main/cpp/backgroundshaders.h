#ifndef LIBRETRODROID_BACKGROUNDSHADERS_H
#define LIBRETRODROID_BACKGROUNDSHADERS_H

#include <EGL/egl.h>
#include <GLES3/gl32.h>

#include <atomic>
#include <condition_variable>
#include <cstdint>
#include <deque>
#include <filesystem>
#include <memory>
#include <mutex>
#include <string>
#include <thread>
#include <unordered_map>
#include <unordered_set>
#include <vector>

namespace libretrodroid {

/**
 * Builds the effects of 3DS games away from the thread that runs the game.
 *
 * The engine builds a program for every new combination of effects right when it needs it, and the whole game waits for
 * the driver. It asks us for every OpenGL function though, so here it gets our own version of the few that matter. They
 * take note of what to build, hand it to a worker with a shared context and leave out what would be drawn with it until
 * it is ready, usually a few frames later. Finished programs are kept on disk, one file each, and the engine's own list
 * of known programs only holds a token that points to them, so the next time they all load with the game.
 *
 * Only programs made from the game's own effects are treated like this. Others are needed right away.
 */
class BackgroundShaders {
public:
    struct Stats {
        unsigned built = 0;
        unsigned pending = 0;
        unsigned failed = 0;
    };

    static BackgroundShaders& getInstance();

    BackgroundShaders(const BackgroundShaders&) = delete;
    BackgroundShaders& operator=(const BackgroundShaders&) = delete;

    /** With the context of the engine current, before it loads its functions. */
    void start(const std::string& folder);
    void stop();
    void onFrame();
    Stats getStats();

    /** What the engine gets when it asks for a function. */
    static void (*getProcAddress(const char* name))();

private:
    struct Key {
        uint64_t high = 0;
        uint64_t low = 0;
    };

    struct Source {
        GLenum type = 0;
        std::shared_ptr<const std::string> text;
    };

    enum class State { Pending, Ready, Failed };

    struct Program {
        GLuint handle = 0;
        Key key;
        std::vector<Source> sources;
        std::atomic<State> state { State::Pending };
    };

    struct Worker {
        EGLContext context = EGL_NO_CONTEXT;
        EGLSurface surface = EGL_NO_SURFACE;
        std::thread thread;
    };

    BackgroundShaders() = default;

    void work(Worker& worker);
    bool build(Program& program, std::unordered_map<std::string, GLuint>& compiled);
    bool load(GLuint handle, const Key& key);
    void save(GLuint handle, const Key& key);
    void link(GLuint handle);
    bool drawable();
    std::filesystem::path fileOf(const Key& key) const;
    std::shared_ptr<Program> find(GLuint handle) const;

    static Key hash(const std::vector<Source>& sources);
    static bool linked(GLuint handle);

    static void GL_APIENTRY shaderSource(GLuint shader, GLsizei count, const GLchar* const* text, const GLint* length);
    static void GL_APIENTRY compileShader(GLuint shader);
    static void GL_APIENTRY getShaderiv(GLuint shader, GLenum name, GLint* value);
    static void GL_APIENTRY deleteShader(GLuint shader);
    static void GL_APIENTRY attachShader(GLuint program, GLuint shader);
    static void GL_APIENTRY detachShader(GLuint program, GLuint shader);
    static void GL_APIENTRY linkProgram(GLuint program);
    static void GL_APIENTRY getProgramiv(GLuint program, GLenum name, GLint* value);
    static void GL_APIENTRY getProgramBinary(GLuint program, GLsizei size, GLsizei* length, GLenum* format, void* data);
    static void GL_APIENTRY programBinary(GLuint program, GLenum format, const void* data, GLsizei length);
    static void GL_APIENTRY deleteProgram(GLuint program);
    static void GL_APIENTRY useProgram(GLuint program);
    static void GL_APIENTRY drawArrays(GLenum mode, GLint first, GLsizei count);
    static void GL_APIENTRY drawElements(GLenum mode, GLsizei count, GLenum type, const void* indices);
    static void GL_APIENTRY drawRangeElements(
        GLenum mode, GLuint start, GLuint end, GLsizei count, GLenum type, const void* indices);
    static void GL_APIENTRY drawElementsBaseVertex(
        GLenum mode, GLsizei count, GLenum type, const void* indices, GLint base);
    static void GL_APIENTRY drawRangeElementsBaseVertex(
        GLenum mode, GLuint start, GLuint end, GLsizei count, GLenum type, const void* indices, GLint base);

    // Only touched by the thread of the engine.
    bool active = false;
    std::unordered_map<GLuint, Source> shaders;
    std::unordered_map<GLuint, std::vector<Source>> attached;
    std::unordered_map<GLuint, std::shared_ptr<Program>> programs;
    std::shared_ptr<Program> waiting;
    int64_t loadingBudget = 0;
    GLenum tokenFormat = 0;

    EGLDisplay display = EGL_NO_DISPLAY;
    std::filesystem::path folder;
    std::vector<std::unique_ptr<Worker>> workers;

    std::mutex mutex;
    std::condition_variable wake;
    std::condition_variable finished;
    std::deque<std::shared_ptr<Program>> queue;
    std::unordered_set<std::string> stored;
    bool stopping = false;
    std::atomic<unsigned> built { 0 };
    std::atomic<unsigned> pending { 0 };
    std::atomic<unsigned> failed { 0 };
};

} // namespace libretrodroid

#endif // LIBRETRODROID_BACKGROUNDSHADERS_H
