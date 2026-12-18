param([Parameter(Mandatory=$true)][string]$PhoneIp)
$ErrorActionPreference = 'Stop'
if ($PhoneIp -notmatch '^100\.(6[4-9]|[7-9][0-9]|1[01][0-9]|12[0-7])\.[0-9]{1,3}\.[0-9]{1,3}$') { throw 'Enter the phone Tailscale IPv4 address.' }
$parsed = [System.Net.IPAddress]::Parse($PhoneIp)
if ($parsed.ToString() -ne $PhoneIp) { throw 'Use canonical IPv4 notation.' }
$ts = Get-Command tailscale.exe -ErrorAction SilentlyContinue
if ($ts) { $exe = $ts.Source } else { $exe = Join-Path $env:ProgramFiles 'Tailscale\tailscale.exe' }
if (!(Test-Path $exe)) { throw 'Install Tailscale for Windows first.' }
Write-Host 'Achiggi Cloud - network diagnostics'
& $exe ip -4
& $exe ping --c=3 $PhoneIp
$pingExit = $LASTEXITCODE
Write-Host "Tailscale ping exit code: $pingExit"
foreach ($name in @('steam','vrserver','vrcompositor','alvr_dashboard')) {
  $running = @(Get-Process -Name $name -ErrorAction SilentlyContinue).Count -gt 0
  Write-Host ("{0}: {1}" -f $name, $(if($running){'running'}else{'not running / not detected'}))
}
Write-Host 'Add the real PhoneVR hostname and phone VPN IP manually in ALVR.'
Write-Host 'No VR stream verified. No system configuration changed.'
