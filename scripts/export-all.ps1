<#
Export entire project (TREE + FILE CONTENTS) into one AI-friendly text file.

Highlights
- PROJECT TREE prints the real filesystem (ASCII only; no Unicode box chars).
- No duplicate folder names (each directory is printed exactly once).
- CONTENT section includes files by extension, skips secret-ish names, enforces per-file size cap.
- UTF-8 (no BOM) + LF newline normalization for consistent AI ingestion.
- Optional chunking: split the final output into ~N MB parts.

Usage (run from project root):
  powershell -ExecutionPolicy Bypass -File .\scripts\export-all.ps1 `
    -Root . `
    -OutFile .\_export\all-code.txt `
    -MaxFileSizeMB 5 `
    -SplitAfterMB 0
#>

param(
  [string]$Root = ".",
  [string]$OutFile = "./_export/all-code.txt",

  # Include these extensions in the CONTENT section
  [string[]]$IncludeExt = @(
    ".java",".kt",".scala",
    ".fxml",".xml",".properties",".ini",".conf",
    ".json",".yml",".yaml",
    ".sql",".md",".txt",".csv",
    ".css",".scss",".less",".js",".ts",
    ".php",".html",".htm",".jsp",".jspx",".xhtml",
    ".py",".rb",".go",".rs",".c",".h",".cpp",".hpp",".cs",".swift",".m",".mm",
    ".gradle",".pom",".mf",".gitignore",".gitattributes",".editorconfig",
    ".classpath",".project"
  ),

  # Exclude these directories by exact NAME at any depth (for TREE and CONTENT)
  [string[]]$ExcludeDirs = @(
    ".git","target","bin","build","out",".idea",".vscode",".settings",
    "node_modules",".gradle",".mvn",".svn",".hg","__pycache__",".DS_Store"
  ),

  # Exclude these filenames/patterns from CONTENT (secrets/keys/lockfiles)
  [string[]]$ExcludeFilesByName = @(
    "package-lock.json","yarn.lock",
    ".env",".env.*",
    "*.keystore","*.jks","*.p12","*.pfx","*.pem","*.crt","*.cer","*.key",
    "id_rsa","id_rsa.pub","known_hosts",
    "secrets.*","*apikey*","*token*","*secret*"
  ),

  # Per-file size cap (MB) for CONTENT
  [int]$MaxFileSizeMB = 5,

  # Split final export into ~N MB parts (0 = single file)
  [int]$SplitAfterMB = 0
)

# ---------------- Paths & sets ----------------
$Root    = [System.IO.Path]::GetFullPath($Root)
if (-not [System.IO.Path]::IsPathRooted($OutFile)) {
  $OutFile = [System.IO.Path]::GetFullPath((Join-Path -Path (Get-Location) -ChildPath $OutFile))
}
$OutDir  = Split-Path -Parent $OutFile
if (-not (Test-Path $OutDir)) { New-Item -ItemType Directory -Force -Path $OutDir | Out-Null }
if (-not $Root.EndsWith([IO.Path]::DirectorySeparatorChar)) { $Root = $Root + [IO.Path]::DirectorySeparatorChar }

$includeSet    = New-Object System.Collections.Generic.HashSet[string] ([StringComparer]::OrdinalIgnoreCase)
foreach ($e in $IncludeExt) { [void]$includeSet.Add($e) }

$excludeDirSet = New-Object System.Collections.Generic.HashSet[string] ([StringComparer]::OrdinalIgnoreCase)
foreach ($d in $ExcludeDirs) { [void]$excludeDirSet.Add($d) }

function MatchesAny([string]$name, [string[]]$patterns) {
  foreach ($p in $patterns) { if ($name -like $p) { return $true } }
  return $false
}

# ---------------- Collect CONTENT files ----------------
$files = Get-ChildItem -Path $Root -Recurse -File -Force -ErrorAction SilentlyContinue | Where-Object {
  $rel   = $_.FullName.Substring($Root.Length)
  $parts = $rel -split '[\\/]'
  -not ($parts | Where-Object { $excludeDirSet.Contains($_) })
} | Where-Object {
  $includeSet.Contains($_.Extension.ToLower())
} | Where-Object {
  -not (MatchesAny $_.Name $ExcludeFilesByName)
} | Where-Object {
  ($_.Length / 1MB) -le $MaxFileSizeMB
} | Sort-Object FullName

$relFiles = @()
foreach ($f in $files) {
  $relFiles += ($f.FullName.Substring($Root.Length) -replace '\\','/')
}

# ---------------- Writer utils ----------------
function New-Writer($path){
  $enc = New-Object System.Text.UTF8Encoding($false) # UTF-8 no BOM
  return [System.IO.StreamWriter]::new($path,$false,$enc)
}
function Write-Header($w, $fileCount, $rootPath){
  $timestamp   = Get-Date -Format "yyyy-MM-dd HH:mm:ss K"
  $projectName = Split-Path ($rootPath.TrimEnd('\','/')) -Leaf
  $w.WriteLine("=== Combined Source Export ===")
  $w.WriteLine("Project: $projectName")
  $w.WriteLine("Root: $rootPath")
  $w.WriteLine("When: $timestamp")
  $w.WriteLine("Files (content section): $fileCount")
  $w.WriteLine("Note: UTF-8 (no BOM), newlines normalized to LF (\n).")
  $w.WriteLine(("="*80))
  $w.WriteLine()
}

# ---------------- PROJECT TREE (no duplicates) ----------------
function Write-ProjectTree([System.IO.StreamWriter]$w, [string]$rootPath, $excludeSet){
  $w.WriteLine("=== PROJECT TREE (actual filesystem; excluding only: " + ($excludeSet -join ", ") + ") ===")

  function ChildDirs([string]$dirFull, $exclude){
    $items = Get-ChildItem -LiteralPath $dirFull -Directory -Force -ErrorAction SilentlyContinue
    $out = @()
    foreach ($d in $items) {
      if (-not $exclude.Contains($d.Name)) { $out += $d }
    }
    return ($out | Sort-Object Name)
  }
  function ChildFiles([string]$dirFull){
    return (Get-ChildItem -LiteralPath $dirFull -File -Force -ErrorAction SilentlyContinue | Sort-Object Name)
  }

  function PrintTree([System.IO.StreamWriter]$w, [string]$dirFull, [string]$prefix, [bool]$isRoot, $exclude){
    $name = if ($isRoot) { Split-Path ($dirFull.TrimEnd('\','/')) -Leaf } else { Split-Path $dirFull -Leaf }
    if ($isRoot) {
      $w.WriteLine($name)  # print root once
    }

    $dirs  = ChildDirs  $dirFull $exclude
    $files = ChildFiles $dirFull

    $count = $dirs.Count + $files.Count
    for ($i=0; $i -lt $count; $i++) {
      $isLast = ($i -eq $count - 1)

      $branch = "+-- "
      if ($isLast) { $branch = "\-- " }

      $nextPrefix = "$prefix|   "
      if ($isLast) { $nextPrefix = "$prefix    " }

      if ($i -lt $dirs.Count) {
        $d = $dirs[$i]
        # Print the directory name exactly once here…
        $w.WriteLine("$prefix$branch$($d.Name)")
        # …then recurse WITHOUT re-printing its own name.
        PrintTree $w $d.FullName $nextPrefix $false $exclude
      } else {
        $f = $files[$i - $dirs.Count]
        $w.WriteLine("$prefix$branch$($f.Name)")
      }
    }
  }

  PrintTree $w $rootPath "" $true $excludeSet
  $w.WriteLine()
  $w.WriteLine("=== SOURCE FILES (filtered by extension/size/secret patterns) ===")
  $w.WriteLine()
}

# ---------------- Chunk handling ----------------
[int64]$bytesWritten = 0
$chunkIndex = 1
[int64]$bytesLimit = 0
if ($SplitAfterMB -gt 0) { $bytesLimit = [int64]$SplitAfterMB * 1024 * 1024 }

function Open-Chunk {
  param([int]$idx, [string[]]$relFiles, [string]$root)
  $p = $OutFile
  if ($bytesLimit -gt 0) { $p = "$OutFile.part$idx" }
  $w = New-Writer $p
  Write-Header $w $relFiles.Count $root
  Write-ProjectTree $w $root $excludeDirSet
  return @{ writer = $w; path = $p }
}

$state = Open-Chunk -idx $chunkIndex -relFiles $relFiles -root $Root
$w = $state.writer

# ---------------- Write CONTENT ----------------
try {
  foreach ($f in $files) {
    $rel = $f.FullName.Substring($Root.Length) -replace '\\','/'
    $blockHeader = "`n" + ("#"*80) + "`n# FILE: $rel`n" + ("#"*80) + "`n"

    # Read file text safely as UTF-8 (no BOM); fallback if invalid
    $text = ""
    try {
      $bytes = [IO.File]::ReadAllBytes($f.FullName)
      $utf8  = New-Object System.Text.UTF8Encoding($false,$true) # throwOnInvalidBytes
      $text  = $utf8.GetString($bytes)
    } catch {
      try { $text = [IO.File]::ReadAllText($f.FullName) } catch { $text = "// [Skipped: could not read text safely]" }
    }
    # Normalize newlines to LF
    $text = $text -replace "`r`n","`n" -replace "`r","`n"

    $block = $blockHeader + $text + "`n"

    if ($bytesLimit -gt 0) {
      $sizeBytes = [System.Text.Encoding]::UTF8.GetByteCount($block)
      $wouldBe   = $bytesWritten + $sizeBytes
      if ($wouldBe -gt $bytesLimit) {
        $w.Flush(); $w.Dispose()
        $chunkIndex++
        $bytesWritten = 0
        $state = Open-Chunk -idx $chunkIndex -relFiles $relFiles -root $Root
        $w = $state.writer
      }
    }

    $w.Write($block)
    $bytesWritten += [System.Text.Encoding]::UTF8.GetByteCount($block)
  }

  $w.WriteLine()
  $w.WriteLine(("="*80))
  $w.WriteLine("Export complete.")
}
finally {
  if ($w) { $w.Flush(); $w.Dispose() }
}

# Final message
$msg = "Wrote $($state.path)"
if ($bytesLimit -gt 0) { $msg = "$msg (+ parts)" }
Write-Host $msg
