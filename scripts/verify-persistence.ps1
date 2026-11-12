# Compare all domain rows across a restart of PostgreSQL and the application.
$ErrorActionPreference = 'Stop'
Push-Location (Split-Path $PSScriptRoot -Parent)
try {
    $query = "SELECT md5(string_agg(row_data, '' ORDER BY row_data)) FROM (SELECT 'users:' || row_to_json(u)::text AS row_data FROM app_users u UNION ALL SELECT 'tables:' || row_to_json(t)::text FROM tables t UNION ALL SELECT 'lists:' || row_to_json(l)::text FROM task_lists l UNION ALL SELECT 'tasks:' || row_to_json(t)::text FROM tasks t UNION ALL SELECT 'members:' || row_to_json(m)::text FROM memberships m UNION ALL SELECT 'invites:' || row_to_json(i)::text FROM invitations i) rows;"
    $before = docker compose exec -T db psql -U tabllo -d tabllo -Atc $query
    if ($LASTEXITCODE -ne 0) { throw 'Could not capture persisted state.' }
    docker compose stop backend
    if ($LASTEXITCODE -ne 0) { throw 'Could not stop backend.' }
    docker compose restart db
    if ($LASTEXITCODE -ne 0) { throw 'Could not restart PostgreSQL.' }
    docker compose up -d --wait
    if ($LASTEXITCODE -ne 0) { throw 'Application did not become ready after restart.' }
    $after = docker compose exec -T db psql -U tabllo -d tabllo -Atc $query
    if ($LASTEXITCODE -ne 0 -or $before.Trim() -ne $after.Trim()) { throw 'Persisted data changed across restart.' }
    Write-Host "PASS: all domain rows survived restart ($($after.Trim()))."
} finally { Pop-Location }
