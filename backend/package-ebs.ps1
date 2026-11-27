$ErrorActionPreference = 'Stop'

$backendDirectory = $PSScriptRoot
$targetDirectory = Join-Path $backendDirectory 'target'

& mvn -f (Join-Path $backendDirectory 'pom.xml') clean package
if ($LASTEXITCODE -ne 0) {
    throw "Maven packaging failed with exit code $LASTEXITCODE."
}

$jarCandidates = @(
    Get-ChildItem -LiteralPath $targetDirectory -File -Filter '*.jar' |
        Where-Object { $_.Name -ne 'healthdekho-api.jar' }
)

if ($jarCandidates.Count -ne 1) {
    throw "Expected one packaged backend JAR in '$targetDirectory', found $($jarCandidates.Count)."
}

$uploadJar = Join-Path $targetDirectory 'healthdekho-api.jar'
Copy-Item -LiteralPath $jarCandidates[0].FullName -Destination $uploadJar -Force
Write-Output "Elastic Beanstalk upload artifact: $uploadJar"
