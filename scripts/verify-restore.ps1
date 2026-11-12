# Creates and drops only its own temporary database; the application database is untouched.
$ErrorActionPreference = 'Stop'
Push-Location (Split-Path $PSScriptRoot -Parent)
$restoreDatabase = 'tabllo_restore_' + [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()
$created = $false
try {
    docker compose exec -T db createdb -U tabllo $restoreDatabase
    if ($LASTEXITCODE -ne 0) { throw 'Could not create restore database.' }
    $created = $true
    docker compose cp backend/src/main/resources/db/migration/V1__schema.sql db:/tmp/tabllo-schema.sql
    if ($LASTEXITCODE -ne 0) { throw 'Could not copy schema.' }
    docker compose cp backend/src/main/resources/db/migration/V2__demo.sql db:/tmp/tabllo-demo.sql
    if ($LASTEXITCODE -ne 0) { throw 'Could not copy demo data.' }
    docker compose exec -T db psql -U tabllo -d $restoreDatabase -v ON_ERROR_STOP=1 -f /tmp/tabllo-schema.sql -f /tmp/tabllo-demo.sql
    if ($LASTEXITCODE -ne 0) { throw 'SQL restore failed.' }
    $counts = docker compose exec -T db psql -U tabllo -d $restoreDatabase -Atc 'SELECT (SELECT count(*) FROM app_users), (SELECT count(*) FROM tables), (SELECT count(*) FROM task_lists), (SELECT count(*) FROM tasks), (SELECT count(*) FROM memberships), (SELECT count(*) FROM invitations);'
    if ($LASTEXITCODE -ne 0 -or $counts.Trim() -ne '6|2|6|7|4|1') { throw "Unexpected restored data: $counts" }
    Write-Host 'PASS: SQL restore contains 6 users, 2 tables, 6 lists, 7 tasks, 4 memberships and 1 invitation.'
} finally {
    if ($created -and $restoreDatabase -match '^tabllo_restore_[0-9]+$') {
        docker compose exec -T db dropdb -U tabllo $restoreDatabase
    }
    Pop-Location
}
