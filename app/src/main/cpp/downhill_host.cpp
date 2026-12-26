#include <jni.h>
#include <dlfcn.h>
#include <EGL/egl.h>
#include <EGL/eglext.h>
#include <GLES3/gl3.h>

#ifndef EGL_OPENGL_ES3_BIT_KHR
#define EGL_OPENGL_ES3_BIT_KHR 0x0040
#endif
#ifndef EGL_CONTEXT_MINOR_VERSION_KHR
#define EGL_CONTEXT_MINOR_VERSION_KHR 0x30FB
#endif

#include <android/native_window.h>
#include <android/native_window_jni.h>
#include <android/log.h>
#include <unistd.h>
#include <fcntl.h>
#include <signal.h>
#include <sys/stat.h>

#include <atomic>
#include <chrono>
#include <condition_variable>
#include <cstdarg>
#include <cstdint>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <exception>
#include <mutex>
#include <string>
#include <thread>

#define LOG_TAG "DownhillNativeHost"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

// Libretro ABI constants & structs (binary-compatible with arm64-v8a jpd002/Play-)
static const void* const RETRO_HW_FRAME_BUFFER_VALID = reinterpret_cast<const void*>(-1);

static constexpr unsigned RETRO_ENVIRONMENT_SET_MESSAGE = 1;
static constexpr unsigned RETRO_ENVIRONMENT_GET_OVERSCAN = 2;
static constexpr unsigned RETRO_ENVIRONMENT_GET_CAN_DUPE = 3;
static constexpr unsigned RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY = 9;
static constexpr unsigned RETRO_ENVIRONMENT_SET_PIXEL_FORMAT = 10;
static constexpr unsigned RETRO_ENVIRONMENT_SET_INPUT_DESCRIPTORS = 11;
static constexpr unsigned RETRO_ENVIRONMENT_SET_HW_RENDER = 14;
static constexpr unsigned RETRO_ENVIRONMENT_GET_VARIABLE = 15;
static constexpr unsigned RETRO_ENVIRONMENT_SET_VARIABLES = 16;
static constexpr unsigned RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE = 17;
static constexpr unsigned RETRO_ENVIRONMENT_SET_SUPPORT_NO_GAME = 18;
static constexpr unsigned RETRO_ENVIRONMENT_GET_RUMBLE_INTERFACE = 23;
static constexpr unsigned RETRO_ENVIRONMENT_GET_LOG_INTERFACE = 27;
static constexpr unsigned RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY = 31;
static constexpr unsigned RETRO_ENVIRONMENT_SET_CONTROLLER_INFO = 35;
static constexpr unsigned RETRO_ENVIRONMENT_GET_LANGUAGE = 39;
static constexpr unsigned RETRO_ENVIRONMENT_GET_INPUT_BITMASKS = 51;
static constexpr unsigned RETRO_ENVIRONMENT_GET_CORE_OPTIONS_VERSION = 52;
static constexpr unsigned RETRO_ENVIRONMENT_GET_PREFERRED_HW_RENDER = 56;

static constexpr unsigned RETRO_DEVICE_JOYPAD = 1;
static constexpr unsigned RETRO_DEVICE_ANALOG = 5;
static constexpr unsigned RETRO_DEVICE_INDEX_ANALOG_LEFT = 0;
static constexpr unsigned RETRO_DEVICE_INDEX_ANALOG_RIGHT = 1;
static constexpr unsigned RETRO_DEVICE_ID_ANALOG_X = 0;
static constexpr unsigned RETRO_DEVICE_ID_ANALOG_Y = 1;

enum retro_pixel_format {
    RETRO_PIXEL_FORMAT_0RGB1555 = 0,
    RETRO_PIXEL_FORMAT_XRGB8888 = 1,
    RETRO_PIXEL_FORMAT_RGB565 = 2
};

enum retro_log_level {
    RETRO_LOG_DEBUG = 0,
    RETRO_LOG_INFO = 1,
    RETRO_LOG_WARN = 2,
    RETRO_LOG_ERROR = 3
};

enum retro_hw_context_type {
    RETRO_HW_CONTEXT_NONE = 0,
    RETRO_HW_CONTEXT_OPENGL = 1,
    RETRO_HW_CONTEXT_OPENGLES2 = 2,
    RETRO_HW_CONTEXT_OPENGL_CORE = 3,
    RETRO_HW_CONTEXT_OPENGLES3 = 4,
    RETRO_HW_CONTEXT_OPENGLES_VERSION = 5,
    RETRO_HW_CONTEXT_VULKAN = 6
};

struct retro_game_info {
    const char* path;
    const void* data;
    size_t size;
    const char* meta;
};

struct retro_game_geometry {
    unsigned base_width;
    unsigned base_height;
    unsigned max_width;
    unsigned max_height;
    float aspect_ratio;
};

struct retro_system_timing {
    double fps;
    double sample_rate;
};

struct retro_system_av_info {
    struct retro_game_geometry geometry;
    struct retro_system_timing timing;
};

typedef void (*retro_log_printf_t)(enum retro_log_level level, const char* fmt, ...);
struct retro_log_callback {
    retro_log_printf_t log;
};

struct retro_variable {
    const char* key;
    const char* value;
};

typedef void (*retro_proc_address_t)(void);
typedef void (*retro_hw_context_reset_t)(void);
typedef uintptr_t (*retro_hw_get_current_framebuffer_t)(void);
typedef retro_proc_address_t (*retro_hw_get_proc_address_t)(const char* sym);

struct retro_hw_render_callback {
    enum retro_hw_context_type context_type;
    retro_hw_context_reset_t context_reset;
    retro_hw_get_current_framebuffer_t get_current_framebuffer;
    retro_hw_get_proc_address_t get_proc_address;
    bool depth;
    bool stencil;
    bool bottom_left_origin;
    unsigned version_major;
    unsigned version_minor;
    bool cache_context;
    retro_hw_context_reset_t context_destroy;
    bool debug_context;
};

typedef bool (*retro_environment_t)(unsigned cmd, void* data);
typedef void (*retro_video_refresh_t)(const void* data, unsigned width, unsigned height, size_t pitch);
typedef void (*retro_audio_sample_t)(int16_t left, int16_t right);
typedef size_t (*retro_audio_sample_batch_t)(const int16_t* data, size_t frames);
typedef void (*retro_input_poll_t)(void);
typedef int16_t (*retro_input_state_t)(unsigned port, unsigned device, unsigned index, unsigned id);

struct LibretroCore {
    void* handle = nullptr;
    void (*init)(void) = nullptr;
    void (*deinit)(void) = nullptr;
    void (*set_environment)(retro_environment_t) = nullptr;
    void (*set_video_refresh)(retro_video_refresh_t) = nullptr;
    void (*set_audio_sample)(retro_audio_sample_t) = nullptr;
    void (*set_audio_sample_batch)(retro_audio_sample_batch_t) = nullptr;
    void (*set_input_poll)(retro_input_poll_t) = nullptr;
    void (*set_input_state)(retro_input_state_t) = nullptr;
    bool (*load_game)(const struct retro_game_info* game) = nullptr;
    void (*unload_game)(void) = nullptr;
    void (*run)(void) = nullptr;
    void (*reset)(void) = nullptr;
    void (*get_system_av_info)(struct retro_system_av_info* info) = nullptr;
};

// Async-signal-safe crash breadcrumb state
static char g_logFilePath[512] = {0};
static char g_currentStage[128] = "idle";
static struct sigaction g_prevSigActions[32]{};
static std::atomic<bool> g_signalsInstalled{false};

static void writeBreadcrumb(const char* msg) {
    if (!msg) return;
    strncpy(g_currentStage, msg, sizeof(g_currentStage) - 1);
    g_currentStage[sizeof(g_currentStage) - 1] = '\0';
    LOGI("STAGE: %s", msg);
    if (g_logFilePath[0] == '\0') return;
    int fd = open(g_logFilePath, O_WRONLY | O_CREAT | O_APPEND, 0600);
    if (fd >= 0) {
        size_t len = strlen(msg);
        (void)write(fd, msg, len);
        (void)write(fd, "\n", 1);
        close(fd);
    }
}

static void resetBreadcrumbFile() {
    if (g_logFilePath[0] == '\0') return;
    int fd = open(g_logFilePath, O_WRONLY | O_CREAT | O_TRUNC, 0600);
    if (fd >= 0) close(fd);
}

static void crashSignalHandler(int sig, siginfo_t* info, void* ctx) {
    // Async-signal-safe write only
    if (g_logFilePath[0] != '\0') {
        int fd = open(g_logFilePath, O_WRONLY | O_CREAT | O_APPEND, 0600);
        if (fd >= 0) {
            const char* prefix = "CRASH_SIGNAL=";
            const char* sigName =
                (sig == SIGSEGV) ? "SIGSEGV" :
                (sig == SIGABRT) ? "SIGABRT" :
                (sig == SIGBUS)  ? "SIGBUS"  :
                (sig == SIGILL)  ? "SIGILL"  :
                (sig == SIGFPE)  ? "SIGFPE"  : "SIG";
            (void)write(fd, prefix, strlen(prefix));
            (void)write(fd, sigName, strlen(sigName));
            const char* mid = " AT_STAGE=";
            (void)write(fd, mid, strlen(mid));
            (void)write(fd, g_currentStage, strlen(g_currentStage));
            (void)write(fd, "\n", 1);
            close(fd);
        }
    }
    if (sig >= 0 && sig < 32) {
        sigaction(sig, &g_prevSigActions[sig], nullptr);
    }
    if (info && ctx) {
        raise(sig);
    }
}

static void installCrashHandlers() {
    if (g_signalsInstalled.exchange(true)) return;
    const int sigs[] = {SIGSEGV, SIGABRT, SIGBUS, SIGILL, SIGFPE};
    struct sigaction sa{};
    sa.sa_sigaction = crashSignalHandler;
    sa.sa_flags = SA_SIGINFO | SA_RESETHAND;
    sigemptyset(&sa.sa_mask);
    for (int s : sigs) {
        sigaction(s, &sa, &g_prevSigActions[s]);
    }
}

// Engine state
static LibretroCore g_core;
static retro_hw_render_callback g_hwRender{};
static std::atomic<bool> g_hwRenderRequested{false};
static std::atomic<bool> g_hwContextReady{false};

static std::mutex g_windowMutex;
static ANativeWindow* g_window = nullptr;

// EGL state (owned exclusively by emulation thread)
static EGLDisplay g_eglDisplay = EGL_NO_DISPLAY;
static EGLContext g_eglContext = EGL_NO_CONTEXT;
static EGLSurface g_eglSurface = EGL_NO_SURFACE;
static ANativeWindow* g_eglWindow = nullptr;
static int g_eglWidth = 0;
static int g_eglHeight = 0;

static std::atomic<bool> g_coreLoaded{false};
static std::atomic<bool> g_gameLoaded{false};
static std::atomic<bool> g_running{false};
static std::atomic<bool> g_paused{false};
static std::atomic<bool> g_resetRequested{false};
static std::atomic<int> g_pixelFormat{RETRO_PIXEL_FORMAT_XRGB8888};
static std::atomic<int32_t> g_buttonMask{0};
static std::atomic<int16_t> g_axes[4]{};
static std::atomic<int64_t> g_frameCount{0};

static std::string g_systemDir;
static std::string g_saveDir;
static std::string g_activeSymlinkPath;
static std::string g_lastError;
static std::mutex g_errMutex;
static std::mutex g_initMutex;
static std::thread g_emuThread;

static std::mutex g_startMutex;
static std::condition_variable g_startCv;
static bool g_startDone = false;
static bool g_startOk = false;

static void setLastError(const std::string& msg) {
    {
        std::lock_guard<std::mutex> lock(g_errMutex);
        g_lastError = msg;
    }
    LOGE("%s", msg.c_str());
    writeBreadcrumb(("ERROR: " + msg).c_str());
}

static uintptr_t hw_get_current_framebuffer() {
    return 0; // Default EGL window framebuffer
}

static retro_proc_address_t hw_get_proc_address(const char* sym) {
    if (!sym) return nullptr;
    return reinterpret_cast<retro_proc_address_t>(eglGetProcAddress(sym));
}

static void destroyEglLocked() {
    if (g_hwContextReady.load() && g_hwRender.context_destroy) {
        writeBreadcrumb("hw_context_destroy");
        g_hwRender.context_destroy();
    }
    g_hwContextReady.store(false);

    if (g_eglDisplay != EGL_NO_DISPLAY) {
        eglMakeCurrent(g_eglDisplay, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
        if (g_eglSurface != EGL_NO_SURFACE) {
            eglDestroySurface(g_eglDisplay, g_eglSurface);
            g_eglSurface = EGL_NO_SURFACE;
        }
        if (g_eglContext != EGL_NO_CONTEXT) {
            eglDestroyContext(g_eglDisplay, g_eglContext);
            g_eglContext = EGL_NO_CONTEXT;
        }
        eglTerminate(g_eglDisplay);
        g_eglDisplay = EGL_NO_DISPLAY;
    }
    if (g_eglWindow) {
        ANativeWindow_release(g_eglWindow);
        g_eglWindow = nullptr;
    }
    g_eglWidth = 0;
    g_eglHeight = 0;
}

static bool initEglForWindow(ANativeWindow* window, bool needDepth, bool needStencil) {
    if (!window) {
        setLastError("No Android Surface available for OpenGL ES rendering.");
        return false;
    }
    writeBreadcrumb("egl_get_display");
    EGLDisplay display = eglGetDisplay(EGL_DEFAULT_DISPLAY);
    if (display == EGL_NO_DISPLAY) {
        setLastError("eglGetDisplay failed.");
        return false;
    }
    EGLint major = 0, minor = 0;
    if (!eglInitialize(display, &major, &minor)) {
        setLastError("eglInitialize failed.");
        return false;
    }

    const EGLint configAttribs[] = {
        EGL_SURFACE_TYPE, EGL_WINDOW_BIT,
        EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT_KHR,
        EGL_RED_SIZE, 8,
        EGL_GREEN_SIZE, 8,
        EGL_BLUE_SIZE, 8,
        EGL_ALPHA_SIZE, 8,
        EGL_DEPTH_SIZE, needDepth ? 24 : 0,
        EGL_STENCIL_SIZE, needStencil ? 8 : 0,
        EGL_NONE
    };
    EGLConfig config = nullptr;
    EGLint numConfigs = 0;
    if (!eglChooseConfig(display, configAttribs, &config, 1, &numConfigs) || numConfigs == 0) {
        // Fallback to 16-bit depth / ES2 renderable bit
        const EGLint fallbackAttribs[] = {
            EGL_SURFACE_TYPE, EGL_WINDOW_BIT,
            EGL_RENDERABLE_TYPE, EGL_OPENGL_ES2_BIT,
            EGL_RED_SIZE, 8,
            EGL_GREEN_SIZE, 8,
            EGL_BLUE_SIZE, 8,
            EGL_DEPTH_SIZE, needDepth ? 16 : 0,
            EGL_NONE
        };
        if (!eglChooseConfig(display, fallbackAttribs, &config, 1, &numConfigs) || numConfigs == 0) {
            eglTerminate(display);
            setLastError("eglChooseConfig found no compatible OpenGL ES config.");
            return false;
        }
    }

    EGLint visualId = 0;
    eglGetConfigAttrib(display, config, EGL_NATIVE_VISUAL_ID, &visualId);
    ANativeWindow_setBuffersGeometry(window, 0, 0, visualId);

    writeBreadcrumb("egl_create_surface");
    EGLSurface surface = eglCreateWindowSurface(display, config, window, nullptr);
    if (surface == EGL_NO_SURFACE) {
        eglTerminate(display);
        setLastError("eglCreateWindowSurface failed.");
        return false;
    }

    writeBreadcrumb("egl_create_context");
    EGLContext context = EGL_NO_CONTEXT;
    const EGLint ctxVersions[] = {3, 2};
    for (EGLint ver : ctxVersions) {
        if (ver == 3) {
            const EGLint ctx32[] = {EGL_CONTEXT_CLIENT_VERSION, 3, EGL_CONTEXT_MINOR_VERSION_KHR, 2, EGL_NONE};
            context = eglCreateContext(display, config, EGL_NO_CONTEXT, ctx32);
            if (context != EGL_NO_CONTEXT) break;
            const EGLint ctx30[] = {EGL_CONTEXT_CLIENT_VERSION, 3, EGL_NONE};
            context = eglCreateContext(display, config, EGL_NO_CONTEXT, ctx30);
            if (context != EGL_NO_CONTEXT) break;
        } else {
            const EGLint ctx2[] = {EGL_CONTEXT_CLIENT_VERSION, 2, EGL_NONE};
            context = eglCreateContext(display, config, EGL_NO_CONTEXT, ctx2);
            if (context != EGL_NO_CONTEXT) break;
        }
    }
    if (context == EGL_NO_CONTEXT) {
        eglDestroySurface(display, surface);
        eglTerminate(display);
        setLastError("eglCreateContext failed for OpenGL ES 3/2.");
        return false;
    }

    if (!eglMakeCurrent(display, surface, surface, context)) {
        eglDestroyContext(display, context);
        eglDestroySurface(display, surface);
        eglTerminate(display);
        setLastError("eglMakeCurrent failed.");
        return false;
    }

    eglSwapInterval(display, 1);
    eglQuerySurface(display, surface, EGL_WIDTH, &g_eglWidth);
    eglQuerySurface(display, surface, EGL_HEIGHT, &g_eglHeight);

    g_eglDisplay = display;
    g_eglSurface = surface;
    g_eglContext = context;
    writeBreadcrumb("egl_ready");
    return true;
}

static std::atomic<int> g_envLogCount{0};
static std::atomic<int> g_coreLogCount{0};

static void retro_log_android(enum retro_log_level level, const char* fmt, ...) {
    if (!fmt) return;
    int prio = ANDROID_LOG_INFO;
    if (level == RETRO_LOG_DEBUG) prio = ANDROID_LOG_DEBUG;
    else if (level == RETRO_LOG_WARN) prio = ANDROID_LOG_WARN;
    else if (level == RETRO_LOG_ERROR) prio = ANDROID_LOG_ERROR;
    char buf[512];
    va_list args;
    va_start(args, fmt);
    vsnprintf(buf, sizeof(buf), fmt, args);
    va_end(args);
    __android_log_print(prio, "PlayCore", "%s", buf);

    // Strip trailing newlines and mirror early/error logs into last_play_boot.log
    size_t len = strlen(buf);
    while (len > 0 && (buf[len - 1] == '\n' || buf[len - 1] == '\r')) {
        buf[--len] = '\0';
    }
    if (len > 0 && (level >= RETRO_LOG_WARN || g_coreLogCount.fetch_add(1) < 20)) {
        char line[160];
        snprintf(line, sizeof(line), "PlayCore: %.140s", buf);
        writeBreadcrumb(line);
    }
}

static bool env_callback(unsigned cmd, void* data) {
    if (g_envLogCount.fetch_add(1) < 40) {
        char msg[64];
        snprintf(msg, sizeof(msg), "env_cmd=%u", cmd);
        writeBreadcrumb(msg);
    }
    switch (cmd) {
        case RETRO_ENVIRONMENT_SET_MESSAGE:
            return true;
        case RETRO_ENVIRONMENT_GET_OVERSCAN:
            if (data) {
                *reinterpret_cast<bool*>(data) = false;
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT:
            if (data) {
                g_pixelFormat.store(*reinterpret_cast<int*>(data));
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_SET_INPUT_DESCRIPTORS:
            return true;
        case RETRO_ENVIRONMENT_SET_SUPPORT_NO_GAME:
            return true;
        case RETRO_ENVIRONMENT_SET_CONTROLLER_INFO:
            return true;
        case RETRO_ENVIRONMENT_GET_RUMBLE_INTERFACE:
            return false;
        case RETRO_ENVIRONMENT_GET_INPUT_BITMASKS:
            return false;
        case RETRO_ENVIRONMENT_GET_LANGUAGE:
            if (data) {
                *reinterpret_cast<unsigned*>(data) = 0; // RETRO_LANGUAGE_ENGLISH
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_GET_CORE_OPTIONS_VERSION:
            if (data) {
                *reinterpret_cast<unsigned*>(data) = 0; // Use legacy SET_VARIABLES
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY:
            if (data) {
                *reinterpret_cast<const char**>(data) = g_systemDir.c_str();
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY:
            if (data) {
                *reinterpret_cast<const char**>(data) = g_saveDir.c_str();
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_GET_LOG_INTERFACE:
            if (data) {
                reinterpret_cast<retro_log_callback*>(data)->log = retro_log_android;
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_GET_CAN_DUPE:
            if (data) {
                *reinterpret_cast<bool*>(data) = true;
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_GET_PREFERRED_HW_RENDER:
            if (data) {
                *reinterpret_cast<unsigned*>(data) = RETRO_HW_CONTEXT_OPENGLES3;
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_SET_HW_RENDER: {
            if (!data) return false;
            auto* cb = reinterpret_cast<retro_hw_render_callback*>(data);
            if (cb->context_type == RETRO_HW_CONTEXT_VULKAN) {
                writeBreadcrumb("hw_render_vulkan_declined");
                return false; // Ask core to use OpenGL ES 3 instead
            }
            cb->get_current_framebuffer = hw_get_current_framebuffer;
            cb->get_proc_address = hw_get_proc_address;
            g_hwRender = *cb;
            g_hwRenderRequested.store(true);
            writeBreadcrumb("hw_render_gles_accepted");
            return true;
        }
        case RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE:
            if (data) {
                *reinterpret_cast<bool*>(data) = false;
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_SET_VARIABLES:
            return true;
        case RETRO_ENVIRONMENT_GET_VARIABLE:
            if (data) {
                auto* var = reinterpret_cast<retro_variable*>(data);
                if (var->key && g_envLogCount.load() < 45) {
                    char msg[128];
                    snprintf(msg, sizeof(msg), "get_var=%.100s", var->key);
                    writeBreadcrumb(msg);
                }
                var->value = nullptr;
            }
            return false;
        default:
            return false;
    }
}

static void video_refresh_callback(const void* data, unsigned width, unsigned height, size_t pitch) {
    if (!data) return;

    // Hardware OpenGL ES frame output
    if (data == RETRO_HW_FRAME_BUFFER_VALID) {
        if (g_eglDisplay != EGL_NO_DISPLAY && g_eglSurface != EGL_NO_SURFACE) {
            eglSwapBuffers(g_eglDisplay, g_eglSurface);
            g_frameCount.fetch_add(1);
        }
        return;
    }

    if (width == 0 || height == 0 || g_hwRenderRequested.load()) return;

    // Software pixel buffer fallback
    std::lock_guard<std::mutex> lock(g_windowMutex);
    if (!g_window) return;

    ANativeWindow_setBuffersGeometry(
        g_window,
        static_cast<int32_t>(width),
        static_cast<int32_t>(height),
        WINDOW_FORMAT_RGBA_8888
    );

    ANativeWindow_Buffer buffer;
    if (ANativeWindow_lock(g_window, &buffer, nullptr) != 0) return;

    auto* dst = reinterpret_cast<uint32_t*>(buffer.bits);
    const int fmt = g_pixelFormat.load();

    for (unsigned y = 0; y < height && static_cast<int>(y) < buffer.height; ++y) {
        uint32_t* dstRow = dst + y * buffer.stride;
        if (fmt == RETRO_PIXEL_FORMAT_XRGB8888) {
            const auto* srcRow = reinterpret_cast<const uint32_t*>(
                reinterpret_cast<const uint8_t*>(data) + y * pitch
            );
            for (unsigned x = 0; x < width && static_cast<int>(x) < buffer.width; ++x) {
                uint32_t px = srcRow[x];
                uint32_t r = (px >> 16) & 0xFF;
                uint32_t g = (px >> 8) & 0xFF;
                uint32_t b = px & 0xFF;
                dstRow[x] = 0xFF000000u | (b << 16) | (g << 8) | r;
            }
        } else if (fmt == RETRO_PIXEL_FORMAT_RGB565) {
            const auto* srcRow = reinterpret_cast<const uint16_t*>(
                reinterpret_cast<const uint8_t*>(data) + y * pitch
            );
            for (unsigned x = 0; x < width && static_cast<int>(x) < buffer.width; ++x) {
                uint16_t px = srcRow[x];
                uint32_t r = ((px >> 11) & 0x1F) * 255 / 31;
                uint32_t g = ((px >> 5) & 0x3F) * 255 / 63;
                uint32_t b = (px & 0x1F) * 255 / 31;
                dstRow[x] = 0xFF000000u | (b << 16) | (g << 8) | r;
            }
        }
    }

    ANativeWindow_unlockAndPost(g_window);
    g_frameCount.fetch_add(1);
}

static void audio_sample_callback(int16_t /*left*/, int16_t /*right*/) {}
static size_t audio_batch_callback(const int16_t* /*data*/, size_t frames) { return frames; }
static void input_poll_callback(void) {}

static int16_t input_state_callback(unsigned port, unsigned device, unsigned index, unsigned id) {
    if (port != 0) return 0;
    if (device == RETRO_DEVICE_JOYPAD && id < 16) {
        return (g_buttonMask.load() & (1 << id)) ? 1 : 0;
    }
    if (device == RETRO_DEVICE_ANALOG) {
        if (index == RETRO_DEVICE_INDEX_ANALOG_LEFT) {
            if (id == RETRO_DEVICE_ID_ANALOG_X) return g_axes[0].load();
            if (id == RETRO_DEVICE_ID_ANALOG_Y) return g_axes[1].load();
        } else if (index == RETRO_DEVICE_INDEX_ANALOG_RIGHT) {
            if (id == RETRO_DEVICE_ID_ANALOG_X) return g_axes[2].load();
            if (id == RETRO_DEVICE_ID_ANALOG_Y) return g_axes[3].load();
        }
    }
    return 0;
}

template <typename T>
static bool loadSymbol(void* handle, const char* name, T& outFn) {
    outFn = reinterpret_cast<T>(dlsym(handle, name));
    if (!outFn) {
        setLastError(std::string("Missing Libretro symbol in libplay_libretro.so: ") + name);
        return false;
    }
    return true;
}

static bool loadPlayCoreLocked() {
    std::lock_guard<std::mutex> initLock(g_initMutex);
    installCrashHandlers();
    if (g_coreLoaded.load()) return true;

    writeBreadcrumb("dlopen_libplay_libretro");
    void* handle = dlopen("libplay_libretro.so", RTLD_LAZY | RTLD_LOCAL);
    if (!handle) {
        const char* err = dlerror();
        setLastError(std::string("Unable to load libplay_libretro.so: ") + (err ? err : "unknown error"));
        return false;
    }

    writeBreadcrumb("dlsym_libretro_api");
    LibretroCore core;
    core.handle = handle;
    bool ok =
        loadSymbol(handle, "retro_init", core.init) &&
        loadSymbol(handle, "retro_deinit", core.deinit) &&
        loadSymbol(handle, "retro_set_environment", core.set_environment) &&
        loadSymbol(handle, "retro_set_video_refresh", core.set_video_refresh) &&
        loadSymbol(handle, "retro_set_audio_sample", core.set_audio_sample) &&
        loadSymbol(handle, "retro_set_audio_sample_batch", core.set_audio_sample_batch) &&
        loadSymbol(handle, "retro_set_input_poll", core.set_input_poll) &&
        loadSymbol(handle, "retro_set_input_state", core.set_input_state) &&
        loadSymbol(handle, "retro_load_game", core.load_game) &&
        loadSymbol(handle, "retro_unload_game", core.unload_game) &&
        loadSymbol(handle, "retro_run", core.run) &&
        loadSymbol(handle, "retro_reset", core.reset) &&
        loadSymbol(handle, "retro_get_system_av_info", core.get_system_av_info);

    if (!ok) {
        dlclose(handle);
        return false;
    }

    g_envLogCount.store(0);
    g_coreLogCount.store(0);
    core.set_environment(env_callback);
    core.set_video_refresh(video_refresh_callback);
    core.set_audio_sample(audio_sample_callback);
    core.set_audio_sample_batch(audio_batch_callback);
    core.set_input_poll(input_poll_callback);
    core.set_input_state(input_state_callback);

    writeBreadcrumb("retro_init_enter");
    try {
        core.init();
    } catch (const std::exception& e) {
        setLastError(std::string("Exception in retro_init: ") + e.what());
        dlclose(handle);
        return false;
    } catch (...) {
        setLastError("Unknown C++ exception inside Play! retro_init().");
        dlclose(handle);
        return false;
    }
    writeBreadcrumb("retro_init_ok");

    g_core = core;
    g_coreLoaded.store(true);
    return true;
}

static std::string prepareZeroCopyIsoPath(const std::string& rawFdPath) {
    // If Play! expects a .iso file extension, create a zero-copy POSIX symlink in systemDir
    if (g_systemDir.empty() || rawFdPath.find("/proc/self/fd/") != 0) {
        return rawFdPath;
    }
    std::string linkPath = g_systemDir + "/active_disc.iso";
    unlink(linkPath.c_str());
    if (symlink(rawFdPath.c_str(), linkPath.c_str()) == 0) {
        g_activeSymlinkPath = linkPath;
        writeBreadcrumb("zero_copy_symlink_ok");
        return linkPath;
    }
    writeBreadcrumb("zero_copy_raw_fd_fallback");
    return rawFdPath;
}

static void emulationThreadMain(std::string rawFdPath) {
    installCrashHandlers();
    auto signalStart = [](bool ok) {
        std::lock_guard<std::mutex> lk(g_startMutex);
        g_startOk = ok;
        g_startDone = true;
        g_startCv.notify_all();
    };

    g_hwRenderRequested.store(false);
    g_hwContextReady.store(false);
    std::memset(&g_hwRender, 0, sizeof(g_hwRender));

    std::string bootPath = prepareZeroCopyIsoPath(rawFdPath);
    writeBreadcrumb("retro_load_game_enter");

    retro_game_info info{};
    info.path = bootPath.c_str();
    info.data = nullptr;
    info.size = 0;
    info.meta = nullptr;

    bool loaded = false;
    try {
        loaded = g_core.load_game(&info);
    } catch (const std::exception& e) {
        setLastError(std::string("Exception in retro_load_game: ") + e.what());
        signalStart(false);
        return;
    } catch (...) {
        setLastError("Unknown C++ exception inside Play! retro_load_game.");
        signalStart(false);
        return;
    }

    if (!loaded) {
        setLastError("Play! core rejected disc image: " + bootPath);
        signalStart(false);
        return;
    }
    writeBreadcrumb("retro_load_game_ok");

    // Create OpenGL ES 3.x EGL context on the SAME thread as context_reset() & retro_run()
    if (g_hwRenderRequested.load()) {
        ANativeWindow* win = nullptr;
        {
            std::lock_guard<std::mutex> lk(g_windowMutex);
            win = g_window;
            if (win) ANativeWindow_acquire(win);
        }
        bool eglOk = initEglForWindow(win, g_hwRender.depth, g_hwRender.stencil);
        if (!eglOk) {
            if (win) ANativeWindow_release(win);
            if (g_core.unload_game) g_core.unload_game();
            signalStart(false);
            return;
        }
        g_eglWindow = win; // Released inside destroyEglLocked()
        if (g_hwRender.context_reset) {
            writeBreadcrumb("hw_context_reset_enter");
            g_hwRender.context_reset();
            g_hwContextReady.store(true);
            writeBreadcrumb("hw_context_reset_ok");
        }
    }

    g_frameCount.store(0);
    g_gameLoaded.store(true);
    g_paused.store(false);
    g_running.store(true);
    signalStart(true);

    writeBreadcrumb("retro_run_loop_enter");
    auto nextFrame = std::chrono::steady_clock::now();
    constexpr auto framePeriod = std::chrono::microseconds(16667);

    while (g_running.load()) {
        if (g_paused.load()) {
            std::this_thread::sleep_for(std::chrono::milliseconds(16));
            nextFrame = std::chrono::steady_clock::now();
            continue;
        }
        if (g_resetRequested.exchange(false) && g_core.reset) {
            writeBreadcrumb("retro_reset");
            g_core.reset();
        }
        if (g_core.run && g_gameLoaded.load()) {
            g_core.run();
        }
        nextFrame += framePeriod;
        auto now = std::chrono::steady_clock::now();
        if (nextFrame > now) {
            std::this_thread::sleep_until(nextFrame);
        } else {
            nextFrame = now;
        }
    }

    writeBreadcrumb("emu_thread_stopping");
    destroyEglLocked();
    if (g_gameLoaded.load() && g_core.unload_game) {
        g_core.unload_game();
        g_gameLoaded.store(false);
    }
    if (!g_activeSymlinkPath.empty()) {
        unlink(g_activeSymlinkPath.c_str());
        g_activeSymlinkPath.clear();
    }
    writeBreadcrumb("emu_thread_stopped");
}

static void stopEmulationThread() {
    g_running.store(false);
    if (g_emuThread.joinable()) {
        g_emuThread.join();
    }
}

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_example_core_emulator_NativeCoreBridge_nativeInit(
    JNIEnv* env, jobject /*thiz*/, jstring systemDir, jstring saveDir
) {
    const char* sysPtr = env->GetStringUTFChars(systemDir, nullptr);
    const char* savePtr = env->GetStringUTFChars(saveDir, nullptr);
    g_systemDir = sysPtr ? sysPtr : "";
    g_saveDir = savePtr ? savePtr : "";
    env->ReleaseStringUTFChars(systemDir, sysPtr);
    env->ReleaseStringUTFChars(saveDir, savePtr);

    if (!g_saveDir.empty()) {
        setenv("HOME", g_saveDir.c_str(), 1);
        setenv("XDG_CONFIG_HOME", g_saveDir.c_str(), 1);
        setenv("XDG_DATA_HOME", g_saveDir.c_str(), 1);
        setenv("TMPDIR", g_saveDir.c_str(), 1);
    }

    if (!g_systemDir.empty()) {
        snprintf(g_logFilePath, sizeof(g_logFilePath), "%s/last_play_boot.log", g_systemDir.c_str());
        if (!g_coreLoaded.load()) {
            resetBreadcrumbFile();
            writeBreadcrumb("native_init_start");
        }
    }

    return loadPlayCoreLocked() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_example_core_emulator_NativeCoreBridge_nativeAttachSurface(
    JNIEnv* env, jobject /*thiz*/, jobject surface
) {
    std::lock_guard<std::mutex> lock(g_windowMutex);
    if (g_window) {
        ANativeWindow_release(g_window);
        g_window = nullptr;
    }
    if (surface) {
        g_window = ANativeWindow_fromSurface(env, surface);
    }
}

JNIEXPORT void JNICALL
Java_com_example_core_emulator_NativeCoreBridge_nativeDetachSurface(
    JNIEnv* /*env*/, jobject /*thiz*/
) {
    std::lock_guard<std::mutex> lock(g_windowMutex);
    if (g_window) {
        ANativeWindow_release(g_window);
        g_window = nullptr;
    }
}

JNIEXPORT jboolean JNICALL
Java_com_example_core_emulator_NativeCoreBridge_nativeStartGame(
    JNIEnv* env, jobject /*thiz*/, jstring isoPathOrFd
) {
    if (!g_coreLoaded.load()) {
        setLastError("Play! native core is not loaded.");
        return JNI_FALSE;
    }

    stopEmulationThread();

    const char* pathPtr = env->GetStringUTFChars(isoPathOrFd, nullptr);
    std::string rawFdPath = pathPtr ? pathPtr : "";
    env->ReleaseStringUTFChars(isoPathOrFd, pathPtr);

    {
        std::lock_guard<std::mutex> lk(g_startMutex);
        g_startDone = false;
        g_startOk = false;
    }

    g_emuThread = std::thread(emulationThreadMain, rawFdPath);

    std::unique_lock<std::mutex> lk(g_startMutex);
    g_startCv.wait(lk, [] { return g_startDone; });
    bool ok = g_startOk;
    lk.unlock();

    if (!ok) {
        stopEmulationThread();
        return JNI_FALSE;
    }
    return JNI_TRUE;
}

JNIEXPORT void JNICALL
Java_com_example_core_emulator_NativeCoreBridge_nativeSetPaused(
    JNIEnv* /*env*/, jobject /*thiz*/, jboolean paused
) {
    g_paused.store(paused == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_com_example_core_emulator_NativeCoreBridge_nativeResetGame(
    JNIEnv* /*env*/, jobject /*thiz*/
) {
    g_resetRequested.store(true);
}

JNIEXPORT void JNICALL
Java_com_example_core_emulator_NativeCoreBridge_nativeStopGame(
    JNIEnv* /*env*/, jobject /*thiz*/
) {
    stopEmulationThread();
}

JNIEXPORT void JNICALL
Java_com_example_core_emulator_NativeCoreBridge_nativeSetButtonState(
    JNIEnv* /*env*/, jobject /*thiz*/, jint retroButtonId, jboolean pressed
) {
    if (retroButtonId < 0 || retroButtonId >= 16) return;
    int32_t bit = (1 << retroButtonId);
    int32_t cur = g_buttonMask.load();
    while (!g_buttonMask.compare_exchange_weak(
        cur,
        pressed == JNI_TRUE ? (cur | bit) : (cur & ~bit)
    )) {}
}

JNIEXPORT void JNICALL
Java_com_example_core_emulator_NativeCoreBridge_nativeSetAxisState(
    JNIEnv* /*env*/, jobject /*thiz*/, jint axisIndex, jfloat value
) {
    if (axisIndex < 0 || axisIndex >= 4) return;
    float clamped = value;
    if (clamped < -1.0f) clamped = -1.0f;
    if (clamped > 1.0f) clamped = 1.0f;
    g_axes[axisIndex].store(static_cast<int16_t>(clamped * 32767.0f));
}

JNIEXPORT jlong JNICALL
Java_com_example_core_emulator_NativeCoreBridge_nativeGetFrameCount(
    JNIEnv* /*env*/, jobject /*thiz*/
) {
    return static_cast<jlong>(g_frameCount.load());
}

JNIEXPORT jstring JNICALL
Java_com_example_core_emulator_NativeCoreBridge_nativeGetLastError(
    JNIEnv* env, jobject /*thiz*/
) {
    std::lock_guard<std::mutex> lock(g_errMutex);
    return env->NewStringUTF(g_lastError.c_str());
}

} // extern "C"
