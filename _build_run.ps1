$ErrorActionPreference = 'Stop'
# _build_run.ps1 - [BianSeLongWuYin] CNPC-Gecko-Addon one-click build wrapper (called by .bat entry)
# All literal strings stay ASCII (comments in English), so PowerShell 5.1 parsing is safe
# regardless of GBK-vs-UTF8-noBOM. Only user-facing Chinese strings are built via [char]
# Unicode escapes. This makes the file pure ASCII and immune to encoding issues.
#
# NOTE: every provider cmdlet that derives a path from $workdir MUST use -LiteralPath,
# because the project dir and artifact name contain '[' and ']'.
#
# Artifact naming: Gradle already prefixes the archive (build.gradle
#   base { archivesName = '[<BianSeLongWuYin>]' + project.archives_base_name }) and appends
#   the version, e.g. [BianSeLongWuYin]CNPC-Gecko-Addon_WuYin-1.21.1-1.0.0.jar.
#   This wrapper renames it to the fixed version-less name
#   [BianSeLongWuYin]CNPC-Gecko-Addon_WuYin.jar after the build (user preference),
#   overwriting the previous build.
$workdir = $PSScriptRoot
if (-not $workdir) { $workdir = Split-Path -Parent $MyInvocation.MyCommand.Path }
Set-Location -LiteralPath $workdir

# Force console codepage to UTF-8 for output only; file parsing is already done.
try { chcp 65001 > $null } catch {}
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$OutputEncoding = [System.Text.Encoding]::UTF8

# ---- Build user-facing Chinese strings only via unicode escapes ----
# .bat filename: "Gou(Jian).bat" -> 0x6784 0x5EFA
$buildBat = [char]0x6784 + [char]0x5EFA + '.bat'
# artifact prefix: "[Bian Se Long Wu Yin]" -> 0x53D8 0x8272 0x9F99 0x65E0 0x57A0 0x7248
$prefix = '[' + [char]0x53D8 + [char]0x8272 + [char]0x9F99 + [char]0x65E0 + [char]0x57A0 + [char]0x7248 + ']'
# fixed artifact name (no version number)
$fixedName = $prefix + 'CNPC-Gecko-Addon_WuYin.jar'
# rest-of-name regex after the prefix. The project version is "1.21.1-1.0.0", which
# itself contains a hyphen, so accept any version-looking tail instead of a strict one.
$nameRegex = '^CNPC-Gecko-Addon_WuYin-\d.*\.jar$'

Write-Host ""
Write-Host "================================================================"
Write-Host ("  " + $prefix + " CNPC-Gecko-Addon_WuYin - One-click Build")
Write-Host ("  Workdir: " + $workdir)
Write-Host "================================================================"
Write-Host ""

# Step 1: Parse args
$task = $args[0]
$doClean = $false
if ($task -eq 'clean')   { $doClean = $true; $task = $args[1] }
if ($task -eq 'rebuild') { $doClean = $true; $task = 'build' }
if (-not $task) { $task = 'build' }

# Step 2: Find Gradle runner (same priority as reference projects)
$gradleCmd = $null
$gradleHow = $null

$gradleHome = $env:GRADLE_USER_HOME
if (-not $gradleHome) { $gradleHome = "$env:USERPROFILE\.gradle" }
$distBase = Join-Path $gradleHome 'wrapper\dists'
if (Test-Path -LiteralPath $distBase) {
    $found = Get-ChildItem -LiteralPath $distBase -Filter "gradle.bat" -Recurse -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($found) {
        $gradleCmd = $found.FullName
        $gradleHow = "cached Gradle (user wrapper cache)"
    }
}
if (-not $gradleCmd -and $env:GRADLE_HOME) {
    $ghGradle = Join-Path $env:GRADLE_HOME 'bin\gradle.bat'
    if (Test-Path -LiteralPath $ghGradle) {
        $gradleCmd = $ghGradle
        $gradleHow = "env GRADLE_HOME"
    }
}
if (-not $gradleCmd) {
    $gw = Join-Path $workdir 'gradlew.bat'
    if (Test-Path -LiteralPath $gw) {
        $gradleCmd = $gw
        $gradleHow = "project gradlew.bat (wrapper)"
    }
}
if (-not $gradleCmd) {
    $sysGradle = Get-Command gradle -ErrorAction SilentlyContinue
    if ($sysGradle) {
        $gradleCmd = "gradle"
        $gradleHow = "system gradle on PATH"
    }
}

if (-not $gradleCmd) {
    Write-Host "[ERROR] No Gradle runner found."
    Write-Host "  Tried: (1) cached Gradle (2) GRADLE_HOME (3) gradlew.bat (4) system gradle"
    Read-Host 'Press Enter to exit'
    exit 1
}

Write-Host ("[ OK ] Gradle runner: " + $gradleHow)
Write-Host ("       > " + $gradleCmd)

# Step 3: Check JDK
$java = Get-Command java -ErrorAction SilentlyContinue
if (-not $java) {
    Write-Host "[ERROR] java.exe not in PATH. Install JDK 21 or set JAVA_HOME."
    Read-Host 'Press Enter to exit'
    exit 1
}
$jver = (& cmd /c "java -version 2>&1" | Select-String "version" | Select-Object -First 1).ToString()
Write-Host ("[ OK ] Java: " + $jver + "  (required: JDK 21+)")

# Step 4: Run Gradle
Write-Host ""
Write-Host "================================================================"
if ($doClean) {
    Write-Host "[INFO] Running gradle clean ..."
    & $gradleCmd clean
    if ($LASTEXITCODE -ne 0) { Write-Host "[FAIL] clean failed"; Read-Host 'Press Enter to exit'; exit 1 }
}
Write-Host ("[INFO] Running gradle " + $task + " ...")
Write-Host "================================================================"
& $gradleCmd $task
if ($LASTEXITCODE -ne 0) {
    Write-Host ""
    Write-Host "================================================================"
    Write-Host " [FAIL] BUILD FAILED - scroll up for Gradle errors."
    Write-Host "================================================================"
    Read-Host 'Press Enter to exit'
    exit 1
}

# Step 5: Success report + rename to fixed version-less artifact name.
# Prefix comes from Gradle archivesName; here we only strip the version suffix.
Write-Host ""
Write-Host "================================================================"
Write-Host " [ OK ] BUILD SUCCESSFUL"
Write-Host "================================================================"
Write-Host ""
$libsDir = Join-Path $workdir 'build\libs'
Write-Host (" Output folder: " + $libsDir)
Write-Host ""
if (Test-Path -LiteralPath $libsDir) {
    Write-Host " Files:"
    Get-ChildItem -LiteralPath $libsDir -File | ForEach-Object {
        Write-Host ("  - {0}  [{1} bytes]" -f $_.Name, $_.Length)
    }
    Write-Host ""
    # Deliberately NOT using Get-ChildItem -Filter/-like: PowerShell 5.1 -Filter uses
    # FindFirstFile wildcards and -like treats '[' ']' as char-class syntax. List the
    # whole dir with -LiteralPath -File and match names with StartsWith + regex instead.
    $mainJars = @(Get-ChildItem -LiteralPath $libsDir -File |
        Where-Object {
            $_.Name.StartsWith($prefix, [System.StringComparison]::Ordinal) -and
            $_.Name.Substring($prefix.Length) -match $nameRegex -and
            $_.Name -notmatch '-sources' -and $_.Name -notmatch '-dev' })
    if ($mainJars.Count -gt 0) {
        $best = $mainJars | Select-Object -First 1
        $targetPath = Join-Path $libsDir $fixedName
        try {
            if ($best.FullName -ne $targetPath) {
                if (Test-Path -LiteralPath $targetPath) {
                    Remove-Item -LiteralPath $targetPath -Force -ErrorAction Stop
                }
                [System.IO.File]::Move($best.FullName, $targetPath)
            }
            Write-Host ""
            Write-Host " Main artifact [drop into your /mods/ folder]:"
            Write-Host ("  " + $targetPath)
            Write-Host ""
            Write-Host "  (fixed name, overwrites previous build; no version number)"
        } catch {
            Write-Host (" [WARN] Rename to fixed artifact name failed: " + $_.Exception.Message)
            Write-Host " Main artifact [drop into your /mods/ folder]:"
            Write-Host "  $($best.FullName)"
        }
    } else {
        Write-Host (" [WARN] " + $prefix + "CNPC-Gecko-Addon_WuYin-<version>.jar not detected under build\libs\")
    }
}
Write-Host ""
Write-Host " Usage:"
Write-Host ("  " + $buildBat + "              incremental build (default)")
Write-Host ("  " + $buildBat + " clean        delete build directory")
Write-Host ("  " + $buildBat + " rebuild      clean + full build (before release)")
Write-Host ("  " + $buildBat + " compileJava  compile Java only (fast syntax check)")
Write-Host ""
Read-Host 'Press Enter to close'
