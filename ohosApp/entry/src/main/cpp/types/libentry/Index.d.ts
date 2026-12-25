import { ArkUIViewController } from "@cpf-kmp-cmp/compose/src/main/cpp/types/libcompose_arkui_utils";

export const MainArkUIViewController: () => ArkUIViewController;
export const installBridge: (bridge: object) => void;
export const deliverQrResult: (text: string | null) => void;
export const deliverFileResult: (id: number, data: ArrayBuffer | null) => void;
export const deliverPreviewResult: (id: number, ok: boolean) => void;
export const deliverLocationUpdate: (lng: number, lat: number, accuracyMeters: number) => void;
export const deliverLocationError: (message: string) => void;
