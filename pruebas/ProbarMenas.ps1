#Requires -Version 7.0
# pwsh -File .\pruebas\ProbarMenas.ps1 [-SoloTerreno] [-Jdk ...] [-Forge ...] [-Minecraft ...] [-Mekanism ...]
# Sólo lee el código y los recursos, sin ejecutar Gradle, Forge ni Minecraft.
param(
    [string]$Jdk = $env:JAVA_HOME,
    [string]$Forge,
    [string]$Minecraft,
    [string]$Mekanism,
    [switch]$SoloTerreno
)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot
$src = Join-Path $root 'forge/src/main'
$classes = Join-Path $PSScriptRoot '.clases-luna'
if (!$Jdk) { $Jdk = Join-Path $env:TEMP 'Orbital-Mek-10.4.16.80/jdk' }
& "$Jdk/bin/javac" --release 17 -encoding UTF-8 -d $classes "$src/java/ar/orbital/LunarGeology.java" "$PSScriptRoot/MuestreoLunar.java"
if ($LASTEXITCODE) { throw 'Falló la compilación de MuestreoLunar' }
& "$Jdk/bin/java" '-Dfile.encoding=UTF-8' -Xmx160m '-XX:ActiveProcessorCount=2' -cp $classes ar.orbital.MuestreoLunar
if ($LASTEXITCODE) { throw 'Falló el muestreo lunar' }
if ($SoloTerreno) { return }

$cache = Join-Path $HOME '.gradle/caches/forge_gradle'
if (!$Forge) {
    $Forge = "$cache/minecraft_user_repo/net/minecraftforge/forge/1.20.1-47.4.28_mapped_official_1.20.1/forge-1.20.1-47.4.28_mapped_official_1.20.1.jar"
}
if (!$Minecraft) { $Minecraft = "$cache/minecraft_repo/versions/1.20.1/client.jar" }
if (!$Mekanism) { $Mekanism = "$root/Entrega/mods/Mekanism-1.20.1-10.4.16.80.jar" }

function Read-OreData([string]$Path, $Archive) {
    $file = "data/$Path.json"
    if (!$Archive) { return Get-Content -Raw -LiteralPath "$src/resources/$file" | ConvertFrom-Json -AsHashtable }
    $entry = $Archive.GetEntry($file)
    if (!$entry) { throw "No se encontró $file" }
    $reader = [IO.StreamReader]::new($entry.Open())
    try { $reader.ReadToEnd() | ConvertFrom-Json -AsHashtable } finally { $reader.Dispose() }
}
function Assert-OreData([bool]$Valid, [string]$Detail) {
    if (!$Valid) { throw "Error en $id / $Detail" }
}

# Mena, etiqueta de Forge, botín sin toque de seda y producto final.
$ores = @(
    @('ilmenite','iron','minecraft:raw_iron','minecraft:iron_ingot'),
    @('bauxite','aluminum','mekorbital:alumina','mekorbital:aluminio'),
    @('osmium','osmium','mekanism:raw_osmium','mekanism:ingot_osmium'),
    @('copper','copper','minecraft:raw_copper','minecraft:copper_ingot'),
    @('tin','tin','mekanism:raw_tin','mekanism:ingot_tin'),
    @('gold','gold','minecraft:raw_gold','minecraft:gold_ingot')
)
$jars = @{}
try {
    $jars.forge = [IO.Compression.ZipFile]::OpenRead($Forge)
    $jars.mek = [IO.Compression.ZipFile]::OpenRead($Mekanism)
    $jars.mc = [IO.Compression.ZipFile]::OpenRead($Minecraft)
    $hashes = @()
    foreach ($ore in $ores) {
        $name, $metal, $raw, $ingot = $ore
        $key = "lunar_$name"
        $id = "mekorbital:$key"
        $mekMetal = $raw.StartsWith('mekanism:')
        $oreTag = "forge:ores/$metal"
        $rawTag = "forge:raw_materials/$metal"
        $proc = "mekanism/recipes/processing/$metal"
        $recipes = 'mekorbital/recipes/lunar'
        $pickaxes = Read-OreData 'minecraft/tags/blocks/mineable/pickaxe'
        Assert-OreData ($pickaxes.values -contains $id) 'pico'
        $ironTool = (Read-OreData 'minecraft/tags/blocks/needs_iron_tool').values -contains $id
        $stoneTool = (Read-OreData 'minecraft/tags/blocks/needs_stone_tool').values -contains $id
        Assert-OreData ($ironTool -eq ($metal -eq 'gold') -and $stoneTool -ne $ironTool) 'nivel de herramienta'
        foreach ($kind in 'items','blocks') {
            $tags = "forge/tags/$kind"
            $tag = Read-OreData "$tags/ores/$metal"
            Assert-OreData (!$tag.replace -and $tag.values -contains $id) "$kind / $oreTag"
            $dense = (Read-OreData "$tags/ore_rates/dense").values -contains $id
            $single = (Read-OreData "$tags/ore_rates/singular").values -contains $id
            Assert-OreData ($dense -eq ($metal -eq 'copper') -and $dense -ne $single) "$kind / ore_rates"
            if ($metal -in 'iron','copper','gold') {
                $vanilla = Read-OreData "minecraft/tags/$kind/$($metal)_ores"
                Assert-OreData ($vanilla.values -contains $id) "$kind / etiqueta de Minecraft"
            }
            $all = foreach ($jar in $null, $jars.mek, $jars.forge) { (Read-OreData "$tags/ores" $jar).values }
            Assert-OreData ($all -contains "#$oreTag") "$kind / forge:ores"
        }
        $loot = Read-OreData "mekorbital/loot_tables/blocks/$key"
        $pool = $loot.pools[0]
        Assert-OreData ($loot.pools.Count -eq 1 -and $pool.rolls -eq 1 -and $pool.entries.Count -eq 1 -and $pool.entries[0].type -eq 'minecraft:alternatives') 'tirada única'
        $silk, $normal = $pool.entries[0].children
        $test = $silk.conditions[0]
        $enchant = $test.predicate.enchantments[0]
        Assert-OreData ($silk.name -eq $id -and $test.condition -eq 'minecraft:match_tool' -and $enchant.enchantment -eq 'minecraft:silk_touch' -and $enchant.levels.min -eq 1) 'toque de seda'
        $bonus = @($normal.functions | Where-Object { $_.function -eq 'minecraft:apply_bonus' -and $_.enchantment -eq 'minecraft:fortune' })
        Assert-OreData ($normal.name -eq $raw -and !$normal.conditions -and $bonus.Count -eq 1 -and $bonus[0].formula -eq 'minecraft:ore_drops') 'botín y fortuna'
        if ($metal -eq 'copper') {
            $quantity = $normal.functions[0]
            Assert-OreData ($quantity.function -eq 'minecraft:set_count' -and $quantity.count.type -eq 'minecraft:uniform' -and $quantity.count.min -eq 2 -and $quantity.count.max -eq 5) 'cantidad de cobre'
        }
        if ($name -eq 'bauxite') {
            $recipe = Read-OreData "$recipes/bauxite_enriching"
            Assert-OreData ($recipe.input.ingredient.item -eq $id -and $recipe.output.item -eq $raw) 'alúmina'
        } else {
            $recipe = Read-OreData "$proc/dust/from_ore" $jars.mek
            Assert-OreData ($recipe.input.ingredient.tag -eq $oreTag -and $recipe.output.item -eq "mekanism:dust_$metal") 'polvo'
            $rawRecipe = Read-OreData "$proc/dust/from_raw_ore" $jars.mek
            $provider = if ($mekMetal) { $jars.mek } else { $jars.forge }
            $rawIds = (Read-OreData "forge/tags/items/raw_materials/$metal" $provider).values
            Assert-OreData ($rawIds -contains $raw -and $rawRecipe.input.ingredient.tag -eq $rawTag -and $rawRecipe.output.item -eq $recipe.output.item) 'enriquecimiento de recurso en bruto'
        }
        Assert-OreData ($recipe.type -eq 'mekanism:enriching' -and $recipe.output.count -eq 2) 'enriquecedora'
        foreach ($type in 'smelting','blasting') {
            if ($mekMetal) {
                $direct = Read-OreData "$proc/ingot/from_ore_$type" $jars.mek
                $processed = Read-OreData "$proc/ingot/from_raw_$type" $jars.mek
                Assert-OreData ($direct.ingredient.tag -eq $oreTag -and $processed.ingredient.tag -eq $rawTag) $type
            } else {
                $direct = Read-OreData "$recipes/$($name)_$type"
                if ($name -eq 'bauxite') {
                    $processed = if ($type -eq 'smelting') { Read-OreData 'mekorbital/recipes/aluminio' } else { Read-OreData "$recipes/alumina_blasting" }
                } else {
                    $processed = Read-OreData "minecraft/recipes/$($metal)_ingot_from_$($type)_raw_$metal" $jars.mc
                }
                Assert-OreData ($direct.ingredient.item -eq $id -and $processed.ingredient.item -eq $raw) $type
            }
            foreach ($r in $direct, $processed) {
                Assert-OreData ($r.type -eq "minecraft:$type" -and $r.result -eq $ingot) "$type / lingote"
            }
        }
        $assets = "$src/resources/assets/mekorbital"
        $states = Get-Content "$assets/blockstates/$key.json" -Raw | ConvertFrom-Json -AsHashtable
        $variants = $states.variants['']
        Assert-OreData ($variants.Count -eq 8) 'variantes'
        foreach ($model in $key, "$($key)_alt") {
            $angles = @($variants | Where-Object { $_.model -eq "mekorbital:block/$model" } | ForEach-Object { $_.y } | Sort-Object)
            Assert-OreData (($angles -join ',') -eq '0,90,180,270') "giros de $model"
            $block = Get-Content "$assets/models/block/$model.json" -Raw | ConvertFrom-Json -AsHashtable
            Assert-OreData ($block.textures.up -eq "mekorbital:block/$model" -and $block.textures.north -ne $block.textures.east) "caras de $model"
            $png = "$assets/textures/block/$model.png"
            $hash = (Get-FileHash -LiteralPath $png).Hash
            $header = [IO.File]::ReadAllBytes($png)
            Assert-OreData ($hashes -notcontains $hash -and ($header[16..23] -join ',') -eq '0,0,0,16,0,0,0,16') 'textura 16x16 distinta'
            $hashes += $hash
        }
        Write-Output "OK  $id -> $raw -> $ingot  /  enriquecedora -> 2 x $($recipe.output.item)"
    }
} finally {
    foreach ($jar in $jars.Values) { $jar.Dispose() }
}
