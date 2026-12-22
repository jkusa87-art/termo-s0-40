# Prawdziwa instalacja w Windows: cicha instalacja, start, aktualizacja, odinstalowanie bez śmieci.
param([Parameter(Mandatory)][string]$Setup, [Parameter(Mandatory)][string]$Version)
$ErrorActionPreference = 'Stop'
$dir = "$env:ProgramFiles\Termo S0-40 by Paker"
$key = 'HKLM:\Software\Microsoft\Windows\CurrentVersion\Uninstall\PakerTermo'
$link = "$env:ProgramData\Microsoft\Windows\Start Menu\Programs\Termo S0-40 by Paker.lnk"
$other = "$dir\moj-plik.txt"
function Check($ok, $what) { if (-not $ok) { throw "BLAD: $what" }; Write-Host "OK: $what" }
foreach ($round in 1, 2) {
  $p = Start-Process $Setup '/S' -Wait -PassThru
  Check ($p.ExitCode -eq 0) "instalacja $round"
  $r = Get-ItemProperty $key
  Check ($r.DisplayName -eq 'Termo S0-40 by Paker' -and $r.DisplayVersion -eq $Version -and $r.Publisher -eq 'pakersoft.com') 'wpis w Aplikacjach'
  Check ((Test-Path $link) -and (Test-Path "$dir\TermoS040.exe") -and (Test-Path "$dir\license.txt")) 'skrot, program i licencja'
}
$app = Start-Process "$dir\TermoS040.exe" '--no-camera' -PassThru
Start-Sleep 12
Check (-not $app.HasExited) 'program dziala po instalacji'
Stop-Process -Id $app.Id -Force
Start-Sleep 2
Set-Content $other 'plik uzytkownika'
Start-Process "$dir\Odinstaluj.exe" "/S _?=$dir" -Wait
Check (-not (Test-Path $key) -and -not (Test-Path $link) -and -not (Test-Path "$dir\TermoS040.exe") -and -not (Test-Path "$dir\_internal")) 'odinstalowanie'
Check (Test-Path $other) 'cudzy plik zostal nietkniety'
Remove-Item $other
