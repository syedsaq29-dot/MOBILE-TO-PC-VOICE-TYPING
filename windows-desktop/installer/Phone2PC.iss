#define MyAppName "NEXVORA Desktop"
#ifndef MyAppVersion
  #define MyAppVersion "1.0.0"
#endif
#define MyAppPublisher "NEXVORA"
#define MyAppExeName "NEXVORA.exe"
#define MyAppId "{{7B6F5C41-29D4-47E1-9E3E-44291F812345}"

[Setup]
; Keep AppId stable for seamless in-place upgrades from earlier releases
AppId={#MyAppId}
AppName={#MyAppName}
AppVersion={#MyAppVersion}
AppVerName={#MyAppName} {#MyAppVersion}
AppPublisher={#MyAppPublisher}
DefaultDirName={autopf}\NEXVORA
DefaultGroupName=NEXVORA
DisableProgramGroupPage=yes
UsePreviousAppDir=yes
DirExistsWarning=no
OutputDir=output
OutputBaseFilename=NEXVORA-Setup
Compression=lzma2
SolidCompression=yes
WizardStyle=modern
PrivilegesRequired=lowest
SetupIconFile=..\Phone2PC.Desktop\Assets\nexvora.ico
UninstallDisplayName={#MyAppName}
UninstallDisplayIcon={app}\{#MyAppExeName}
ArchitecturesInstallIn64BitMode=x64compatible
AppMutex=NexvoraDesktopSingleInstance
CloseApplications=force
CloseApplicationsFilter=NEXVORA.exe,Phone2PC.Desktop.exe
RestartApplications=no
VersionInfoVersion={#MyAppVersion}.0

[Languages]
Name: "english"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"
Name: "autostart"; Description: "Start NEXVORA Desktop automatically when Windows starts"; GroupDescription: "Startup:"

[InstallDelete]
; Remove obsolete legacy executable and shortcuts so old UI never launches
Type: files; Name: "{app}\Phone2PC.Desktop.exe"
Type: files; Name: "{app}\Phone2PC.Desktop.dll"
Type: files; Name: "{app}\Phone2PC.Desktop.deps.json"
Type: files; Name: "{app}\Phone2PC.Desktop.runtimeconfig.json"
Type: files; Name: "{group}\Phone2PC Desktop.lnk"
Type: files; Name: "{autodesktop}\Phone2PC Desktop.lnk"

[Files]
Source: "..\publish\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{group}\{#MyAppName}"; Filename: "{app}\{#MyAppExeName}"
Name: "{autodesktop}\{#MyAppName}"; Filename: "{app}\{#MyAppExeName}"; Tasks: desktopicon

[Registry]
Root: HKCU; Subkey: "Software\Microsoft\Windows\CurrentVersion\Run"; ValueType: string; ValueName: "NEXVORADesktop"; ValueData: """{app}\{#MyAppExeName}"" --minimized"; Flags: uninsdeletevalue; Tasks: autostart

[Run]
Filename: "{app}\{#MyAppExeName}"; Description: "{cm:LaunchProgram,{#StringChange(MyAppName, '&', '&&')}}"; Flags: nowait postinstall skipifsilent

[Code]
procedure CloseRunningInstances();
var
  ResultCode: Integer;
begin
  Exec('taskkill.exe', '/F /IM NEXVORA.exe /T', '', SW_HIDE, ewWaitUntilTerminated, ResultCode);
  Exec('taskkill.exe', '/F /IM Phone2PC.Desktop.exe /T', '', SW_HIDE, ewWaitUntilTerminated, ResultCode);
  Sleep(500);
end;

procedure CleanupLegacyInstall(RootKey: Integer; SubKey: String);
var
  OldUninstall: String;
  ResultCode: Integer;
begin
  if RegQueryStringValue(RootKey, SubKey, 'UninstallString', OldUninstall) then
  begin
    OldUninstall := RemoveQuotes(OldUninstall);
    if FileExists(OldUninstall) then
    begin
      Exec(OldUninstall, '/VERYSILENT /SUPPRESSMSGBOXES /NORESTART', '', SW_HIDE, ewWaitUntilTerminated, ResultCode);
    end;
  end;
end;

function InitializeSetup(): Boolean;
begin
  CloseRunningInstances();
  RegDeleteValue(HKCU, 'Software\Microsoft\Windows\CurrentVersion\Run', 'Phone2PCDesktop');
  // Remove any conflicting per-machine (Program Files) copy if upgrading to per-user install
  CleanupLegacyInstall(HKLM, 'Software\Microsoft\Windows\CurrentVersion\Uninstall\{7B6F5C41-29D4-47E1-9E3E-44291F812345}_is1');
  CleanupLegacyInstall(HKLM, 'Software\WOW6432Node\Microsoft\Windows\CurrentVersion\Uninstall\{7B6F5C41-29D4-47E1-9E3E-44291F812345}_is1');
  Result := True;
end;

procedure CurStepChanged(CurStep: TSetupStep);
begin
  if CurStep = ssInstall then
  begin
    CloseRunningInstances();
  end;
end;
