param(
  [int]$Rows = 1000,
  [string]$Output = "tests/high-intensity/fixtures/questions-$Rows.xlsx"
)

Add-Type -AssemblyName System.IO.Compression.FileSystem
$ErrorActionPreference = "Stop"

$fullOutput = [System.IO.Path]::GetFullPath($Output)
$parent = Split-Path -Parent $fullOutput
if (-not (Test-Path $parent)) {
  New-Item -ItemType Directory -Path $parent | Out-Null
}
if (Test-Path $fullOutput) {
  Remove-Item -LiteralPath $fullOutput -Force
}

$tmp = Join-Path ([System.IO.Path]::GetTempPath()) ("linear-algebra-xlsx-" + [guid]::NewGuid())
New-Item -ItemType Directory -Path $tmp | Out-Null
New-Item -ItemType Directory -Path (Join-Path $tmp "_rels") | Out-Null
New-Item -ItemType Directory -Path (Join-Path $tmp "xl\_rels") | Out-Null
New-Item -ItemType Directory -Path (Join-Path $tmp "xl\worksheets") | Out-Null
New-Item -ItemType Directory -Path (Join-Path $tmp "docProps") | Out-Null

function Write-Utf8($path, $value) {
  [System.IO.File]::WriteAllText($path, $value, [System.Text.UTF8Encoding]::new($false))
}

Write-Utf8 (Join-Path $tmp "[Content_Types].xml") '<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/><Override PartName="/docProps/core.xml" ContentType="application/vnd.openxmlformats-package.core-properties+xml"/><Override PartName="/docProps/app.xml" ContentType="application/vnd.openxmlformats-officedocument.extended-properties+xml"/></Types>'
Write-Utf8 (Join-Path $tmp "_rels\.rels") '<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>'
Write-Utf8 (Join-Path $tmp "xl\workbook.xml") '<?xml version="1.0" encoding="UTF-8" standalone="yes"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="Questions" sheetId="1" r:id="rId1"/></sheets></workbook>'
Write-Utf8 (Join-Path $tmp "xl\_rels\workbook.xml.rels") '<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/></Relationships>'
Write-Utf8 (Join-Path $tmp "docProps\core.xml") '<?xml version="1.0" encoding="UTF-8" standalone="yes"?><cp:coreProperties xmlns:cp="http://schemas.openxmlformats.org/package/2006/metadata/core-properties" xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:title>linear algebra import fixture</dc:title></cp:coreProperties>'
Write-Utf8 (Join-Path $tmp "docProps\app.xml") '<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Properties xmlns="http://schemas.openxmlformats.org/officeDocument/2006/extended-properties"><Application>Codex QA</Application></Properties>'

$headers = @("question_type", "chapter_code", "stem", "answer", "difficulty_level", "difficulty_theta", "difficulty_weight", "option_a", "option_b", "option_c", "option_d", "answer_type", "tolerance", "answer_alt")
$chapters = @("DET", "MAT", "LES", "VEC", "EIG", "QUAD")
$xmlRows = New-Object System.Collections.Generic.List[string]

function CellXml($col, $row, $value) {
  $escaped = [System.Security.SecurityElement]::Escape([string]$value)
  return "<c r=""$col$row"" t=""inlineStr""><is><t>$escaped</t></is></c>"
}

for ($rowIndex = 1; $rowIndex -le ($Rows + 1); $rowIndex++) {
  $values = if ($rowIndex -eq 1) {
    $headers
  } else {
    $i = $rowIndex - 1
    $chapter = $chapters[$i % $chapters.Count]
    $level = (($i - 1) % 5) + 1
    if ($i % 2 -eq 0) {
      @("CHOICE", $chapter, "IMPORT-PERF-$i 选择题", "A", $level, "-0.500", "1.000", "正确答案", "干扰项一", "干扰项二", "干扰项三", "", "", "")
    } else {
      @("BLANK", $chapter, "IMPORT-PERF-$i 填空题", "1", $level, "0.100", "1.000", "", "", "", "", "NUMBER", "0.001", "1.0")
    }
  }
  $cells = New-Object System.Collections.Generic.List[string]
  for ($colIndex = 0; $colIndex -lt $values.Count; $colIndex++) {
    $colName = [char]([int][char]"A" + $colIndex)
    $cells.Add((CellXml $colName $rowIndex $values[$colIndex])) | Out-Null
  }
  $xmlRows.Add("<row r=""$rowIndex"">$($cells -join '')</row>") | Out-Null
}

Write-Utf8 (Join-Path $tmp "xl\worksheets\sheet1.xml") ('<?xml version="1.0" encoding="UTF-8" standalone="yes"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>' + ($xmlRows -join '') + '</sheetData></worksheet>')
[System.IO.Compression.ZipFile]::CreateFromDirectory($tmp, $fullOutput)
Remove-Item -LiteralPath $tmp -Recurse -Force
Write-Output $fullOutput
