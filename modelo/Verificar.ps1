# PowerShell 7 y JDK 17. Se descargan los JAR a la caché temporal y solo se inspeccionan.
param([string] $DirectorioJava, [string] $Cache = (Join-Path ([IO.Path]::GetTempPath()) 'Orbital-Mek-10.4.16.80'))
$ErrorActionPreference = 'Stop'
if (!$DirectorioJava) {
  if ($env:JAVA_HOME) { $DirectorioJava = Join-Path $env:JAVA_HOME bin }
  elseif (Get-Command javac -ErrorAction SilentlyContinue) { $DirectorioJava=Split-Path (Get-Command javac).Source }
  else { $DirectorioJava=Join-Path $env:LOCALAPPDATA 'Packages\Microsoft.4297127D64EC6_8wekyb3d8bbwe\LocalCache\Local\runtime\java-runtime-gamma\windows-x64\java-runtime-gamma\bin' }
}
if (!(Test-Path -LiteralPath "$DirectorioJava\javap.exe")) {throw 'Indique el directorio bin de JDK 17 mediante -DirectorioJava'}
New-Item -ItemType Directory -Force -Path $Cache | Out-Null
$objetivos = @(
  @('Mekanism-1.20.1-10.4.16.80.jar','Ce6I4WUE/versions/uxe1WQp4','3B0D191FA4A45E662F9725991D76A30192F30186ABB2BA694B873B5F7B9358D2'),
  @('Mekanism-1.20.1-10.4.16.80-api.jar','Ce6I4WUE/versions/uxe1WQp4','EB7E6F45BB95052D2DDBC158A048E058074E8853EEE430CA9F4D6B3ED46413C1'),
  @('MekanismGenerators-1.20.1-10.4.16.80.jar','OFVYKsAk/versions/Th4Czz4N','BE2D5B8553F8638CFABF491002F95CEF6ACEF210F627ADDB391F5AF713502512'),
  @('MekanismAdditions-1.20.1-10.4.16.80.jar','a6F3uASn/versions/RFiZ24he','980A86196B872CA7A66A76D37FE2119097BEB8E9CC7F0FAD44AA0BB47F7D83A4'),
  @('MekanismTools-1.20.1-10.4.16.80.jar','tqQpq1lt/versions/VzpFbUpF','29089222FD52D272D767D7D2F62B9E6B401B3280A212BE096EAEDB0FC48AACFB')
)
foreach ($obj in $objetivos) {
  $nombre,$ruta,$hash=$obj
  $archivo=Join-Path $Cache $nombre
  if (!(Test-Path -LiteralPath $archivo)) {
    Invoke-WebRequest -Uri "https://cdn.modrinth.com/data/$ruta/$nombre" -OutFile $archivo -TimeoutSec 120
  }
  if((Get-FileHash -LiteralPath $archivo -Algorithm SHA256).Hash -ne $hash){throw "SHA-256 distinto en $nombre"}
}
function Read-EntradaJar($zip,$ruta) {
  $entrada=$zip.GetEntry($ruta)
  if($null -eq $entrada){throw "Falta $ruta"}
  $lector=[IO.StreamReader]::new($entrada.Open())
  try {return $lector.ReadToEnd()} finally {$lector.Dispose()}
}
$jar=Join-Path $Cache $objetivos[0][0]
$api=Join-Path $Cache $objetivos[1][0]
$gen=Join-Path $Cache $objetivos[2][0]
$m=[IO.Compression.ZipFile]::OpenRead($jar)
$g=[IO.Compression.ZipFile]::OpenRead($gen)
try {
  $insumos=Get-Content -Raw -Encoding utf8 -LiteralPath "$PSScriptRoot\insumos.json" | ConvertFrom-Json -AsHashtable
  foreach($id in $insumos.Values) {
    $mod,$pieza=$id.Split(':')
    if($mod -eq 'mekanismgenerators'){$z=$g} elseif($mod -eq 'mekanism'){$z=$m} else{continue}
    if($pieza -eq 'hydrogen'){continue}
    if(!$z.GetEntry("assets/$mod/models/item/$pieza.json")){throw "Sin modelo de ítem para $id"}
  }
  function Read-RecetaMek([string] $ruta) {
    Read-EntradaJar $m "data/mekanism/recipes/$ruta.json" | ConvertFrom-Json
  }
  $w=Read-RecetaMek 'separator/water'
  if($w.input.amount -ne 2 -or $w.leftGasOutput.amount -ne 2 -or $w.rightGasOutput.amount -ne 1 -or $w.leftGasOutput.gas -ne 'mekanism:hydrogen' -or $w.rightGasOutput.gas -ne 'mekanism:oxygen'){throw 'Electrólisis'}
  foreach($elemento in 'oxygen','ethene'){
    $r=Read-RecetaMek "rotary/$elemento"
    if($r.gasInput.amount -ne 1 -or $r.fluidOutput.amount -ne 1 -or $r.gasInput.gas -ne "mekanism:$elemento" -or $r.fluidOutput.fluid -ne "mekanism:$elemento"){throw "Rotary $elemento"}
  }
  $p=Read-RecetaMek 'reaction/substrate/water_hydrogen'
  if($p.itemInput.amount -ne 2 -or $p.fluidInput.amount -ne 10 -or $p.gasInput.amount -ne 100 -or $p.gasOutput.amount -ne 100 -or $p.gasOutput.gas -ne 'mekanism:ethene' -or $p.duration -ne 100){throw 'PRC'}
  if((Read-RecetaMek 'crushing/biofuel/wheat').output.count -ne 5){throw 'Bio Fuel'}
  if((Read-RecetaMek 'enriching/hdpe_sheet').input.amount -ne 3){throw 'HDPE'}
  if((Read-EntradaJar $g 'data/mekanismgenerators/recipes/solar_panel.json'|ConvertFrom-Json).result.item -ne 'mekanismgenerators:solar_panel'){throw 'Panel solar'}
  $capa=Read-EntradaJar $m 'META-INF/mods.toml'
  if(!$capa.Contains('[47.1.1,)')){throw 'Revisar Forge'}
} finally {$m.Dispose();$g.Dispose()}
$firmas=& "$DirectorioJava\javap.exe" -public -classpath "$api;$jar;$gen" mekanism.api.IConfigurable mekanism.api.IConfigCardAccess mekanism.api.MekanismAPI mekanism.api.chemical.gas.IGasHandler mekanism.api.chemical.IChemicalHandler mekanism.api.security.ISecurityUtils mekanism.api.heat.IHeatHandler mekanism.api.energy.IEnergyConversionHelper mekanism.common.capabilities.Capabilities
if($LASTEXITCODE -ne 0){throw 'javap'}
foreach($s in 'onSneakRightClick','getConfigurationData','GAS_REGISTRY_NAME','insertChemical','canAccessObject','handleHeat','feConversion','GAS_HANDLER','CONFIGURABLE','HEAT_HANDLER') {
  if(!($firmas -match $s)){throw "Falta $s"}
}
Write-Output 'OK · JAR, modelos de insumos, recetas de referencia y firmas.'
& node "$PSScriptRoot\calcular.mjs"
if($LASTEXITCODE -ne 0){throw 'Presupuestos'}
Get-ChildItem -LiteralPath "$PSScriptRoot\ejemplos" -File -Filter '*.json' | ForEach-Object {
  Get-Content -Raw -LiteralPath $_.FullName | ConvertFrom-Json | Out-Null
}
& "$DirectorioJava\javac.exe" -encoding UTF-8 --release 17 -d $Cache "$PSScriptRoot\Orbital.java"
if($LASTEXITCODE -ne 0){throw 'Compilación del modelo'}
& "$DirectorioJava\java.exe" '-Dfile.encoding=UTF-8' -cp $Cache Orbital
if($LASTEXITCODE -ne 0){throw 'Pruebas'}
