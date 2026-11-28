$ErrorActionPreference = 'Stop'

$rootDirectory = $PSScriptRoot
$backendDirectory = Join-Path $rootDirectory 'backend'
$frontendDirectory = Join-Path $rootDirectory 'frontend'
$targetDirectory = Join-Path $backendDirectory 'target'
$frontendBuildDirectory = Join-Path $frontendDirectory 'dist'
$ebextensionsDirectory = Join-Path $backendDirectory '.ebextensions'
$outputDirectory = Join-Path $rootDirectory 'deployment-package'
$buildId = [guid]::NewGuid().ToString('N')
$stagingDirectory = Join-Path $rootDirectory ".deployment-package-stage-$buildId"
$backupDirectory = Join-Path $rootDirectory ".deployment-package-backup-$buildId"

try {
    Push-Location $backendDirectory
    try {
        & mvn clean package
        $mavenExitCode = $LASTEXITCODE
    }
    finally {
        Pop-Location
    }
    if ($mavenExitCode -ne 0) {
        throw "Maven packaging failed with exit code $mavenExitCode."
    }

    & npm --prefix $frontendDirectory run build
    if ($LASTEXITCODE -ne 0) {
        throw "Frontend build failed with exit code $LASTEXITCODE."
    }

    $jarCandidates = @(
        Get-ChildItem -LiteralPath $targetDirectory -File -Filter '*.jar' |
            Where-Object { $_.Name -ne 'healthdekho-api.jar' }
    )

    if ($jarCandidates.Count -ne 1) {
        throw "Expected one packaged backend JAR in '$targetDirectory', found $($jarCandidates.Count)."
    }
    if (-not (Test-Path -LiteralPath $ebextensionsDirectory -PathType Container)) {
        throw "Elastic Beanstalk configuration directory was not found: $ebextensionsDirectory"
    }
    if (-not (Test-Path -LiteralPath (Join-Path $ebextensionsDirectory 'securitygroup.config') -PathType Leaf)) {
        throw "Expected securitygroup.config in '$ebextensionsDirectory'."
    }
    if (-not (Test-Path -LiteralPath (Join-Path $frontendBuildDirectory 'index.html') -PathType Leaf)) {
        throw "Frontend build output was not found at '$frontendBuildDirectory'."
    }

    $backendSourceDirectory = Join-Path $stagingDirectory 'backend-source'
    $backendOutputDirectory = Join-Path $stagingDirectory 'backend'
    $frontendOutputDirectory = Join-Path $stagingDirectory 'frontend'
    $backendZip = Join-Path $backendOutputDirectory 'healthdekho-backend.zip'
    New-Item -ItemType Directory -Path $stagingDirectory | Out-Null
    New-Item -ItemType Directory -Path $backendSourceDirectory, $backendOutputDirectory, $frontendOutputDirectory |
        Out-Null

    Copy-Item -LiteralPath $jarCandidates[0].FullName `
        -Destination (Join-Path $backendSourceDirectory 'healthdekho-api.jar')
    Copy-Item -LiteralPath $ebextensionsDirectory -Destination $backendSourceDirectory -Recurse -Force
    Copy-Item -Path (Join-Path $frontendBuildDirectory '*') `
        -Destination $frontendOutputDirectory -Recurse -Force

    Add-Type -AssemblyName System.IO.Compression
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $archive = [System.IO.Compression.ZipFile]::Open(
        $backendZip,
        [System.IO.Compression.ZipArchiveMode]::Create
    )
    try {
        Get-ChildItem -LiteralPath $backendSourceDirectory -File -Recurse | ForEach-Object {
            $relativePath = $_.FullName.Substring($backendSourceDirectory.Length)
            $entryName = $relativePath.TrimStart([char[]]@('\', '/')).Replace('\', '/')
            [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile(
                $archive,
                $_.FullName,
                $entryName
            ) | Out-Null
        }
    }
    finally {
        $archive.Dispose()
    }

    $archive = [System.IO.Compression.ZipFile]::OpenRead($backendZip)
    try {
        $archiveEntries = @($archive.Entries | ForEach-Object { $_.FullName })
    }
    finally {
        $archive.Dispose()
    }
    $hasApplicationJar = $archiveEntries -contains 'healthdekho-api.jar'
    $hasEbextensionsConfig = $archiveEntries -contains '.ebextensions/securitygroup.config'
    if (-not $hasApplicationJar -or -not $hasEbextensionsConfig) {
        throw 'Backend deployment ZIP is missing the application JAR or Elastic Beanstalk configuration.'
    }
    Remove-Item -LiteralPath $backendSourceDirectory -Recurse -Force

    if (Test-Path -LiteralPath $outputDirectory) {
        Move-Item -LiteralPath $outputDirectory -Destination $backupDirectory
    }
    try {
        Move-Item -LiteralPath $stagingDirectory -Destination $outputDirectory
    }
    catch {
        if (Test-Path -LiteralPath $backupDirectory -PathType Container) {
            Move-Item -LiteralPath $backupDirectory -Destination $outputDirectory
        }
        throw
    }
    if (Test-Path -LiteralPath $backupDirectory -PathType Container) {
        Remove-Item -LiteralPath $backupDirectory -Recurse -Force
    }

    Write-Output "Deployment package: $outputDirectory"
    Write-Output "Elastic Beanstalk upload ZIP: $(Join-Path $outputDirectory 'backend\healthdekho-backend.zip')"
    Write-Output "Frontend build folder: $(Join-Path $outputDirectory 'frontend')"
}
finally {
    if (Test-Path -LiteralPath $stagingDirectory -PathType Container) {
        Remove-Item -LiteralPath $stagingDirectory -Recurse -Force
    }
}
