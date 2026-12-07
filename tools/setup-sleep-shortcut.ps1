param([ValidateSet('Test','Sleep','Remove')][string]$Mode='Test')
$ErrorActionPreference='Stop'
$folder=Join-Path $env:LOCALAPPDATA 'DriftScroll'
$linkPath=Join-Path ([Environment]::GetFolderPath('Desktop')) 'Drift Sleep PC.lnk'
if($Mode -eq 'Remove') { if(Test-Path -LiteralPath $linkPath){Remove-Item -LiteralPath $linkPath}; Write-Output 'Sleep shortcut removed'; exit }
New-Item -ItemType Directory -Force -Path $folder | Out-Null
$scriptPath=Join-Path $folder 'sleep-action.ps1'
$marker=Join-Path $folder 'hotkey-test.txt'
if($Mode -eq 'Sleep' -and !(Test-Path -LiteralPath $marker)){throw 'Run Test setup and verify the hotkey from Android before arming Sleep.'}
if($Mode -eq 'Test') {
 if(Test-Path -LiteralPath $marker){Remove-Item -LiteralPath $marker}
 $body=@'
$ErrorActionPreference='Stop'
[IO.File]::WriteAllText((Join-Path $PSScriptRoot 'hotkey-test.txt'),[DateTimeOffset]::Now.ToString('o'))
'@
} else {
 $body=@'
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.Windows.Forms
$result=[System.Windows.Forms.Application]::SetSuspendState([System.Windows.Forms.PowerState]::Suspend,$false,$false)
if(!$result){[IO.File]::WriteAllText((Join-Path $PSScriptRoot 'sleep-error.txt'),'Windows declined sleep at '+[DateTimeOffset]::Now.ToString('o'))}
'@
}
Set-Content -LiteralPath $scriptPath -Value $body -Encoding UTF8
$shell=New-Object -ComObject WScript.Shell
$link=$shell.CreateShortcut($linkPath)
$link.TargetPath=Join-Path $env:WINDIR 'System32\WindowsPowerShell\v1.0\powershell.exe'
$link.Arguments='-NoProfile -WindowStyle Hidden -ExecutionPolicy Bypass -File "'+$scriptPath+'"'
$link.WorkingDirectory=$folder
$link.Hotkey='CTRL+ALT+F9'
$link.Description='Drift Scroll '+$Mode+' action. Runs once when invoked; no background service.'
$link.WindowStyle=7
$link.Save()
Write-Output ('Installed '+$Mode+' shortcut: '+$linkPath)
Write-Output ('Test receipt: '+$marker)
