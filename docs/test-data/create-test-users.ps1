# Создаёт двух учебных пользователей через API регистрации.
# Пароль не хранится в репозитории: задайте переменную окружения QA_PASSWORD (не короче 6 символов).
#   $env:QA_PASSWORD = "<пароль>"; $env:BASE_URL = "http://localhost:8080"; .\create-test-users.ps1
$base = if ($env:BASE_URL) { $env:BASE_URL } else { "https://pawinder-server.onrender.com" }
if (-not $env:QA_PASSWORD) { Write-Error "Задайте переменную окружения QA_PASSWORD"; exit 1 }

foreach ($n in 1, 2) {
    $body = @{ nickname = "qa_user$n"; email = "qa$n@example.test"; password = $env:QA_PASSWORD } | ConvertTo-Json
    try {
        $r = Invoke-RestMethod -Method Post -Uri "$base/api/auth/register" `
             -ContentType "application/json; charset=utf-8" -Body ([System.Text.Encoding]::UTF8.GetBytes($body))
        Write-Host "qa_user$n создан: id_user=$($r.id_user)"
    } catch {
        $code = $_.Exception.Response.StatusCode.value__
        Write-Host "qa_user$n : HTTP $code (409 — пользователь уже существует, это нормально)"
    }
}
