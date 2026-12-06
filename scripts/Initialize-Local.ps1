param(
    [string]$AdminUsername = '',
    [string]$AdminEmail = ''
)
$ErrorActionPreference = 'Stop'
$cmsProject = [System.IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$cmsEnvPath = Join-Path $cmsProject '.env'
if (Test-Path -LiteralPath $cmsEnvPath) {
    throw '.env already exists. Keep it or move it yourself before generating another configuration.'
}
$cmsCustomAdmin = -not [string]::IsNullOrWhiteSpace($AdminUsername) -or -not [string]::IsNullOrWhiteSpace($AdminEmail)
if ($cmsCustomAdmin -and ($AdminUsername -notmatch '^[A-Za-z0-9_.-]{3,50}$' -or $AdminEmail -notmatch '^[A-Za-z0-9._+-]+@[A-Za-z0-9.-]+$')) {
    throw 'Supply a valid administrator username and email.'
}
function New-CmsRandomValue {
    $cmsBytes = New-Object byte[] 32
    $cmsRng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $cmsRng.GetBytes($cmsBytes) } finally { $cmsRng.Dispose() }
    return ([BitConverter]::ToString($cmsBytes)).Replace('-', '').ToLowerInvariant()
}
$cmsLines = @(
    '# Local learning credentials. Do not commit this file.',
    ('DB_PASSWORD=' + (New-CmsRandomValue)),
    ('MYSQL_ROOT_PASSWORD=' + (New-CmsRandomValue)),
    ('JWT_SECRET=' + (New-CmsRandomValue)),
    ('CMS_ADMIN_USERNAME=' + $AdminUsername),
    ('CMS_ADMIN_EMAIL=' + $AdminEmail),
    ('CMS_ADMIN_PASSWORD=' + $(if ($cmsCustomAdmin) { New-CmsRandomValue } else { '' }))
)
[System.IO.File]::WriteAllLines($cmsEnvPath, $cmsLines, (New-Object System.Text.UTF8Encoding($false)))
Write-Output 'Created .env with generated DB/JWT secrets. Blank CMS_ADMIN settings use the built-in local admin; custom admin credentials stay in .env.'
