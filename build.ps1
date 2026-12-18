param(
  [Parameter(Mandatory)][string]$Instance,
  [string]$Libraries,
  [switch]$Test,
  [switch]$RunCart
)
$ErrorActionPreference='Stop'
Set-Location -LiteralPath $PSScriptRoot
$Instance=(Resolve-Path -LiteralPath $Instance).Path
if(!$Libraries){$Libraries=Join-Path (Split-Path -Parent (Split-Path -Parent $Instance)) 'libraries'}
$Libraries=(Resolve-Path -LiteralPath $Libraries).Path
$baseName=Split-Path -Leaf $Instance
$game="$Instance\$baseName.jar"
$manifest=Get-Content -LiteralPath "$Instance\$baseName.json" -Raw -Encoding UTF8 | ConvertFrom-Json
$ax="$Instance\mods\Axiom-6.1.3-for-MC26.3.jar"
$fabric=Get-ChildItem -LiteralPath "$Instance\mods" -Filter 'fabric-api-*+26.3.jar' | Select-Object -First 1 -ExpandProperty FullName
Add-Type -AssemblyName System.IO.Compression.FileSystem
$build=Join-Path $PSScriptRoot 'build'
$classes=Join-Path $build ("classes-"+[guid]::NewGuid().ToString("N"))
$tests=Join-Path $build ("tests-"+[guid]::NewGuid().ToString("N"))
New-Item -ItemType Directory -Path $classes,$tests,"$build\run" -Force | Out-Null
function Get-EmbeddedLibrary([string]$outer,[string]$pattern,[string]$name) {
    $zip=[System.IO.Compression.ZipFile]::OpenRead($outer)
    try {
        $item=$zip.Entries | Where-Object FullName -Like "META-INF/jars/$pattern" | Select-Object -First 1
        if(!$item){throw "Missing $pattern in $outer"}
        [IO.Compression.ZipFileExtensions]::ExtractToFile($item,"$build\$name.jar",$true)
    } finally { $zip.Dispose() }
}
Get-EmbeddedLibrary $ax 'axiomclientapi-unobf.jar' 'ax-api'
Get-EmbeddedLibrary $fabric 'fabric-lifecycle-events-v1-*.jar' 'lifecycle'
Get-EmbeddedLibrary $fabric 'fabric-api-base-*.jar' 'fbase'
$all=@($game,$ax,"$build\ax-api.jar","$build\lifecycle.jar","$build\fbase.jar","$Libraries\net\fabricmc\fabric-loader\0.19.5\fabric-loader-0.19.5.jar")
foreach($lib in $manifest.libraries){
    $part=$lib.name.Split(':')
    $path=$lib.downloads.artifact.path
    if(!$path){ $path=$part[0].Replace('.','\')+'\'+$part[1]+'\'+$part[2]+'\'+$part[1]+'-'+$part[2]+'.jar' }
    if(Test-Path -LiteralPath "$Libraries\$path" -PathType Leaf){$all+="$Libraries\$path"}
}
Get-EmbeddedLibrary $fabric 'fabric-block-getter-api-v2-*.jar' 'blockgetter'
$all=@($all | Where-Object { $_ -ne $ax }) + @("$build\blockgetter.jar",$ax)
$cp=($all | Select-Object -Unique) -join ';'
$sources=(Get-ChildItem -Recurse -Filter *.java -LiteralPath src).FullName
javac -proc:none --release 25 -encoding UTF-8 -cp $cp -d $classes $sources
if($LASTEXITCODE){throw "Compile failed"}
$output="$build\RailCurve-0.5.0-mc26.3.jar"
jar --create --file $output -C $classes . -C resources .
if($LASTEXITCODE){throw "Packaging failed"}
if($Test -or $RunCart) {
    $testsrc=(Get-ChildItem -Recurse -Filter *.java -LiteralPath tests).FullName
    javac -proc:none --release 25 -encoding UTF-8 -cp "$classes;$cp" -d $tests $testsrc
    if($LASTEXITCODE){throw "Test compile failed"}
    java '-Dstdout.encoding=UTF-8' -cp "$tests;$cp" railcurve.PackageCheck $output
    if($LASTEXITCODE){throw "Invalid Fabric metadata"}
    Push-Location "$build\run"
    try {
        if ($Test) { java -Xmx1800m -cp "$tests;$output;$cp" railcurve.Check
            if($LASTEXITCODE){throw "Check failed"} }
        if ($RunCart) { java -XX:ActiveProcessorCount=4 -Xmx2400m -cp "$tests;$output;$cp" railcurve.CartTest
            if($LASTEXITCODE){throw "Cart test failed"} }
    } finally { Pop-Location }
    if ($Test) {
        java '-Djava.awt.headless=true' -cp $tests railcurve.View
        if($LASTEXITCODE){throw "Drawing failed"}
    }
}
