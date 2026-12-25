# Lance le Desktop Head Unit (simulateur d'écran de voiture) connecté au
# téléphone en USB. Prérequis sur le téléphone : Android Auto > menu ⋮ >
# "Démarrer le serveur de l'unité centrale" (voir docs/02-android-auto.md).

$ErrorActionPreference = "Stop"
$env:Path = [Environment]::GetEnvironmentVariable("Path","Machine") + ";" + [Environment]::GetEnvironmentVariable("Path","User")

$dhu = Join-Path $env:LOCALAPPDATA "Android\Sdk\extras\google\auto\desktop-head-unit.exe"
if (-not (Test-Path $dhu)) {
    throw "DHU introuvable : $dhu (voir docs/02-android-auto.md pour l'installer)"
}

adb forward tcp:5277 tcp:5277
& $dhu
