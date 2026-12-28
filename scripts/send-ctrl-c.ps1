# Presses Ctrl+C in the hidden window of another program. It runs apart because it has to leave its own window first.
param([Parameter(Mandatory)][uint32]$ProcessId)

$console = Add-Type -Namespace Taverna -Name Console -PassThru -MemberDefinition @'
[DllImport("kernel32.dll")] public static extern bool FreeConsole();
[DllImport("kernel32.dll")] public static extern bool AttachConsole(uint processId);
[DllImport("kernel32.dll")] public static extern bool SetConsoleCtrlHandler(IntPtr handler, bool add);
[DllImport("kernel32.dll")] public static extern bool GenerateConsoleCtrlEvent(uint controlEvent, uint processGroupId);
'@

$console::FreeConsole() | Out-Null
if (-not $console::AttachConsole($ProcessId)) { exit 1 }
# This script is now in that window too, and must not close itself.
$console::SetConsoleCtrlHandler([IntPtr]::Zero, $true) | Out-Null
$sent = $console::GenerateConsoleCtrlEvent(0, 0)
Start-Sleep -Milliseconds 300
if (-not $sent) { exit 1 }
