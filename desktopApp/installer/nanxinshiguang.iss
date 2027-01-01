; 南信拾光 Windows x64 Inno Setup 6 安装脚本（默认简体中文现代向导）
; 编译示例：
;   ISCC.exe /DAppVersion=2.21.0 /DSourceDir="desktopApp\build\compose\binaries\main\app\NanxinShiguang" /DOutputDir="dist-out" /DIconFile="desktopApp\src\jvmMain\resources\icon.ico" desktopApp\installer\nanxinshiguang.iss

#ifndef AppVersion
  #define AppVersion "2.21.0"
#endif

#ifndef SourceDir
  #define SourceDir "..\build\compose\binaries\main\app\NanxinShiguang"
#endif

#ifndef OutputDir
  #define OutputDir "..\..\dist-out"
#endif

#ifndef IconFile
  #define IconFile "..\src\jvmMain\resources\icon.ico"
#endif

#ifndef ChineseIsl
  #define ChineseIsl "Languages\ChineseSimplified.isl"
#endif

#ifndef AppExeName
  #define AppExeName "NanxinShiguang.exe"
#endif

#define AppName "南信拾光"
#define AppPublisher "wild0408"
#define AppURL "https://github.com/wild0408/nanxinshiguang"

[Setup]
AppId={{8F4B2C1A-7D3E-4E92-A8C1-040820260001}
AppName={#AppName}
AppVersion={#AppVersion}
AppVerName={#AppName} {#AppVersion}
AppPublisher={#AppPublisher}
AppPublisherURL={#AppURL}
AppSupportURL={#AppURL}/issues
AppUpdatesURL={#AppURL}/releases
DefaultDirName={autopf}\NanxinShiguang
DefaultGroupName={#AppName}
DisableProgramGroupPage=yes
; 优先单用户免 UAC 安装，同时允许用户选择为所有用户安装
PrivilegesRequired=lowest
PrivilegesRequiredOverridesAllowed=dialog
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
OutputDir={#OutputDir}
OutputBaseFilename=nanxinshiguang-v{#AppVersion}-windows-x64-setup
SetupIconFile={#IconFile}
UninstallDisplayIcon={app}\{#AppExeName}
UninstallDisplayName={#AppName}
WizardStyle=modern
ShowLanguageDialog=no
Compression=lzma2/ultra64
SolidCompression=yes
LZMAUseSeparateProcess=yes
CloseApplications=yes
RestartApplications=no
ChangesAssociations=no

[Languages]
; 默认简体中文界面（优先使用编译器同版本内置简体中文语言文件，缺失时回退仓库内置文件）
Name: "chinesesimplified"; MessagesFile: "{#ChineseIsl}"

[Tasks]
Name: "desktopicon"; Description: "创建桌面快捷方式(&D)"; GroupDescription: "附加任务:"

[Files]
Source: "{#SourceDir}\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{autoprograms}\{#AppName}"; Filename: "{app}\{#AppExeName}"
Name: "{autodesktop}\{#AppName}"; Filename: "{app}\{#AppExeName}"; Tasks: desktopicon

[Run]
Filename: "{app}\{#AppExeName}"; Description: "立即启动 {#AppName}"; Flags: nowait postinstall skipifsilent
