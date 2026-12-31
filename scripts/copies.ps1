# The copies of everything: making one, finding them and going back to one. It needs common.ps1.
#
# Each copy is a folder with the date in its name: the database, the list of its images and what the copy is. An image
# never changes, so all the copies share the same folder of images and each one only brings the new ones.

# What nobody would miss. The sessions could let in whoever reads the copy, and the links as well.
$NotInTheCopies = 'spring_session', 'spring_session_attributes', 'email_link'

function Get-Container { docker ps --quiet --filter "label=com.docker.compose.project=$Instance" }

# PowerShell breaks what is not text when it goes from one program to another, and cmd does not.
function Invoke-InDatabase([string]$Command, [string]$In = '', [string]$Out = 'nul') {
    $errors = Join-Path $LogDir 'database-errors.txt'
    $line = "docker exec --interactive $(Get-Container) $Command"
    if ($In) { $line += " < `"$In`"" }
    cmd /c "$line > `"$Out`" 2> `"$errors`""
    if ($LASTEXITCODE -ne 0) {
        throw "The database could not do this: $(($Command -split ' ')[0])`n$((Get-Content $errors -ErrorAction SilentlyContinue | Select-Object -First 6) -join "`n")"
    }
}

function Read-Database([string]$Sql, [string]$Database = 'taverna') {
    $said = $Sql | docker exec --interactive (Get-Container) psql --quiet --tuples-only --no-align --set ON_ERROR_STOP=1 --username taverna --dbname $Database
    if ($LASTEXITCODE -ne 0) { throw 'The database did not answer.' }
    return $said
}

# Whether the tables of this version are there. Before an update they are not yet.
function Test-Mark { [bool](Read-Database "select to_regclass('public.content_mark')") }

# How many rows there are in each table, to be able to say that two databases have the same.
function Get-RowCounts([string]$Database) {
    $counting = @'
select string_agg(name || ' ' || rows, ', ' order by name)
from (select relname as name, (xpath('/row/rows/text()', query_to_xml(format('select count(*) as rows from %I.%I', nspname, relname), false, true, '')))[1]::text as rows
      from pg_class join pg_namespace on pg_namespace.oid = relnamespace
      where relkind = 'r' and nspname = 'public' and relname not in ({0})) tables;
'@
    # What the server writes about itself goes on changing while it is open.
    $skipped = ($NotInTheCopies + 'pulse', 'server_start' | ForEach-Object { "'$_'" }) -join ', '
    return Read-Database ($counting -f $skipped) $Database
}

# Brings the images that are not there yet. With the name of a file that is still being written, nobody takes it for a good one.
function Copy-NewImages([string]$From, [string]$To, [string[]]$Names) {
    foreach ($name in $Names) {
        $source, $target = (Join-Path $From $name), (Join-Path $To $name)
        # Somebody can have deleted it a moment ago.
        if ((Test-Path $target) -or -not (Test-Path $source)) { continue }
        New-Item -ItemType Directory -Force (Split-Path $target) | Out-Null
        Copy-Item $source "$target.part"
        Move-Item "$target.part" $target -Force
    }
}

function Get-ImageNames {
    if (-not (Test-Path $ImagesDir)) { return @() }
    $root = (Get-Item $ImagesDir).FullName.Length + 1
    return @(Get-ChildItem $ImagesDir -Recurse -File | Where-Object Extension -ne '.part' | ForEach-Object { $_.FullName.Substring($root) -replace '\\', '/' })
}

function Remove-Database([string]$Name) { Invoke-InDatabase "dropdb --username taverna --if-exists --force $Name" | Out-Null }

# Puts what is in a copy in another database, next to the real one.
function Open-Dump([string]$File, [string]$Name) {
    Remove-Database $Name
    Invoke-InDatabase "createdb --username taverna --owner taverna_server $Name" | Out-Null
    try {
        Invoke-InDatabase "pg_restore --username taverna --dbname $Name --no-owner --role taverna_server --exit-on-error" -In $File | Out-Null
    } catch {
        Remove-Database $Name
        throw
    }
}

# Restores it somewhere else and compares. A copy that has never been read is only a hope.
function Test-Dump([string]$File, [string]$Expected) {
    $trial = 'taverna_trial'
    Open-Dump $File $trial
    try { return (Get-RowCounts $trial) -eq $Expected } finally { Remove-Database $trial }
}

# Makes a copy of everything as it is now, also while people play. Quick means without trying it.
function New-Copy([hashtable]$Settings, [string]$Reason, [switch]$Quick) {
    $made = [DateTime]::UtcNow
    $id = $made.ToString('yyyy-MM-dd-HHmmss')
    New-Item -ItemType Directory -Force $CopiesDir | Out-Null
    Get-ChildItem $CopiesDir -Directory -Filter '*.part' | Remove-Item -Recurse -Force
    $unfinished = Join-Path $CopiesDir "$id.part"
    New-Item -ItemType Directory $unfinished | Out-Null

    $mark = if (Test-Mark) { '(select mark from content_mark)' } else { '0' }
    # In plain letters, because the names of the campaigns have accents and Windows would change them on the way.
    $coded = Read-Database (@'
select encode(convert_to(json_build_object(
    'mark', {0},
    'schema', (select max(version::int) from flyway_schema_history where success),
    'campaigns', (select coalesce(json_agg(json_build_object('id', campaign.id, 'name', campaign.name, 'dm', account.name) order by campaign.name), '[]')
                  from campaign join campaign_member on campaign_member.campaign_id = campaign.id and role = 'DM' join account on account.id = account_id)
)::text, 'UTF8'), 'base64');
'@ -f $mark)
    $facts = [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($coded -join '')) | ConvertFrom-Json
    $before = Get-RowCounts 'taverna'
    $dump = Join-Path $unfinished 'database.dump'
    $skipped = ($NotInTheCopies | ForEach-Object { "--exclude-table-data=$_" }) -join ' '
    Invoke-InDatabase "pg_dump --username taverna --dbname taverna --format custom $skipped" -Out $dump | Out-Null
    # The rows of an image are saved after its file, so everything that the database knows is already in the folder.
    $images = @(Get-ImageNames)
    Copy-NewImages $ImagesDir (Join-Path $CopiesDir 'images') $images
    [IO.File]::WriteAllLines((Join-Path $unfinished 'images.txt'), [string[]]$images)
    if (Test-Path $SettingsFile) { Copy-Item $SettingsFile $unfinished }

    # If somebody has changed something in the meantime, the numbers cannot be compared, and it is tried the next time.
    $isTried = -not $Quick -and $before -eq (Get-RowCounts 'taverna')
    if ($isTried -and -not (Test-Dump $dump $before)) { throw 'The copy does not have the same as the database. It has not been kept.' }

    $installed = Join-Path $AppDir 'version.txt'
    $about = [ordered]@{
        id = $id; madeAt = $made.ToString('yyyy-MM-ddTHH:mm:ssZ'); reason = $Reason; tried = $isTried; schema = $facts.schema; mark = "$($facts.mark)"
        code = $(if (Test-Path $installed) { (Get-Content $installed) -join ', ' } else { '' })
        bytes = [long]((Get-Item $dump).Length + ($images | ForEach-Object { (Get-Item (Join-Path $ImagesDir $_)).Length } | Measure-Object -Sum).Sum)
        images = $images.Count; campaigns = @($facts.campaigns)
    }
    [IO.File]::WriteAllText((Join-Path $unfinished 'copy.json'), (ConvertTo-Json $about -Depth 5))
    Rename-Item $unfinished $id
    return $about
}

# Takes a copy to the other place too. It is only another folder, so it can be one that goes to the cloud or another disk.
function Send-CopyAway([hashtable]$Settings, [string]$Id) {
    $away = $Settings.COPIES_AWAY
    if (-not $away) { return $false }
    $root = [IO.Path]::GetPathRoot($away)
    if (-not (Test-Path $root)) { throw "The disk $root is not connected." }
    New-Item -ItemType Directory -Force $away | Out-Null
    Get-ChildItem $away -Directory -Filter '*.part' | Remove-Item -Recurse -Force
    Copy-NewImages (Join-Path $CopiesDir 'images') (Join-Path $away 'images') (Get-Content (Join-Path $CopiesDir "$Id\images.txt") -Encoding utf8)
    if (-not (Test-Path (Join-Path $away $Id))) {
        Copy-Item (Join-Path $CopiesDir $Id) (Join-Path $away "$Id.part") -Recurse
        Rename-Item (Join-Path $away "$Id.part") $Id
    }
    return $true
}

# The ones that are still only in this PC, for example because the other disk was not connected.
function Send-MissingCopies([hashtable]$Settings) {
    $there = @(Get-Copies $Settings.COPIES_AWAY | ForEach-Object { $_.Id })
    foreach ($copy in Get-Copies $CopiesDir) { if ($copy.Id -notin $there) { Send-CopyAway $Settings $copy.Id | Out-Null } }
}

# All the ones that are complete, the newest first, each one with the folder where it is.
function Get-Copies([string[]]$Places) {
    $found = @{}
    foreach ($place in $Places) {
        if (-not $place -or -not (Test-Path $place)) { continue }
        foreach ($folder in Get-ChildItem $place -Directory) {
            $about = Join-Path $folder.FullName 'copy.json'
            if ($folder.Name -like '*.part' -or $found.ContainsKey($folder.Name) -or -not (Test-Path $about)) { continue }
            $copy = Get-Content $about -Raw -Encoding utf8 | ConvertFrom-Json
            $found[$folder.Name] = @{ Id = $folder.Name; Folder = $folder.FullName; Place = $place; About = $copy }
        }
    }
    return @($found.Values | Sort-Object { $_.Id } -Descending)
}

# Whether there is something that is in no copy yet.
function Test-SomethingNew {
    $last = Get-Copies $CopiesDir | Select-Object -First 1
    return -not $last -or $last.About.mark -ne "$(Read-Database 'select mark from content_mark')"
}

# Before closing: an evening should not wait until the next one to be in a copy.
function Save-WhatIsNew([hashtable]$Settings, [string]$Reason) {
    if (-not (Test-Docker) -or -not (Get-Container) -or -not (Test-Mark) -or -not (Test-SomethingNew)) { return }
    Write-Step 'Making a copy of what is new'
    try {
        $copy = New-Copy $Settings $Reason
        Send-CopyAway $Settings $copy.id | Out-Null
    } catch {
        Write-Hint "It could not be done: $($_.Exception.Message)"
    }
}

# The last migration that the installed version knows. A copy from a later one cannot be read by it.
function Get-InstalledSchema {
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $jar = [IO.Compression.ZipFile]::OpenRead((Join-Path $AppDir 'taverna-api.jar'))
    try {
        return ($jar.Entries | ForEach-Object { if ($_.FullName -match 'db/migration/V(\d+)__') { [int]$Matches[1] } } | Measure-Object -Maximum).Maximum
    } finally {
        $jar.Dispose()
    }
}

# The version of now and the one of before change places.
function Switch-Version {
    $aside = Join-Path $TavernaHome 'app-aside'
    if (Test-Path $aside) { Remove-Item $aside -Recurse -Force }
    Rename-Item $AppDir (Split-Path $aside -Leaf)
    Rename-Item $AppBeforeDir (Split-Path $AppDir -Leaf)
    Rename-Item $aside (Split-Path $AppBeforeDir -Leaf)
}

# Puts everything as it was. What there is now stays until the copy has been read completely.
function Restore-Copy([hashtable]$Copy, [bool]$IsSaved) {
    $new = 'taverna_new'
    Open-Dump (Join-Path $Copy.Folder 'database.dump') $new
    # It was made while Taverna was open, and that is not a fall.
    Read-Database @'
do $$ begin
    if exists (select from information_schema.columns where table_name = 'server_start' and column_name = 'stopped_at') then
        update server_start set stopped_at = last_seen_at where stopped_at is null;
    end if;
end $$;
'@ $new | Out-Null
    $names = @(Get-Content (Join-Path $Copy.Folder 'images.txt') -Encoding utf8)
    Copy-NewImages (Join-Path $Copy.Place 'images') $ImagesDir $names
    if ($IsSaved) {
        # What came later is in the copy that has just been made.
        $later = Get-ImageNames | Where-Object { $_ -notin $names }
        foreach ($name in $later) { Remove-Item (Join-Path $ImagesDir $name) }
    }
    Remove-Database 'taverna_old'
    Read-Database 'alter database taverna rename to taverna_old; alter database taverna_new rename to taverna;' 'postgres' | Out-Null
    Remove-Database 'taverna_old'
}
