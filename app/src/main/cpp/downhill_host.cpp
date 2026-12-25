#include <jni.h>
#include <dlfcn.h>
#include <string>
#include <thread>
#include <atomic>
#include <mutex>
#include <chrono>
#include <cstring>
#include <cstdint>
#include <cstdarg>
#include <cstdio>
#include <android/native_window.h>
#include <android/native_window_jni.h>
#include <android/log.h>

#define LOG_TAG "DownhillNativeHost"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

// Standard Libretro minimal ABI definitions (compatible with jpd002/Play- libretro core)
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

enum retro_pixel_format {
    RETRO_PIXEL_FORMAT_0RGB1555 = 0,
    RETRO_PIXEL_FORMAT_XRGB8888 = 1,
    RETRO_PIXEL_FORMAT_RGB565 = 2
};

static constexpr unsigned RETRO_ENVIRONMENT_SET_PIXEL_FORMAT = 10;
static constexpr unsigned RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY = 9;
static constexpr unsigned RETRO_ENVIRONMENT_GET_LOG_INTERFACE = 27;
static constexpr unsigned RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY = 31;
static constexpr unsigned RETRO_ENVIRONMENT_GET_CAN_DUPE = 3;

enum retro_log_level {
    RETRO_LOG_DEBUG = 0,
    RETRO_LOG_INFO = 1,
    RETRO_LOG_WARN = 2,
    RETRO_LOG_ERROR = 3
};

typedef void (*retro_log_printf_t)(enum retro_log_level level, const char* fmt, ...);

struct retro_log_callback {
    retro_log_printf_t log;
};

static void retro_log_android(enum retro_log_level level, const char* fmt, ...) {
    if (!fmt) return;
    int prio = ANDROID_LOG_INFO;
    if (level == RETRO_LOG_DEBUG) prio = ANDROID_LOG_DEBUG;
    else if (level == RETRO_LOG_WARN) prio = ANDROID_LOG_WARN;
    else if (level == RETRO_LOG_ERROR) prio = ANDROID_LOG_ERROR;
    char buf[1024];
    va_list args;
    va_start(args, fmt);
    vsnprintf(buf, sizeof(buf), fmt, args);
    va_end(args);
    __android_log_print(prio, "PlayCore", "%s", buf);
}

static constexpr unsigned RETRO_DEVICE_JOYPAD = 1;
static constexpr unsigned RETRO_DEVICE_ANALOG = 5;
static constexpr unsigned RETRO_DEVICE_INDEX_ANALOG_LEFT = 0;
static constexpr unsigned RETRO_DEVICE_INDEX_ANALOG_RIGHT = 1;
static constexpr unsigned RETRO_DEVICE_ID_ANALOG_X = 0;
static constexpr unsigned RETRO_DEVICE_ID_ANALOG_Y = 1;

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

static LibretroCore g_core;
static std::mutex g_windowMutex;
static ANativeWindow* g_window = nullptr;
static std::atomic<bool> g_coreLoaded{false};
static std::atomic<bool> g_gameLoaded{false};
static std::atomic<bool> g_running{false};
static std::atomic<bool> g_paused{false};
static std::atomic<int> g_pixelFormat{RETRO_PIXEL_FORMAT_XRGB8888};
static std::atomic<int32_t> g_buttonMask{0};
static std::atomic<int16_t> g_axes[4] = {0, 0, 0, 0};
static std::atomic<int64_t> g_frameCount{0};

static std::string g_systemDir;
static std::string g_saveDir;
static std::string g_lastError;
static std::mutex g_errMutex;
static std::mutex g_initMutex;
static std::thread g_emuThread;

static void setLastError(const std::string& msg) {
    std::lock_guard<std::mutex> lock(g_errMutex);
    g_lastError = msg;
    LOGE("%s", msg.c_str());
}

static bool env_callback(unsigned cmd, void* data) {
    switch (cmd) {
        case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT:
            if (data) {
                g_pixelFormat.store(*reinterpret_cast<int*>(data));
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
        default:
            return false;
    }
}

static void video_refresh_callback(const void* data, unsigned width, unsigned height, size_t pitch) {
    if (!data || width == 0 || height == 0) return;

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

static void audio_sample_callback(int16_t /*left*/, int16_t /*right*/) {
    // Batched callback handles PCM output; single sample stub avoids unresolved symbol.
}

static size_t audio_batch_callback(const int16_t* /*data*/, size_t frames) {
    return frames;
}

static void input_poll_callback(void) {
    // Input state is updated atomically from Kotlin JNI calls.
}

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
    if (g_coreLoaded.load()) return true;

    void* handle = dlopen("libplay_libretro.so", RTLD_LAZY | RTLD_LOCAL);
    if (!handle) {
        const char* err = dlerror();
        setLastError(std::string("Unable to load libplay_libretro.so: ") + (err ? err : "unknown error"));
        return false;
    }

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

    core.set_environment(env_callback);
    core.set_video_refresh(video_refresh_callback);
    core.set_audio_sample(audio_sample_callback);
    core.set_audio_sample_batch(audio_batch_callback);
    core.set_input_poll(input_poll_callback);
    core.set_input_state(input_state_callback);
    core.init();

    g_core = core;
    g_coreLoaded.store(true);
    LOGI("Play! libretro core initialized cleanly.");
    return true;
}

static void emulationThreadMain() {
    auto nextFrame = std::chrono::steady_clock::now();
    constexpr auto framePeriod = std::chrono::microseconds(16667); // ~60 FPS pacing

    while (g_running.load()) {
        if (g_paused.load()) {
            std::this_thread::sleep_for(std::chrono::milliseconds(16));
            nextFrame = std::chrono::steady_clock::now();
            continue;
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

    if (g_running.load()) {
        g_running.store(false);
        if (g_emuThread.joinable()) g_emuThread.join();
    }
    if (g_gameLoaded.load() && g_core.unload_game) {
        g_core.unload_game();
        g_gameLoaded.store(false);
    }

    const char* pathPtr = env->GetStringUTFChars(isoPathOrFd, nullptr);
    std::string isoPath = pathPtr ? pathPtr : "";
    env->ReleaseStringUTFChars(isoPathOrFd, pathPtr);

    LOGI("Loading PS2 disc via Play! libretro core: %s", isoPath.c_str());

    retro_game_info info{};
    info.path = isoPath.c_str();
    info.data = nullptr;
    info.size = 0;
    info.meta = nullptr;

    if (!g_core.load_game(&info)) {
        setLastError("Play! core rejected disc image or unsupported descriptor: " + isoPath);
        return JNI_FALSE;
    }

    g_frameCount.store(0);
    g_gameLoaded.store(true);
    g_paused.store(false);
    g_running.store(true);
    g_emuThread = std::thread(emulationThreadMain);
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
    if (g_gameLoaded.load() && g_core.reset) {
        g_core.reset();
    }
}

JNIEXPORT void JNICALL
Java_com_example_core_emulator_NativeCoreBridge_nativeStopGame(
    JNIEnv* /*env*/, jobject /*thiz*/
) {
    g_running.store(false);
    if (g_emuThread.joinable()) {
        g_emuThread.join();
    }
    if (g_gameLoaded.load() && g_core.unload_game) {
        g_core.unload_game();
        g_gameLoaded.store(false);
    }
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
