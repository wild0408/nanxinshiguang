import { ArkUIViewController } from "@cpf-kmp-cmp/compose/src/main/cpp/types/libcompose_arkui_utils";

export const MainArkUIViewController: () => ArkUIViewController;
export const installBridge: (bridge: object) => void;
export const deliverQrResult: (text: string | null) => void;
export const deliverFileResult: (id: number, data: ArrayBuffer | null) => void;
