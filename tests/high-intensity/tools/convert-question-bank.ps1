param(
    [string]$InputPath = "D:\app\aicode\project\Linear Algebra\线性代数A(题库导出).xls",
    [string]$OutputPath = "D:\app\aicode\project\Linear Algebra\线性代数A_网站导入版.xlsx",
    [string]$ReportPath = "D:\app\aicode\project\Linear Algebra\线性代数A_转换报告.xlsx"
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

$ImportHeaders = @(
    "question_type",
    "chapter_code",
    "stem",
    "answer",
    "difficulty_level",
    "difficulty_theta",
    "difficulty_weight",
    "option_a",
    "option_b",
    "option_c",
    "option_d",
    "answer_type",
    "tolerance",
    "answer_alt"
)

$RequiredSourceHeaders = @("目录", "题目类型", "大题题干", "小题题干", "正确答案", "难易度", "知识点", "选项A", "选项B", "选项C", "选项D")
$OptionLetters = [char[]]([char]'A'..[char]'Z') | ForEach-Object { [string]$_ }

function Get-CellText {
    param($Values, [int]$Row, [int]$Col)
    if ($null -eq $Values[$Row, $Col]) {
        return ""
    }
    return ([string]$Values[$Row, $Col]).Trim()
}

function Decode-Text {
    param([string]$Text)
    if ([string]::IsNullOrWhiteSpace($Text)) {
        return ""
    }
    $decoded = [System.Net.WebUtility]::HtmlDecode($Text)
    return ($decoded -replace "\u00a0", " ").Trim()
}

function Normalize-Html {
    param([string]$Html)
    $value = Decode-Text $Html
    $value = $value -replace "(?is)<script[\s\S]*?</script>", ""
    $value = $value -replace "(?is)<style[\s\S]*?</style>", ""
    $value = $value -replace "(?i)\s+on[a-z]+\s*=\s*(""[^""]*""|'[^']*'|[^\s>]+)", ""
    $value = $value -replace "(?i)javascript\s*:", ""
    $value = $value -replace "(?i)#pskt#[^""'\s<>]*", ""
    $value = $value -replace "(?i)(src\s*=\s*[""'])/ananas/latex/", '${1}https://mooc1.chaoxing.com/ananas/latex/'
    $value = $value -replace "(?is)<img\b[^>]*src\s*=\s*[""']/js/editor\d+/themes/default/images/spacer\.gif[""'][^>]*>", ""
    $value = $value -replace "(?is)<img\b[^>]*src\s*=\s*[""']/js/editor\d+/dialogs/attachment_new/fileTypeImages/[^""']+[""'][^>]*>", ""
    return $value.Trim()
}

function Convert-ToPlainText {
    param([string]$Html)
    $value = Decode-Text $Html
    $value = $value -replace "(?is)<script[\s\S]*?</script>", ""
    $value = $value -replace "(?is)<style[\s\S]*?</style>", ""
    $value = $value -replace "(?i)<br\s*/?>", " "
    $value = $value -replace "(?i)</p\s*>", " "
    $value = $value -replace "<[^>]*>", ""
    $value = Decode-Text $value
    return (($value -replace "\s+", " ").Trim())
}

function Test-EmptyMathInline {
    param([string]$Html)
    if ([string]::IsNullOrWhiteSpace($Html)) {
        return $false
    }
    return $Html -match "(?is)<span\b(?=[^>]*\bmath-inline\b)[^>]*>(?:\s|&nbsp;|&#160;|\u00a0)*</span>"
}

function Decode-UrlValue {
    param([string]$Value)
    if ([string]::IsNullOrWhiteSpace($Value)) {
        return ""
    }
    $htmlDecoded = Decode-Text $Value
    for ($i = 0; $i -lt 3; $i++) {
        try {
            $next = [System.Uri]::UnescapeDataString($htmlDecoded)
            if ($next -eq $htmlDecoded) {
                break
            }
            $htmlDecoded = $next
        } catch {
            break
        }
    }
    return $htmlDecoded.Trim()
}

function Normalize-LatexAnswer {
    param([string]$Text)
    if ([string]::IsNullOrWhiteSpace($Text)) {
        return ""
    }
    $value = Decode-Text $Text
    $value = $value.Trim()
    $value = $value -replace '^\$|\$$', ""
    $value = $value -replace "\\left", ""
    $value = $value -replace "\\right", ""
    $value = $value -replace "\\,", ""
    $value = $value -replace "\\!", ""
    $value = $value -replace "\\;", ";"
    $value = $value -replace "\\quad", " "
    $value = $value -replace "\\lambda", "λ"
    $value = $value -replace "\\alpha", "α"
    $value = $value -replace "\\beta", "β"
    $value = $value -replace "\\gamma", "γ"
    $value = $value -replace "\\neq", "≠"
    $value = $value -replace "\\ne", "≠"
    $value = $value -replace "\\times", "×"
    $value = $value -replace "\\cdot", "·"
    $value = $value -replace "\\pm", "±"
    $value = $value -replace "\\begin\{[a-zA-Z*]+\}", ""
    $value = $value -replace "\\end\{[a-zA-Z*]+\}", ""
    while ($value -match "\\frac\{([^{}]+)\}\{([^{}]+)\}") {
        $value = $value -replace "\\frac\{([^{}]+)\}\{([^{}]+)\}", '$1/$2'
    }
    $value = $value -replace "\\\\", ";"
    $value = $value -replace "\s*&\s*", ","
    $value = $value -replace "\\[a-zA-Z]+", ""
    $value = $value -replace "\{", ""
    $value = $value -replace "\}", ""
    $value = $value -replace "\s+", " "
    return $value.Trim(" `t`r`n;；,，")
}

function Get-FormulaCandidates {
    param([string]$Html)
    $items = New-Object System.Collections.Generic.List[string]
    if ([string]::IsNullOrWhiteSpace($Html)) {
        return $items
    }
    $matches = [regex]::Matches($Html, "(?i)\bdata\s*=\s*[""']([^""']+)[""']")
    foreach ($match in $matches) {
        $decoded = Decode-UrlValue $match.Groups[1].Value
        if ([string]::IsNullOrWhiteSpace($decoded)) {
            continue
        }
        try {
            $json = $decoded | ConvertFrom-Json
            if ($json -is [string]) {
                $items.Add((Normalize-LatexAnswer $json))
            } elseif ($json.PSObject.Properties.Name -contains "formula") {
                $items.Add((Normalize-LatexAnswer ([string]$json.formula)))
            }
        } catch {
            $items.Add((Normalize-LatexAnswer $decoded))
        }
    }
    return $items
}

function Split-AnswerCandidates {
    param([string]$AnswerHtml)
    $candidates = New-Object System.Collections.Generic.List[string]
    foreach ($candidate in (Get-FormulaCandidates $AnswerHtml)) {
        if (-not [string]::IsNullOrWhiteSpace($candidate)) {
            $candidates.Add($candidate)
        }
    }
    $plain = Convert-ToPlainText $AnswerHtml
    if (-not [string]::IsNullOrWhiteSpace($plain)) {
        $candidates.Add($plain)
    }

    $final = New-Object System.Collections.Generic.List[string]
    $seen = @{}
    foreach ($candidate in $candidates) {
        $parts = $candidate -split "[;；`n`r]+"
        foreach ($part in $parts) {
            $value = (Decode-Text $part)
            $value = $value -replace "^(答案|参考答案)\s*[:：]", ""
            $value = $value.Trim(" `t`r`n;；,，")
            if ([string]::IsNullOrWhiteSpace($value)) {
                continue
            }
            $key = $value.ToLowerInvariant()
            if (-not $seen.ContainsKey($key)) {
                $seen[$key] = $true
                $final.Add($value)
            }
        }
    }
    return $final
}

function Get-ChapterCode {
    param([string]$Directory, [string]$KnowledgePoint, [string]$Stem)
    $text = "$Directory $KnowledgePoint $(Convert-ToPlainText $Stem)"
    if ($text -match "特征值|特征向量|相似|对角化") { return "EIG" }
    if ($text -match "二次型|标准形|正定|负定|合同") { return "QUAD" }
    if ($text -match "线性方程组|齐次|非齐次|基础解系|通解|解的结构") { return "LES" }
    if ($text -match "向量空间|线性空间|基|坐标|维数|子空间|向量组|线性相关|线性无关|秩") { return "VEC" }
    if ($text -match "行列式|余子式|代数余子式|逆序|排列|克拉默") { return "DET" }
    if ($text -match "矩阵|逆矩阵|初等变换|初等矩阵|转置|伴随|方阵") { return "MAT" }
    return ""
}

function Get-AnswerType {
    param([string[]]$Answers)
    $primary = if ($Answers.Count -gt 0) { $Answers[0] } else { "" }
    if ($primary -match "^-?\d+(\.\d+)?$") { return "NUMBER" }
    if ($primary -match "[\[\(（].*[,，;；].*[\]\)）]") { return "MATRIX" }
    if ($primary -match "[,，;；]") { return "VECTOR" }
    return "EXACT"
}

function Get-DifficultyLevel {
    param(
        [string]$ChineseDifficulty,
        [string]$QuestionType,
        [string]$Stem,
        [string]$KnowledgePoint,
        [string[]]$Answers,
        [string]$AnswerType
    )
    $score = switch ($ChineseDifficulty) {
        "易" { 1.35 }
        "中" { 3.05 }
        "难" { 4.55 }
        default { 3.0 }
    }
    $plainStem = Convert-ToPlainText $Stem
    if ($QuestionType -eq "BLANK") { $score += 0.20 }
    if ($Stem -match "<img|http|ans-formula|latex") { $score += 0.18 }
    if ($plainStem.Length -gt 180) { $score += 0.25 }
    elseif ($plainStem.Length -gt 90) { $score += 0.12 }
    if ($KnowledgePoint -match "[;；]") { $score += 0.18 }
    if ($AnswerType -eq "MATRIX") { $score += 0.45 }
    elseif ($AnswerType -eq "VECTOR") { $score += 0.30 }
    elseif ($AnswerType -eq "EXACT" -and $Answers.Count -gt 0 -and $Answers[0] -match "\\|[_^{}]|λ|α|β|γ|≠") { $score += 0.25 }
    if ($Answers.Count -gt 1) { $score += 0.10 }
    $level = [int][Math]::Round($score, 0, [MidpointRounding]::AwayFromZero)
    return [Math]::Max(1, [Math]::Min(5, $level))
}

function Get-DifficultyTheta {
    param([int]$Level, [int]$SourceRow)
    $base = switch ($Level) {
        1 { -1.6 }
        2 { -0.8 }
        3 { 0.0 }
        4 { 0.8 }
        default { 1.6 }
    }
    $jitter = (($SourceRow % 11) - 5) * 0.015
    return "{0:N3}" -f ($base + $jitter)
}

function Get-DifficultyWeight {
    param([int]$Level)
    switch ($Level) {
        1 { return "0.800" }
        2 { return "0.950" }
        3 { return "1.100" }
        4 { return "1.250" }
        default { return "1.400" }
    }
}

function Add-Skip {
    param(
        [System.Collections.Generic.List[object]]$Skipped,
        [int]$RowNo,
        [string]$QuestionType,
        [string]$Reason,
        [string]$Detail
    )
    $Skipped.Add([ordered]@{
        row_no = $RowNo
        question_type = $QuestionType
        reason = $Reason
        detail = $Detail
    })
}

function Write-SheetRows {
    param($Sheet, [object[]]$Rows)
    $rowIndex = 1
    foreach ($row in $Rows) {
        $colIndex = 1
        foreach ($value in $row) {
            $cell = $Sheet.Cells.Item($rowIndex, $colIndex)
            $cell.NumberFormat = "@"
            $cell.Value2 = [string]$value
            $colIndex++
        }
        $rowIndex++
    }
    $Sheet.UsedRange.Columns.AutoFit() | Out-Null
    $Sheet.UsedRange.Rows.AutoFit() | Out-Null
    $Sheet.Rows.Item(1).Font.Bold = $true
    $Sheet.Application.ActiveWindow.SplitRow = 1
    $Sheet.Application.ActiveWindow.FreezePanes = $true
}

$excel = $null
try {
    if (-not (Test-Path -LiteralPath $InputPath)) {
        throw "源文件不存在: $InputPath"
    }

    $excel = New-Object -ComObject Excel.Application
    $excel.Visible = $false
    $excel.DisplayAlerts = $false

    $sourceWorkbook = $excel.Workbooks.Open($InputPath, 0, $true)
    $sourceSheet = $sourceWorkbook.Worksheets.Item(1)
    $usedRange = $sourceSheet.UsedRange
    $rowCount = $usedRange.Rows.Count
    $colCount = $usedRange.Columns.Count
    $values = $usedRange.Value2

    $headerIndex = @{}
    for ($col = 1; $col -le $colCount; $col++) {
        $header = Get-CellText $values 1 $col
        if (-not [string]::IsNullOrWhiteSpace($header)) {
            $headerIndex[$header] = $col
        }
    }
    foreach ($header in $RequiredSourceHeaders) {
        if (-not $headerIndex.ContainsKey($header)) {
            throw "源文件缺少表头: $header"
        }
    }

    $importRows = New-Object System.Collections.Generic.List[object]
    $importRows.Add($ImportHeaders)
    $skipped = New-Object System.Collections.Generic.List[object]
    $successDetails = New-Object System.Collections.Generic.List[object]
    $seenKeys = @{}

    for ($row = 2; $row -le $rowCount; $row++) {
        $sourceType = Get-CellText $values $row $headerIndex["题目类型"]
        if ($sourceType -ne "单选题" -and $sourceType -ne "填空题") {
            Add-Skip $skipped $row $sourceType "题型不支持" "仅转换单选题和填空题"
            continue
        }

        $stemParts = New-Object System.Collections.Generic.List[string]
        $bigStem = Normalize-Html (Get-CellText $values $row $headerIndex["大题题干"])
        $smallStem = Normalize-Html (Get-CellText $values $row $headerIndex["小题题干"])
        if (-not [string]::IsNullOrWhiteSpace($bigStem)) { $stemParts.Add($bigStem) }
        if (-not [string]::IsNullOrWhiteSpace($smallStem)) { $stemParts.Add($smallStem) }
        $stem = ($stemParts -join "<br>")
        if ([string]::IsNullOrWhiteSpace((Convert-ToPlainText $stem)) -and $stem -notmatch "<img|http") {
            Add-Skip $skipped $row $sourceType "题干为空" "大题题干和小题题干均不可用"
            continue
        }
        if (Test-EmptyMathInline $stem) {
            Add-Skip $skipped $row $sourceType "题干空公式" "题干包含空的 math-inline 公式节点，疑似源题内容缺失"
            continue
        }

        $directory = Get-CellText $values $row $headerIndex["目录"]
        $knowledgePoint = Get-CellText $values $row $headerIndex["知识点"]
        $chapterCode = Get-ChapterCode $directory $knowledgePoint $stem
        if ([string]::IsNullOrWhiteSpace($chapterCode)) {
            Add-Skip $skipped $row $sourceType "章节未知" "目录、知识点、题干无法映射到六个章节"
            continue
        }

        $questionType = if ($sourceType -eq "单选题") { "CHOICE" } else { "BLANK" }
        $answer = ""
        $answerAlt = ""
        $answerType = "EXACT"
        $tolerance = ""
        $optionValues = @("", "", "", "")

        if ($questionType -eq "CHOICE") {
            $badOption = $false
            $badOptionReason = ""
            $badOptionDetail = ""
            foreach ($letter in @("A", "B", "C", "D")) {
                $value = Normalize-Html (Get-CellText $values $row $headerIndex["选项$letter"])
                if ([string]::IsNullOrWhiteSpace((Convert-ToPlainText $value)) -and $value -notmatch "<img|http") {
                    $badOption = $true
                    $badOptionReason = "单选选项不完整"
                    $badOptionDetail = "A-D 必须全部非空"
                    break
                }
                if (Test-EmptyMathInline $value) {
                    $badOption = $true
                    $badOptionReason = "选项空公式"
                    $badOptionDetail = "选项$letter 包含空的 math-inline 公式节点，疑似源题内容缺失"
                    break
                }
                $optionValues[[int][char]$letter - [int][char]'A'] = $value
            }
            if ($badOption) {
                Add-Skip $skipped $row $sourceType $badOptionReason $badOptionDetail
                continue
            }
            $hasExtraOption = $false
            foreach ($letter in $OptionLetters[4..25]) {
                if ($headerIndex.ContainsKey("选项$letter")) {
                    $extra = Get-CellText $values $row $headerIndex["选项$letter"]
                    if (-not [string]::IsNullOrWhiteSpace($extra)) {
                        $hasExtraOption = $true
                        break
                    }
                }
            }
            if ($hasExtraOption) {
                Add-Skip $skipped $row $sourceType "单选选项超出A-D" "发现 E-Z 额外选项"
                continue
            }
            $answer = (Get-CellText $values $row $headerIndex["正确答案"]).ToUpperInvariant()
            if ($answer -notmatch "^[ABCD]$") {
                Add-Skip $skipped $row $sourceType "单选答案非法" "正确答案必须是单个 A/B/C/D"
                continue
            }
        } else {
            $blankAnswerHtml = Get-CellText $values $row $headerIndex["选项A"]
            if (Test-EmptyMathInline $blankAnswerHtml) {
                Add-Skip $skipped $row $sourceType "填空答案空公式" "选项A包含空的 math-inline 公式节点，疑似答案缺失"
                continue
            }
            $answers = @(Split-AnswerCandidates $blankAnswerHtml)
            if ($answers.Count -eq 0) {
                Add-Skip $skipped $row $sourceType "填空答案提取失败" "选项A剥离文本和公式 data 后仍为空"
                continue
            }
            $answer = $answers[0]
            if ($answers.Count -gt 1) {
                $answerAlt = (($answers | Select-Object -Skip 1) -join ";")
            }
            $answerType = Get-AnswerType ([string[]]$answers)
            if ($answerType -eq "NUMBER") {
                $tolerance = "0.001"
            }
        }

        $difficultyAnswers = New-Object System.Collections.Generic.List[string]
        $difficultyAnswers.Add($answer)
        if (-not [string]::IsNullOrWhiteSpace($answerAlt)) {
            foreach ($item in ($answerAlt -split ";")) {
                if (-not [string]::IsNullOrWhiteSpace($item)) {
                    $difficultyAnswers.Add($item)
                }
            }
        }

        $difficultyLevel = Get-DifficultyLevel `
            (Get-CellText $values $row $headerIndex["难易度"]) `
            $questionType `
            $stem `
            $knowledgePoint `
            ([string[]]$difficultyAnswers.ToArray()) `
            $answerType
        $difficultyTheta = Get-DifficultyTheta $difficultyLevel $row
        $difficultyWeight = Get-DifficultyWeight $difficultyLevel

        $dedupeKey = "$questionType|$chapterCode|$stem|$answer"
        if ($seenKeys.ContainsKey($dedupeKey)) {
            Add-Skip $skipped $row $sourceType "转换后重复" "与源表第 $($seenKeys[$dedupeKey]) 行题干和答案相同"
            continue
        }
        $seenKeys[$dedupeKey] = $row

        $importRows.Add(@(
            $questionType,
            $chapterCode,
            $stem,
            $answer,
            $difficultyLevel,
            $difficultyTheta,
            $difficultyWeight,
            $optionValues[0],
            $optionValues[1],
            $optionValues[2],
            $optionValues[3],
            $answerType,
            $tolerance,
            $answerAlt
        ))
        $successDetails.Add([ordered]@{
            row_no = $row
            question_type = $questionType
            chapter_code = $chapterCode
            difficulty_level = $difficultyLevel
            answer_type = $answerType
        })
    }

    $sourceWorkbook.Close($false)

    if (Test-Path -LiteralPath $OutputPath) {
        Remove-Item -LiteralPath $OutputPath -Force
    }
    if (Test-Path -LiteralPath $ReportPath) {
        Remove-Item -LiteralPath $ReportPath -Force
    }

    $outputWorkbook = $excel.Workbooks.Add()
    $outputSheet = $outputWorkbook.Worksheets.Item(1)
    $outputSheet.Name = "questions"
    Write-SheetRows $outputSheet ($importRows.ToArray())
    $outputWorkbook.SaveAs($OutputPath, 51)
    $outputWorkbook.Close($true)

    $reportWorkbook = $excel.Workbooks.Add()
    while ($reportWorkbook.Worksheets.Count -lt 4) {
        $reportWorkbook.Worksheets.Add() | Out-Null
    }
    $summarySheet = $reportWorkbook.Worksheets.Item(1)
    $summarySheet.Name = "Summary"
    $skipSheet = $reportWorkbook.Worksheets.Item(2)
    $skipSheet.Name = "Skipped"
    $distributionSheet = $reportWorkbook.Worksheets.Item(3)
    $distributionSheet.Name = "Distribution"
    $successSheet = $reportWorkbook.Worksheets.Item(4)
    $successSheet.Name = "SuccessRows"

    $summaryRows = New-Object System.Collections.Generic.List[object]
    $summaryRows.Add(@("指标", "数量"))
    $summaryRows.Add(@("源表总数据行", ($rowCount - 1)))
    $summaryRows.Add(@("转换成功题数", ($importRows.Count - 1)))
    $summaryRows.Add(@("跳过题数", $skipped.Count))
    $summaryRows.Add(@("输出导入文件", $OutputPath))
    $summaryRows.Add(@("转换报告", $ReportPath))
    Write-SheetRows $summarySheet ($summaryRows.ToArray())

    $skipRows = New-Object System.Collections.Generic.List[object]
    $skipRows.Add(@("row_no", "question_type", "reason", "detail"))
    foreach ($item in $skipped) {
        $skipRows.Add(@($item.row_no, $item.question_type, $item.reason, $item.detail))
    }
    Write-SheetRows $skipSheet ($skipRows.ToArray())

    $distributionRows = New-Object System.Collections.Generic.List[object]
    $distributionRows.Add(@("维度", "值", "数量"))
    foreach ($group in ($successDetails | Group-Object { $_["question_type"] })) {
        $distributionRows.Add(@("题型", $group.Name, $group.Count))
    }
    foreach ($group in ($successDetails | Group-Object { $_["chapter_code"] })) {
        $distributionRows.Add(@("章节", $group.Name, $group.Count))
    }
    foreach ($group in ($successDetails | Group-Object { $_["difficulty_level"] })) {
        $distributionRows.Add(@("难度", $group.Name, $group.Count))
    }
    foreach ($group in ($successDetails | Group-Object { $_["answer_type"] })) {
        $distributionRows.Add(@("答案类型", $group.Name, $group.Count))
    }
    foreach ($group in ($skipped | Group-Object { $_["reason"] })) {
        $distributionRows.Add(@("跳过原因", $group.Name, $group.Count))
    }
    Write-SheetRows $distributionSheet ($distributionRows.ToArray())

    $successRows = New-Object System.Collections.Generic.List[object]
    $successRows.Add(@("row_no", "question_type", "chapter_code", "difficulty_level", "answer_type"))
    foreach ($item in $successDetails) {
        $successRows.Add(@($item.row_no, $item.question_type, $item.chapter_code, $item.difficulty_level, $item.answer_type))
    }
    Write-SheetRows $successSheet ($successRows.ToArray())

    $reportWorkbook.SaveAs($ReportPath, 51)
    $reportWorkbook.Close($true)

    $excel.Quit()
    Write-Output "转换完成"
    Write-Output "import_file=$OutputPath"
    Write-Output "report_file=$ReportPath"
    Write-Output "success_count=$($importRows.Count - 1)"
    Write-Output "skipped_count=$($skipped.Count)"
} finally {
    if ($excel -ne $null) {
        try { $excel.Quit() } catch {}
    }
    [GC]::Collect()
    [GC]::WaitForPendingFinalizers()
}
