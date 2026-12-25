#ifndef NANXIN_OHOS_BRIDGE_H
#define NANXIN_OHOS_BRIDGE_H

#ifdef __cplusplus
extern "C" {
#endif

void nanxin_bridge_open_url(const char* url);
void nanxin_bridge_copy_text(const char* label, const char* text);
void nanxin_bridge_share_text(const char* text, const char* title);
void nanxin_bridge_show_toast(const char* message);
void nanxin_bridge_haptic(const char* kind);
int nanxin_bridge_scan_qr_code(void);
int nanxin_bridge_file(int id, const char* name, const void* data, int size);
int nanxin_bridge_preview_file(int id, const char* name, const char* mime_type, const void* data, int size);
int nanxin_bridge_start_location(void);
void nanxin_bridge_stop_location(void);
int nanxin_bridge_check_notification_permission(int id);
int nanxin_bridge_request_notification_permission(int id);
void nanxin_bridge_open_notification_settings(void);
int nanxin_bridge_send_local_notification(const char* title, const char* body);
int nanxin_vpn_tls_connect(const char* host, int port, int timeout_ms);
int nanxin_vpn_tls_read(int handle, void* buf, int max_len);
int nanxin_vpn_tls_write(int handle, const void* buf, int len);
void nanxin_vpn_tls_close(int handle);

#ifdef __cplusplus
}
#endif

#endif
