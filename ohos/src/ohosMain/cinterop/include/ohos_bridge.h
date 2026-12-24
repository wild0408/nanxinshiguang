#ifndef NANXIN_OHOS_BRIDGE_H
#define NANXIN_OHOS_BRIDGE_H

#ifdef __cplusplus
extern "C" {
#endif

void nanxin_bridge_open_url(const char* url);
void nanxin_bridge_copy_text(const char* label, const char* text);
void nanxin_bridge_show_toast(const char* message);
void nanxin_bridge_haptic(const char* kind);
int nanxin_bridge_scan_qr_code(void);

#ifdef __cplusplus
}
#endif

#endif
