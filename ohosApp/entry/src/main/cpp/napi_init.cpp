#include "libkn_api.h"
#include "napi/native_api.h"
#include "hilog/log.h"
#include <rawfile/raw_file_manager.h>
#include <dlfcn.h>
#include <string>
#include <cstring>

#ifndef LOG_DOMAIN
#define LOG_DOMAIN 0x0000
#endif

static napi_value MainArkUIViewController(napi_env env, napi_callback_info info) {
    return reinterpret_cast<napi_value>(MainArkUIViewController(env));
}

static napi_env g_bridgeEnv = nullptr;
static napi_ref g_bridgeRef = nullptr;

static napi_value InstallBridge(napi_env env, napi_callback_info info) {
    size_t argc = 1;
    napi_value args[1];
    napi_get_cb_info(env, info, &argc, args, nullptr, nullptr);
    if (argc < 1) {
        return nullptr;
    }
    napi_valuetype type = napi_undefined;
    napi_typeof(env, args[0], &type);
    if (type != napi_object) {
        return nullptr;
    }
    if (g_bridgeRef != nullptr) {
        napi_delete_reference(env, g_bridgeRef);
        g_bridgeRef = nullptr;
    }
    if (napi_create_reference(env, args[0], 1, &g_bridgeRef) != napi_ok) {
        g_bridgeRef = nullptr;
        return nullptr;
    }
    g_bridgeEnv = env;
    return nullptr;
}

static napi_value BridgeGetMethod(const char* name) {
    if (g_bridgeEnv == nullptr || g_bridgeRef == nullptr) {
        return nullptr;
    }
    napi_value object = nullptr;
    if (napi_get_reference_value(g_bridgeEnv, g_bridgeRef, &object) != napi_ok || object == nullptr) {
        return nullptr;
    }
    napi_value function = nullptr;
    if (napi_get_named_property(g_bridgeEnv, object, name, &function) != napi_ok) {
        return nullptr;
    }
    napi_valuetype type = napi_undefined;
    napi_typeof(g_bridgeEnv, function, &type);
    return type == napi_function ? function : nullptr;
}

static void BridgeCall1(const char* method, const char* arg) {
    if (g_bridgeEnv == nullptr) {
        return;
    }
    napi_value fn = BridgeGetMethod(method);
    napi_value object = nullptr;
    if (fn == nullptr || napi_get_reference_value(g_bridgeEnv, g_bridgeRef, &object) != napi_ok) {
        return;
    }
    napi_value argv[1];
    napi_create_string_utf8(g_bridgeEnv, arg == nullptr ? "" : arg, NAPI_AUTO_LENGTH, &argv[0]);
    napi_value result = nullptr;
    napi_call_function(g_bridgeEnv, object, fn, 1, argv, &result);
}

static void BridgeCall2(const char* method, const char* arg1, const char* arg2) {
    if (g_bridgeEnv == nullptr) {
        return;
    }
    napi_value fn = BridgeGetMethod(method);
    napi_value object = nullptr;
    if (fn == nullptr || napi_get_reference_value(g_bridgeEnv, g_bridgeRef, &object) != napi_ok) {
        return;
    }
    napi_value argv[2];
    napi_create_string_utf8(g_bridgeEnv, arg1 == nullptr ? "" : arg1, NAPI_AUTO_LENGTH, &argv[0]);
    napi_create_string_utf8(g_bridgeEnv, arg2 == nullptr ? "" : arg2, NAPI_AUTO_LENGTH, &argv[1]);
    napi_value result = nullptr;
    napi_call_function(g_bridgeEnv, object, fn, 2, argv, &result);
}

extern "C" void nanxin_bridge_open_url(const char* url) {
    BridgeCall1("openUrl", url);
}

extern "C" void nanxin_bridge_copy_text(const char* label, const char* text) {
    BridgeCall2("copyText", label, text);
}

extern "C" void nanxin_bridge_share_text(const char* text, const char* title) {
    BridgeCall2("shareText", text, title);
}

extern "C" void nanxin_bridge_show_toast(const char* message) {
    BridgeCall1("showToast", message);
}

extern "C" void nanxin_bridge_haptic(const char* kind) {
    BridgeCall1("performHaptic", kind);
}

extern "C" int nanxin_bridge_scan_qr_code() {
    if (g_bridgeEnv == nullptr) {
        return 0;
    }
    napi_value fn = BridgeGetMethod("scanQrCode");
    napi_value object = nullptr;
    if (fn == nullptr || napi_get_reference_value(g_bridgeEnv, g_bridgeRef, &object) != napi_ok) {
        return 0;
    }
    napi_value result = nullptr;
    if (napi_call_function(g_bridgeEnv, object, fn, 0, nullptr, &result) != napi_ok || result == nullptr) {
        return 0;
    }
    napi_valuetype type = napi_undefined;
    napi_typeof(g_bridgeEnv, result, &type);
    if (type != napi_boolean) {
        return 0;
    }
    bool value = false;
    if (napi_get_value_bool(g_bridgeEnv, result, &value) != napi_ok) {
        return 0;
    }
    return value ? 1 : 0;
}

extern "C" int nanxin_bridge_file(int id, const char* name, const void* data, int size) {
    napi_env env = g_bridgeEnv;
    napi_value fn = BridgeGetMethod("fileDialog");
    napi_value object = nullptr;
    if (!fn || size < 0 || (size && !data) ||
        napi_get_reference_value(env, g_bridgeRef, &object) != napi_ok) return 0;
    napi_value args[3];
    void* buffer = nullptr;
    if (napi_create_int32(env, id, &args[0]) != napi_ok ||
        napi_create_string_utf8(env, name ? name : "", NAPI_AUTO_LENGTH, &args[1]) != napi_ok ||
        napi_create_arraybuffer(env, size, &buffer, &args[2]) != napi_ok) return 0;
    // Kotlin unpins its array on return, before the user selects a destination.
    if (size) std::memcpy(buffer, data, size);
    napi_value result = nullptr;
    bool started = false;
    return napi_call_function(env, object, fn, 3, args, &result) == napi_ok &&
        napi_get_value_bool(env, result, &started) == napi_ok && started;
}

extern "C" int nanxin_bridge_preview_file(int id, const char* name, const char* mime_type, const void* data, int size) {
    napi_env env = g_bridgeEnv;
    napi_value fn = BridgeGetMethod("previewFile");
    napi_value object = nullptr;
    if (!fn || size <= 0 || !data || size > 32 * 1024 * 1024 ||
        napi_get_reference_value(env, g_bridgeRef, &object) != napi_ok) return 0;
    napi_value args[4];
    void* buffer = nullptr;
    if (napi_create_int32(env, id, &args[0]) != napi_ok ||
        napi_create_string_utf8(env, name ? name : "", NAPI_AUTO_LENGTH, &args[1]) != napi_ok ||
        napi_create_string_utf8(env, mime_type ? mime_type : "", NAPI_AUTO_LENGTH, &args[2]) != napi_ok ||
        napi_create_arraybuffer(env, size, &buffer, &args[3]) != napi_ok) return 0;
    std::memcpy(buffer, data, size);
    napi_value result = nullptr;
    bool started = false;
    return napi_call_function(env, object, fn, 4, args, &result) == napi_ok &&
        napi_get_value_bool(env, result, &started) == napi_ok && started;
}

extern "C" int nanxin_bridge_start_location() {
    napi_env env = g_bridgeEnv;
    napi_value fn = BridgeGetMethod("startLocation");
    napi_value object = nullptr;
    if (!fn || napi_get_reference_value(env, g_bridgeRef, &object) != napi_ok) return 0;
    napi_value result = nullptr;
    bool started = false;
    return napi_call_function(env, object, fn, 0, nullptr, &result) == napi_ok &&
        napi_get_value_bool(env, result, &started) == napi_ok && started;
}

extern "C" void nanxin_bridge_stop_location() {
    napi_env env = g_bridgeEnv;
    napi_value fn = BridgeGetMethod("stopLocation");
    napi_value object = nullptr;
    if (!fn || napi_get_reference_value(env, g_bridgeRef, &object) != napi_ok) return;
    napi_value result = nullptr;
    napi_call_function(env, object, fn, 0, nullptr, &result);
}

static napi_value DeliverPreviewResult(napi_env env, napi_callback_info info) {
    size_t argc = 2;
    napi_value args[2];
    int32_t id = 0;
    bool ok = false;
    if (napi_get_cb_info(env, info, &argc, args, nullptr, nullptr) != napi_ok ||
        argc < 2 || napi_get_value_int32(env, args[0], &id) != napi_ok ||
        napi_get_value_bool(env, args[1], &ok) != napi_ok) return nullptr;
    nanxin_preview_result(id, ok ? 1 : 0);
    return nullptr;
}

static napi_value DeliverLocationUpdate(napi_env env, napi_callback_info info) {
    size_t argc = 3;
    napi_value args[3];
    double lng = 0.0;
    double lat = 0.0;
    int32_t accuracy = -1;
    if (napi_get_cb_info(env, info, &argc, args, nullptr, nullptr) != napi_ok ||
        argc < 3 ||
        napi_get_value_double(env, args[0], &lng) != napi_ok ||
        napi_get_value_double(env, args[1], &lat) != napi_ok ||
        napi_get_value_int32(env, args[2], &accuracy) != napi_ok) return nullptr;
    nanxin_location_update(lng, lat, accuracy);
    return nullptr;
}

static napi_value DeliverLocationError(napi_env env, napi_callback_info info) {
    size_t argc = 1;
    napi_value args[1];
    if (napi_get_cb_info(env, info, &argc, args, nullptr, nullptr) != napi_ok || argc < 1) {
        nanxin_location_error(nullptr);
        return nullptr;
    }
    size_t length = 0;
    if (napi_get_value_string_utf8(env, args[0], nullptr, 0, &length) != napi_ok) {
        nanxin_location_error(nullptr);
        return nullptr;
    }
    std::string buffer(length + 1, '\0');
    size_t copied = 0;
    if (napi_get_value_string_utf8(env, args[0], &buffer[0], length + 1, &copied) != napi_ok) {
        nanxin_location_error(nullptr);
        return nullptr;
    }
    nanxin_location_error(const_cast<char*>(buffer.c_str()));
    return nullptr;
}

static napi_value DeliverFileResult(napi_env env, napi_callback_info info) {
    size_t argc = 2;
    napi_value args[2];
    int32_t id = 0;
    if (napi_get_cb_info(env, info, &argc, args, nullptr, nullptr) != napi_ok ||
        argc < 1 || napi_get_value_int32(env, args[0], &id) != napi_ok) return nullptr;
    void* bytes = nullptr;
    size_t length = 0;
    bool valid = false;
    if (argc == 2 && napi_is_arraybuffer(env, args[1], &valid) == napi_ok && valid &&
        napi_get_arraybuffer_info(env, args[1], &bytes, &length) == napi_ok && length <= 16 * 1024 * 1024) {
        nanxin_file_result(id, bytes, static_cast<int32_t>(length));
    } else {
        nanxin_file_result(id, nullptr, -1);
    }
    return nullptr;
}

static napi_value DeliverQrResult(napi_env env, napi_callback_info info) {
    size_t argc = 1;
    napi_value args[1];
    napi_get_cb_info(env, info, &argc, args, nullptr, nullptr);
    if (argc < 1 || args[0] == nullptr) {
        nanxin_qr_scan_result(nullptr);
        return nullptr;
    }
    napi_valuetype type = napi_undefined;
    napi_typeof(env, args[0], &type);
    if (type != napi_string) {
        nanxin_qr_scan_result(nullptr);
        return nullptr;
    }
    size_t length = 0;
    if (napi_get_value_string_utf8(env, args[0], nullptr, 0, &length) != napi_ok) {
        nanxin_qr_scan_result(nullptr);
        return nullptr;
    }
    std::string buffer(length + 1, '\0');
    size_t copied = 0;
    if (napi_get_value_string_utf8(env, args[0], &buffer[0], length + 1, &copied) != napi_ok) {
        nanxin_qr_scan_result(nullptr);
        return nullptr;
    }
    // libkn_api.h 中 Kotlin/Native @CName 导出签名为 void(void*)
    nanxin_qr_scan_result(const_cast<char*>(buffer.c_str()));
    return nullptr;
}

EXTERN_C_START
static napi_value Init(napi_env env, napi_value exports) {
    androidx_compose_ui_arkui_init(env, exports);
    napi_property_descriptor desc[] = {
        {"MainArkUIViewController", nullptr, MainArkUIViewController, nullptr, nullptr, nullptr, napi_default, nullptr},
        {"installBridge", nullptr, InstallBridge, nullptr, nullptr, nullptr, napi_default, nullptr},
        {"deliverFileResult", nullptr, DeliverFileResult, nullptr, nullptr, nullptr, napi_default, nullptr},
        {"deliverPreviewResult", nullptr, DeliverPreviewResult, nullptr, nullptr, nullptr, napi_default, nullptr},
        {"deliverLocationUpdate", nullptr, DeliverLocationUpdate, nullptr, nullptr, nullptr, napi_default, nullptr},
        {"deliverLocationError", nullptr, DeliverLocationError, nullptr, nullptr, nullptr, napi_default, nullptr},
        {"deliverQrResult", nullptr, DeliverQrResult, nullptr, nullptr, nullptr, napi_default, nullptr},
    };
    napi_define_properties(env, exports, sizeof(desc) / sizeof(desc[0]), desc);
    return exports;
}
EXTERN_C_END

static napi_module nanxinModule = {
    .nm_version = 1,
    .nm_flags = 0,
    .nm_filename = nullptr,
    .nm_register_func = Init,
    .nm_modname = "entry",
    .nm_priv = ((void*)0),
    .reserved = { 0 },
};

extern "C" __attribute__((constructor)) void RegisterEntryModule(void)
{
    napi_module_register(&nanxinModule);
}
