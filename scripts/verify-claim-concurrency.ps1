<#
.SYNOPSIS
    验证「同一招领帖并发申请只成功一次」（T06）。

.DESCRIPTION
    前提：本机已用 demo 模式启动后端（默认 http://127.0.0.1:8080），脚本会自行注册
    两个虚构账号、发布一条招领帖，然后同时发起两次 APPLY，预期恰好一次 200、一次 409。
    结束后可直接把输出贴进 09-测试与验收 的证据表。

.EXAMPLE
    pwsh -File scripts/verify-claim-concurrency.ps1
    pwsh -File scripts/verify-claim-concurrency.ps1 -Api http://127.0.0.1:8090/api
#>
param(
    [string]$Api = 'http://127.0.0.1:8080/api'
)

$ErrorActionPreference = 'Stop'
if ($PSVersionTable.PSVersion.Major -lt 7) {
    throw '需要 PowerShell 7（Start-ThreadJob / -SkipHttpErrorCheck）。请在 pwsh 中运行。'
}

function New-Account([string]$prefix) {
    $name = $prefix + '_' + [guid]::NewGuid().ToString('N').Substring(0, 8)
    $body = @{ username = $name; password = 'test-only-12345' } | ConvertTo-Json
    Invoke-RestMethod -Method Post -Uri "$Api/auth/register" -ContentType 'application/json' -Body $body | Out-Null
    $login = Invoke-RestMethod -Method Post -Uri "$Api/auth/login" -ContentType 'application/json' -Body $body
    return $login.token
}

Write-Host "== 1. 准备账号与招领帖 ==" -ForegroundColor Cyan
$owner = New-Account 'owner'
$seekers = @((New-Account 'seeker'), (New-Account 'seeker'))

$itemBody = @{
    kind = 'FOUND'; title = '并发测试耳机盒'; categoryId = 1; locationId = 1
    color = '白色'; description = '并发验证用虚构物品'; eventDate = (Get-Date).ToString('yyyy-MM-dd')
} | ConvertTo-Json
$item = Invoke-RestMethod -Method Post -Uri "$Api/items" -Headers @{ Authorization = "Bearer $owner" } `
    -ContentType 'application/json' -Body $itemBody
Write-Host "已发布物品 #$($item.id)"

Write-Host "== 2. 两个申请人同时提交 ==" -ForegroundColor Cyan
$jobs = foreach ($token in $seekers) {
    Start-ThreadJob -ArgumentList $Api, $token, $item.id -ScriptBlock {
        param($api, $token, $itemId)
        $body = '{"action":"APPLY","proof":"海星"}'
        try {
            $r = Invoke-WebRequest -Method Post -Uri "$api/items/$itemId/claim" `
                -Headers @{ Authorization = "Bearer $token" } -ContentType 'application/json' `
                -Body $body -SkipHttpErrorCheck
            [pscustomobject]@{ status = [int]$r.StatusCode; body = $r.Content }
        } catch {
            [pscustomobject]@{ status = 0; body = $_.Exception.Message }
        }
    }
}
$results = $jobs | Wait-Job | Receive-Job
$jobs | Remove-Job
$results | Format-Table -AutoSize

$ok = ($results | Where-Object status -eq 200).Count
$conflict = ($results | Where-Object status -eq 409).Count
Write-Host "== 3. 结论 ==" -ForegroundColor Cyan
Write-Host "成功 $ok 次，冲突 $conflict 次"
if ($ok -eq 1 -and $conflict -eq 1) {
    Write-Host 'PASS：并发下只有一次申请成功' -ForegroundColor Green
} else {
    Write-Host 'FAIL：请检查服务是否单实例、事务是否生效' -ForegroundColor Red
    exit 1
}

$claim = Invoke-RestMethod -Uri "$Api/items/$($item.id)/claim" -Headers @{ Authorization = "Bearer $owner" }
Write-Host "活动申请：claimId=$($claim.id) 状态=$($claim.status)"
Write-Host '数据库侧请再执行：'
Write-Host "  SELECT COUNT(*) FROM claim WHERE item_id=$($item.id) AND status IN ('PENDING','APPROVED');  -- 期望 1"
exit 0