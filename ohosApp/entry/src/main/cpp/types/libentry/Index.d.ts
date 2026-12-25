import { ArkUIViewController } from "@cpf-kmp-cmp/compose/src/main/cpp/types/libcompose_arkui_utils";

export const MainArkUIViewController: () => ArkUIViewController;
export const installBridge: (bridge: object) => void;
export const deliverQrResult: (text: string | null) => void;
export const deliverFileResult: (id: number, data: ArrayBuffer | null) => void;
export const deliverPreviewResult: (id: number, ok: boolean) => void;
export const deliverLocationUpdate: (lng: number, lat: number, accuracyMeters: number) => void;
export const deliverLocationError: (message: string) => void;
export const deliverVpnTlsConnect: (handle: number, ok: boolean) => void;
export const deliverVpnTlsData: (handle: number, data: ArrayBuffer) => void;
export const deliverVpnTlsWrite: (handle: number, ok: boolean) => void;
export const deliverVpnTlsClose: (handle: number) => void;
export const notifyVpnNetworkChanged: () => void;
export const notifyVpnAppForeground: () => void;
export const deliverNotificationPermission: (id: number, granted: boolean) => void;
export const deliverSharedText: (text: string) => void;
