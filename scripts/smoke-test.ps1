# Checks that everything works together: it builds, starts, plays with, breaks, restores and stops a separate Taverna.
# It has its own ports, data and mail server, so the one you play with is not touched. It takes some minutes.
$env:TAVERNA_INSTANCE = 'taverna-smoke'
$env:TAVERNA_HOME = Join-Path ([IO.Path]::GetTempPath()) "taverna-smoke-$PID"
# This is not about how fast it is, and the PC may be doing something else.
$env:TAVERNA_PATIENCE = 850
# As if there was no Internet. The catalogue has to work the same.
$env:TAVERNA_PUBLIC_API = 'http://localhost:1'
$env:TAVERNA_OPEN_BOOKS = 'http://localhost:1'
# The notifications go to a file, and not to the screen of whoever is trying this.
$env:TAVERNA_NOTICES = Join-Path $env:TAVERNA_HOME 'notices.txt'
. (Join-Path $PSScriptRoot 'common.ps1')
. (Join-Path $PSScriptRoot 'copies.ps1')
$away = "$TavernaHome-away"

$port, $dbPort, $smtpPort, $mailboxPort = 8190, 5490, 1190, 8191
$mailServer = "$Instance-mail"
$clock = [Diagnostics.Stopwatch]::StartNew()

function Assert-That([string]$What, [bool]$IsTrue) {
    if (-not $IsTrue) { throw "FAILED: $What" }
    Write-Host ('{0,5:n1} s  ok  {1}' -f $clock.Elapsed.TotalSeconds, $What)
}

# Runs one of the scripts like a double click would.
function Start-Script([string]$Name, [string]$Arguments = '') {
    $output = Join-Path $TavernaHome 'output.txt'
    $process = Start-Process powershell -ArgumentList "-NoProfile -ExecutionPolicy RemoteSigned -File `"$(Join-Path $PSScriptRoot "$Name.ps1")`" $Arguments" `
        -WindowStyle Hidden -PassThru -RedirectStandardOutput $output -RedirectStandardError "$output.errors"
    $null = $process.Handle
    return @{ Name = $Name; Process = $process; Output = $output }
}

# Whether it went well, and what it said.
function Wait-Script([hashtable]$Script) {
    if (-not $Script.Process.WaitForExit(900000)) { throw "$($Script.Name).ps1 did not finish" }
    return @{ Worked = $Script.Process.ExitCode -eq 0; Text = (Get-Content $Script.Output -Raw) }
}

function Invoke-Script([string]$Name, [string]$Arguments = '') { Wait-Script (Start-Script $Name $Arguments) }

# curl gives the answer also when it is an error, which Invoke-WebRequest does not.
function Get-Text([string]$Path) { (curl.exe --silent --max-time 60 "http://localhost:$port$Path") -join "`n" }
function Get-Status { Get-Text '/api/v1/status' | ConvertFrom-Json }
function Test-Mailbox { curl.exe --silent --fail --max-time 2 "http://localhost:$mailboxPort/readyz" | Out-Null; $LASTEXITCODE -eq 0 }
function Get-Database { docker ps --quiet --filter "label=com.docker.compose.project=$Instance" }

$network = Get-NetworkAddress
function Test-Network { ((curl.exe --silent --max-time 5 "http://${network}:$port/") -join "") -match '<app-root>' }

# Waits until Taverna has finished what its scripts do for it.
function Wait-Copies([hashtable]$Keeper) {
    $deadline = (Get-Date).AddSeconds(300)
    do {
        Start-Sleep -Milliseconds 700
        $shelf = Invoke-Api $Keeper GET '/copies'
    } while ($shelf.busy -and (Get-Date) -lt $deadline)
    return $shelf
}

# Takes a whole campaign away in a file.
function Save-Campaign([hashtable]$Person, [string]$Campaign) {
    $file = Join-Path $TavernaHome 'campaign.taverna'
    $ready = Invoke-Api $Person POST "/campaigns/$Campaign/files"
    Invoke-WebRequest "http://localhost:$port/api/v1/campaign-files/$($ready.id)" -WebSession $Person.Browser -UseBasicParsing -OutFile $file
    return $file
}

# Leaves the file there and says yes to what is in it.
function Send-Campaign([hashtable]$Person, [string]$File) {
    $web = "http://localhost:$port"
    $token = $Person.Browser.Cookies.GetCookies($web)['XSRF-TOKEN'].Value
    $arrived = Invoke-RestMethod "$web/api/v1/campaign-files" -Method POST -InFile $File -ContentType 'application/octet-stream' `
        -Headers @{ 'X-XSRF-TOKEN' = $token } -WebSession $Person.Browser -UseBasicParsing
    return @{ Preview = $arrived; Campaign = (Invoke-Api $Person POST "/campaign-files/$($arrived.id)/campaign").id }
}

# Somebody with their own browser, which has already opened the web and has its cookies.
function New-Person([string]$Email) {
    $browser = New-Object Microsoft.PowerShell.Commands.WebRequestSession
    $person = @{ Email = $Email; Password = [guid]::NewGuid().ToString(); Browser = $browser }
    Invoke-Api $person GET '/session' | Out-Null
    return $person
}

function Invoke-Api([hashtable]$Person, [string]$Method, [string]$Path, [hashtable]$Body) {
    $web = "http://localhost:$port"
    $token = $Person.Browser.Cookies.GetCookies($web)['XSRF-TOKEN']
    $request = @{ Uri = "$web/api/v1$Path"; Method = $Method; WebSession = $Person.Browser; UseBasicParsing = $true; TimeoutSec = 60 }
    if ($token) { $request.Headers = @{ 'X-XSRF-TOKEN' = $token.Value } }
    if ($Body) { $request.ContentType = 'application/json'; $request.Body = ConvertTo-Json $Body -Depth 8 }
    Invoke-RestMethod @request
}

# What the server answers when it does not allow something, or nothing when it does.
function Get-Refusal([scriptblock]$Request) {
    try {
        & $Request | Out-Null
        return ''
    } catch [Net.WebException] {
        return (New-Object IO.StreamReader $_.Exception.Response.GetResponseStream()).ReadToEnd()
    }
}

# The text of the last message that somebody has received.
function Get-LastMessage([string]$Email) {
    $mailbox = "http://localhost:$mailboxPort/api/v1"
    $found = (Invoke-RestMethod "$mailbox/search?query=to:$Email" -UseBasicParsing).messages
    if (-not $found) { return '' }
    return (Invoke-RestMethod "$mailbox/message/$($found[0].ID)" -UseBasicParsing).Text
}

# Asks for an account, opens the link of the message and chooses a name and a password.
function New-Account([hashtable]$Person, [string]$Name, [string]$Invitation) {
    $request = @{ email = $Person.Email }
    if ($Invitation) { $request.invitation = $Invitation }
    Invoke-Api $Person POST '/sign-ups' $request | Out-Null
    if ((Get-LastMessage $Person.Email) -notmatch '/cuenta-nueva#([\w-]+)') { throw "No link arrived for $($Person.Email)" }
    $account = @{ secret = $Matches[1]; name = $Name; password = $Person.Password }
    if ($Invitation) { $account.invitation = $Invitation }
    Invoke-Api $Person POST '/accounts' $account
}

# Sends a picture made here, as the browser of a DM would, with what is said about it.
function Send-Picture([hashtable]$Person, [string]$Method, [string]$Path, [hashtable]$About, [string]$Format = 'png') {
    Add-Type -AssemblyName System.Drawing
    $picture, $words = (Join-Path $TavernaHome "map.$Format"), (Join-Path $TavernaHome 'map.json')
    $drawing = New-Object Drawing.Bitmap 300, 200
    $drawing.Save($picture, $(if ($Format -eq 'png') { [Drawing.Imaging.ImageFormat]::Png } else { [Drawing.Imaging.ImageFormat]::Jpeg }))
    $drawing.Dispose()
    if ($About) {
        [IO.File]::WriteAllText($words, (ConvertTo-Json $About))
        $form = '--form', "image=@$picture;type=image/png", '--form', "small=@$picture;type=image/png", '--form', "map=<$words;type=application/json"
    } else {
        # It is so small that it only has one piece.
        $form = '--form', "pieces=@$picture;type=image/jpeg"
        $Path += "?sizes=$((Get-Item $picture).Length)"
    }
    $web = "http://localhost:$port"
    $cookies = $Person.Browser.Cookies.GetCookies($web)
    $answer = curl.exe --silent --max-time 60 --request $Method --header "X-XSRF-TOKEN: $($cookies['XSRF-TOKEN'].Value)" `
        --cookie (($cookies | ForEach-Object { "$($_.Name)=$($_.Value)" }) -join '; ') @form "$web/api/v1$Path"
    if ($answer) { return ($answer | ConvertFrom-Json).id }
}

# What somebody chooses for a fighter of level 1, in chain mail and with a long sword.
function New-Fighter([hashtable]$Person, [string]$Campaign) {
    $find = { param($Kind, $Text) @(Invoke-Api $Person GET "$Campaign/catalogue?kinds=$Kind&text=$Text" | ForEach-Object { $_ })[0] }
    $things = foreach ($text in 'chain+mail', 'longsword') {
        $thing = & $find 'EQUIPMENT' $text
        @{ id = "$([guid]::NewGuid())"; entry = $thing.id; name = $thing.name; count = 1; inUse = $true; attuned = $false; bonus = 0 }
    }
    $build = @{ levels = @(@{ class = (& $find 'CLASS' 'fighter').id }); things = $things; picks = @{}; biography = @{}; traits = @(); adjustments = @() }
    $build.scores = @{ STRENGTH = 16; DEXTERITY = 12; CONSTITUTION = 14; INTELLIGENCE = 8; WISDOM = 10; CHARISMA = 13 }
    $build.purse = @{ platinum = 0; gold = 4; electrum = 0; silver = 0; copper = 0 }
    return @{ name = 'Tomas'; version = 0; emblem = @{ drawing = 'winged-sword'; enamel = 'RED' }; build = $build }
}

function Send-Frame([Net.WebSockets.ClientWebSocket]$Table, [string]$Frame) {
    $bytes = [Text.Encoding]::UTF8.GetBytes("$Frame`0")
    $Table.SendAsync([ArraySegment[byte]]$bytes, 'Text', $true, [Threading.CancellationToken]::None).Wait(5000) | Out-Null
}

# Sits somebody at the table of a campaign, with a live connection.
function Open-Table([hashtable]$Person, [string]$Campaign) {
    $table = New-Object Net.WebSockets.ClientWebSocket
    $table.Options.Cookies = $Person.Browser.Cookies
    $table.Options.AddSubProtocol('v12.stomp')
    if (-not $table.ConnectAsync("ws://localhost:$port/api/v1/live", [Threading.CancellationToken]::None).Wait(5000)) { throw 'The table did not open' }
    $token = $Person.Browser.Cookies.GetCookies("http://localhost:$port")['XSRF-TOKEN'].Value
    foreach ($frame in "CONNECT`naccept-version:1.2`nhost:localhost`nX-XSRF-TOKEN:$token`n`n",
        "SUBSCRIBE`nid:0`ndestination:/user/queue/news`n`n",
        "SEND`ndestination:/app/campaigns/$Campaign/enter`n`n{}") {
        Send-Frame $table $frame
    }
    return $table
}

# Does something on a map. Nobody waits for the answer here, because what matters is what the others hear.
function Send-Command([Net.WebSockets.ClientWebSocket]$Table, [string]$Address, [hashtable]$Command) {
    $body = ConvertTo-Json $Command -Depth 8 -Compress
    Send-Frame $Table "SEND`ndestination:/app/campaigns/$Address`ncontent-type:application/json`n`n$body"
}

# Whether they hear something like this in the next seconds.
function Test-News([Net.WebSockets.ClientWebSocket]$Table, [string]$Pattern) {
    $buffer = [ArraySegment[byte]](New-Object byte[] 65536)
    $heard = ''
    $deadline = (Get-Date).AddSeconds(30)
    while ($heard -notmatch $Pattern -and (Get-Date) -lt $deadline) {
        $next = $Table.ReceiveAsync($buffer, [Threading.CancellationToken]::None)
        if (-not $next.Wait(30000)) { break }
        $heard += [Text.Encoding]::UTF8.GetString($buffer.Array, 0, $next.Result.Count)
    }
    return $heard -match $Pattern
}

# A program that answers as Tailscale does, so that this copy never gets out of this PC. The person who has to sign in and
# to allow it takes one second.
function New-Tailscale {
    $program = Join-Path $TavernaHome 'tailscale.exe'
    Add-Type -OutputType ConsoleApplication -OutputAssembly $program -TypeDefinition @'
using System;
using System.IO;
using System.Threading;

static class Tailscale {
    static string File_(string name) { return Path.Combine(AppDomain.CurrentDomain.BaseDirectory, "tailscale-" + name); }
    static bool Is(string name) { return File.Exists(File_(name)); }
    static void Ask(string name, string page) {
        if (Is(name)) { return; }
        Console.WriteLine("Visit:\n\n\thttps://login.tailscale.com/" + page);
        Thread.Sleep(1000);
        File.WriteAllText(File_(name), "");
    }

    static void Main(string[] words) {
        var said = string.Join(" ", words);
        if (said == "status --json") {
            Console.WriteLine("{ \"BackendState\": \"" + (Is("signed-in") ? "Running" : "NeedsLogin") + "\", \"Self\": { \"DNSName\": \""
                + (Is("name") ? "taverna" : "my-pc") + ".pretend.ts.net.\", \"CapMap\": {" + (Is("allowed") ? " \"funnel\": null " : "") + "} } }");
        } else if (said == "up") {
            Ask("signed-in", "a/sign-in");
        } else if (said == "set --hostname=taverna") {
            File.WriteAllText(File_("name"), said);
        } else if (said == "funnel --https=443 off") {
            File.Delete(File_("open"));
        } else {
            Ask("allowed", "f/funnel");
            File.WriteAllText(File_("open"), said);
        }
    }
}
'@
    return $program
}

function Get-Door {
    $door = Join-Path $TavernaHome 'tailscale-open'
    if (Test-Path $door) { return Get-Content $door -Raw }
    return ''
}

$problem = $null
$listener = $null
$table, $desk = $null, $null
try {
    New-Item -ItemType Directory -Force $ConfigDir | Out-Null
    # Nobody looks after this one but the test itself.
    Set-Content $SettingsFile "PORT=$port", "DB_PORT=$dbPort", "COPIES_AWAY=$away", 'WATCH=false'

    Start-Docker
    $image = (Select-String (Join-Path $ApiRepo 'compose.yaml') -Pattern 'image: (axllent\S+)').Matches[0].Groups[1].Value
    docker run --detach --rm --name $mailServer --publish "127.0.0.1:${smtpPort}:1025" --publish "127.0.0.1:${mailboxPort}:8025" `
        --env MP_SMTP_AUTH_ACCEPT_ANY=1 --env MP_SMTP_AUTH_ALLOW_INSECURE=1 $image | Out-Null
    $deadline = (Get-Date).AddSeconds(90)
    while (-not (Test-Mailbox) -and (Get-Date) -lt $deadline) { Start-Sleep -Milliseconds 300 }
    $mailPassword = [guid]::NewGuid().ToString()
    $mail = @{ Host = '127.0.0.1'; Port = $smtpPort; User = 'taverna'; From = 'taverna@example.com'; Password = ConvertTo-SecureString $mailPassword -AsPlainText -Force }
    Send-TestMessage $mail
    Save-Mail $mail
    Assert-That 'the test message arrives' ((Get-LastMessage $mail.From) -match 'Es una prueba')

    $start = Invoke-Script start '-NoBrowser'
    Assert-That "the first start builds and opens everything`n$($start.Text)" $start.Worked
    Assert-That 'the browser gets the web' ((Get-Text '/') -match '<app-root>')
    Assert-That 'any screen can be opened by its address' ((Get-Text '/campaigns/1') -match '<app-root>')
    Assert-That 'the server saved its first start' ((Get-Status).starts -eq 1)
    Assert-That 'the database only listens on this PC' ((docker port (Get-Database)) -match '-> 127\.0\.0\.1:' -and -not ((docker port (Get-Database)) -match '0\.0\.0\.0|\[::\]'))

    if ($network) { Assert-That 'other devices cannot open it' (-not (Test-Network)) }

    $dm, $player = (New-Person 'dm@example.com'), (New-Person 'player@example.com')
    New-Account $dm 'Nerea' | Out-Null
    $campaign = Invoke-Api $dm POST '/campaigns' @{ name = 'La sombra del faro'; description = '' }
    Assert-That 'the first person opens an account with the link of a message, and creates a campaign' ([bool]$campaign.id)
    $refusal = Get-Refusal { Invoke-Api $player POST '/sign-ups' @{ email = $player.Email } }
    Assert-That 'nobody else opens an account without an invitation' ($refusal -match 'INVITATION_NEEDED')
    $secret = ((Invoke-Api $dm POST "/campaigns/$($campaign.id)/invitation" @{ days = 1; people = 1 }).link -split '#')[1]
    New-Account $player 'Jon' $secret | Out-Null
    Invoke-Api $player POST '/invitations/acceptance' @{ invitation = $secret } | Out-Null
    Assert-That 'a player gets in with the link of the DM' (@(Invoke-Api $dm GET '/campaigns')[0].players -eq 1)

    $grid = @{ kind = 'SQUARE'; size = 50; x = 0; y = 0; visible = $true; metres = 1.5 }
    $map = Send-Picture $dm POST "/campaigns/$($campaign.id)/maps" @{ name = 'La costa'; grid = $grid }
    Assert-That 'the DM uploads a map' ([bool]$map)
    $table = Open-Table $player $campaign.id
    Assert-That 'the player sits down at the table' (Test-News $table '"type":"PEOPLE"')
    Assert-That 'and still does not know about the map' ((Get-Refusal { Invoke-Api $player GET "/campaigns/$($campaign.id)/maps/$map" }) -match 'MAP_NOT_FOUND')
    Invoke-Api $dm PUT "/campaigns/$($campaign.id)/table/map" @{ map = $map } | Out-Null
    Assert-That 'until it is on the table, and then hears it at once' (Test-News $table "`"type`":`"TABLE`".*$map")

    $desk = Open-Table $dm $campaign.id
    $address, $goblin = "$($campaign.id)/maps/$map", [guid]::NewGuid()
    $creature = @{ id = [guid]::NewGuid(); name = 'Trasgo'; size = 1; fallen = $false; states = @() }
    $creature.health = @{ type = 'NUMBERS'; max = 7; current = 7; temporary = 0 }
    Send-Command $desk $address @{ type = 'PUT_TOKEN'; id = $goblin; creature = $creature; x = 75; y = 75; rotation = 0; hidden = $false }
    Send-Command $desk "$address/combat" @{ type = 'JOIN_COMBAT'; tokens = @($goblin) }
    Send-Command $desk "$address/combat" @{ type = 'NEXT_TURN'; round = 0 }
    Assert-That 'the DM begins a combat, and the player sees the first round' (Test-News $table '"round":1')
    $target = @{ blow = [guid]::NewGuid(); token = $goblin; half = $false }
    Send-Command $desk "$address/combat" @{ type = 'STRIKE'; kind = 'HURT'; amount = 4; targets = @($target) }
    Assert-That 'a blow is told to the player with a word, and not with the numbers' (Test-News $table '"wounds":"BLOODIED"')

    $story, $scene, $aloud = "/campaigns/$($campaign.id)", [guid]::NewGuid(), [guid]::NewGuid()
    Invoke-Api $dm POST "$story/pages" @{ id = $scene; kind = 'SCENE'; title = 'La puerta del faro' } | Out-Null
    foreach ($piece in @{ id = $aloud; kind = 'TEXT'; text = 'La puerta se abre' }, @{ id = [guid]::NewGuid(); kind = 'NOTE'; text = 'Es una trampa' }) {
        Invoke-Api $dm POST "$story/pages/$scene/pieces" ($piece + @{ title = ''; cue = '' }) | Out-Null
    }
    Assert-That 'the DM prepares a scene, and the player does not know about it' ((Invoke-Api $player GET "$story/story").covers.Count -eq 0)
    Invoke-Api $dm PUT "$story/stage/scene" @{ scene = $scene } | Out-Null
    Assert-That 'the scene goes to the screen of the player' (Test-News $table "`"type`":`"STAGE`".*$scene")
    Invoke-Api $dm PUT "$story/pages/$scene/pieces/$aloud/readers" @{ everybody = $true; players = @() } | Out-Null
    Assert-That 'and what the DM reads appears on it' (Test-News $table 'La puerta se abre')
    Assert-That 'each one finds what they can read, and nothing else' ((Invoke-Api $dm GET "$story/search?words=trampa").Count -eq 1 -and (Invoke-Api $player GET "$story/search?words=trampa").Count -eq 0 -and (Invoke-Api $player GET "$story/search?words=puerta").Count -eq 1)

    $dragon = @(Invoke-Api $dm GET "$story/catalogue?kinds=MONSTER&text=young+red+dragon")[0]
    Assert-That 'the DM finds a monster in the catalogue, with its numbers' ((Invoke-Api $dm GET "$story/catalogue/$($dragon.id)").monster.hitPoints -eq 178)
    Assert-That 'and nobody else does' ((Get-Refusal { Invoke-Api $player GET "$story/catalogue/$($dragon.id)" }) -match 'ENTRY_NOT_FOUND')
    $ambush, $enemy, $arrival = "$([guid]::NewGuid())", "$([guid]::NewGuid())", "$([guid]::NewGuid())"
    Invoke-Api $dm POST "$story/pages" @{ id = $ambush; kind = 'ENCOUNTER'; title = 'La guardia' } | Out-Null
    Invoke-Api $dm POST "$story/encounters/$ambush/enemies" @{ id = $enemy; kind = 'MONSTER'; who = $dragon.id } | Out-Null
    $newcomers = @{ kind = 'ENEMY'; encounter = $ambush; hidden = $false; arrivals = @(@{ token = $arrival; who = $enemy; x = 200; y = 100 }) }
    Invoke-Api $dm POST "$story/maps/$map/arrivals" $newcomers | Out-Null
    Assert-That 'the enemies of an encounter come to the map' (Test-News $table $arrival)

    $hero = "$([guid]::NewGuid())"
    Invoke-Api $player PUT "$story/heroes/$hero" (New-Fighter $player $story) | Out-Null
    $numbers = (Invoke-Api $player GET "$story/heroes/$hero").whole.numbers
    Assert-That 'a player writes a fighter, and the server works out the numbers' ($numbers.armorClass.total -eq 16 -and $numbers.hitPoints.total -eq 12)
    $attack = $numbers.attacks | Where-Object dice -eq '1d8'
    Assert-That 'with the sword that they carry' ($attack.hit.total -eq 5 -and $attack.name -eq 'Espada larga')
    $blow, $secret = "$([guid]::NewGuid())", "$([guid]::NewGuid())"
    Invoke-Api $player POST "$story/heroes/$hero/rolls" @{ id = $blow; kind = 'ATTACK'; key = $attack.key; edge = 'NONE'; target = $arrival } | Out-Null
    Assert-That 'they attack the dragon, and the DM sees the dice at once' (Test-News $desk $blow)
    Invoke-Api $dm POST "$story/rolls" @{ id = $secret; formula = '1d20'; secret = $true } | Out-Null
    $seen, $known = $player, $dm | ForEach-Object { , @(Invoke-Api $_ GET "$story/rolls" | ForEach-Object { $_ }) }
    $roll = $seen | Where-Object id -eq $blow
    Assert-That 'the server has thrown them, and says whether they hit' ($roll.aim.outcome -in 'HIT', 'MISS', 'CRITICAL', 'FUMBLE' -and $roll.total -eq $roll.natural + 5)
    Assert-That 'what the DM rolls in secret is only for the DM' ($known.id -contains $secret -and $seen.id -notcontains $secret)

    $harbour, $cave, $tie = "$([guid]::NewGuid())", "$([guid]::NewGuid())", "$([guid]::NewGuid())"
    Invoke-Api $dm POST "$story/pages" @{ id = $harbour; kind = 'PLACE'; title = 'Cabo Hondo' } | Out-Null
    Invoke-Api $dm POST "$story/pages" @{ id = $cave; kind = 'PLACE'; title = 'La cueva de la marea' } | Out-Null
    $world = Send-Picture $dm POST "$story/atlas" @{ name = 'Costa de Sal' }
    Invoke-Api $dm PUT "$story/atlas/$world/pins/$harbour" @{ x = 40; y = 40; mark = 'PORT'; size = 2; turn = 0 } | Out-Null
    Invoke-Api $dm PUT "$story/atlas/$world/pins/$cave" @{ x = 280; y = 180; mark = 'CAVE'; size = 2; turn = 0 } | Out-Null
    Send-Picture $dm PUT "$story/atlas/$world/pieces" -Format 'jpg'
    Invoke-Api $dm PUT "$story/atlas/$world/lands" @{ reach = 30 } | Out-Null
    Invoke-Api $dm PUT "$story/atlas/$world/banner" @{ place = $harbour } | Out-Null
    Invoke-Api $dm PUT "$story/pages/$harbour/readers" @{ everybody = $true; players = @() } | Out-Null
    Assert-That 'the DM prepares a map of the world, and the player does not know about it' (@(Invoke-Api $player GET "$story/atlas" | ForEach-Object { $_ }).Count -eq 0)
    Invoke-Api $dm PUT "$story/atlas/$world" @{ name = 'Costa de Sal'; kilometres = 90; shown = $true; version = 0 } | Out-Null
    Assert-That 'until it is shown, with the group at the only place that they know' (Test-News $table "`"type`":`"WORLD_MAP`".*`"place`":`"$harbour`"")
    $atlas = @(Invoke-Api $player GET "$story/atlas" | ForEach-Object { $_ })[0]
    $land = Invoke-WebRequest "http://localhost:$port/api/v1$story/atlas/$world/pieces/0/0" -WebSession $player.Browser -UseBasicParsing
    Assert-That 'the lands that nobody knows are not sent' ($atlas.pins.Count -eq 1 -and $land.Headers['Content-Type'] -eq 'image/jpeg' -and (Get-Refusal { Invoke-Api $player GET "/images/$($atlas.map.image)" }) -match 'IMAGE_NOT_FOUND')
    Invoke-Api $dm POST "$story/ties" @{ id = $tie; from = @{ character = $hero }; to = @{ page = $harbour }; kind = 'WHERE'; words = 'se esconde en'; back = 'esconde a'; readers = @{ everybody = $false; players = @() } } | Out-Null
    Assert-That 'what the DM writes about the character is only for the DM' ((Invoke-Api $dm GET "$story/ties").ties.Count -eq 1 -and (Invoke-Api $player GET "$story/ties").ties.Count -eq 0)

    # In a PC that is slow, it can still be looking by itself.
    Get-Refusal { Invoke-Api $dm POST "$story/catalogue/updates" } | Out-Null
    Invoke-Api $dm PUT "$story/catalogue/books/kp" | Out-Null
    $deadline = (Get-Date).AddSeconds(90)
    do {
        Start-Sleep -Milliseconds 300
        $public = Invoke-Api $dm GET "$story/catalogue/sources" | ForEach-Object { $_ } | Where-Object source -eq 'PUBLIC_API'
        $book = Invoke-Api $dm GET "$story/catalogue/books" | ForEach-Object { $_ } | Where-Object id -eq 'kp'
        # Until it has been tried, it does not say how it went.
        $isTried = [bool]$book.PSObject.Properties['trouble']
    } while (($public.state -eq 'RUNNING' -or -not $isTried) -and (Get-Date) -lt $deadline)
    Assert-That 'without Internet it says so, and the catalogue is still there' ($public.trouble -eq 'UNREACHABLE' -and @(Invoke-Api $player GET "$story/catalogue?kinds=SPELL&text=fireball").Count -ge 1)
    Assert-That 'an open book also says so' ($isTried -and $book.chosen -and $book.trouble -eq 'UNREACHABLE' -and $book.here -eq 0)

    Assert-That 'whoever opened the first account looks after Taverna, and the others know nothing about it' ((Invoke-Api $dm GET '/session').account.keeper -and (Invoke-Api $dm GET '/status/details').now.mostMemory -gt 0 -and (Get-Refusal { Invoke-Api $player GET '/status/details' }) -match 'ONLY_THE_KEEPER')
    Assert-That 'the scripts are only believed with their secret' ((Get-PeopleInside (Get-Settings)).Count -eq 2 -and (Get-Text '/api/v1/control/people') -notmatch 'Nerea')
    Assert-That 'when there is no copy yet, everything is new' ((Get-Copies $CopiesDir) -or (Test-SomethingNew))
    Get-Refusal { Invoke-Api $dm POST '/copies' } | Out-Null
    $shelf = Wait-Copies $dm
    $copy = @($shelf.copies)[0]
    Assert-That "Taverna makes a copy, restores it to see that it works, and takes it somewhere else`n$($shelf | ConvertTo-Json -Depth 5)" ($copy.tried -and $copy.away -and (Test-Path "$away\$($copy.id)\database.dump") -and @(Get-ChildItem "$away\images" -Recurse -File).Count -gt 3)

    Invoke-Api $dm DELETE "$story/pages/$cave" | Out-Null
    $thrown = @(Invoke-Api $dm GET "$story/trash" | ForEach-Object { $_ })
    $isGone = @(Invoke-Api $dm GET "$story/atlas" | ForEach-Object { $_ })[0].pins.Count -eq 1
    Invoke-Api $dm POST "/trash/$cave/return" | Out-Null
    Assert-That 'what is deleted waits in the trash, and comes back to where it was' ($isGone -and $thrown[0].name -eq 'La cueva de la marea' -and @(Invoke-Api $dm GET "$story/atlas" | ForEach-Object { $_ })[0].pins.Count -eq 2)

    $moved = Send-Campaign $dm (Save-Campaign $dm $campaign.id)
    $twin = "/campaigns/$($moved.Campaign)"
    Assert-That 'a campaign goes away in a file and comes back as another one, with its people' ($moved.Preview.ours -and $moved.Preview.contents.maps -eq 2 -and $moved.Campaign -ne $campaign.id -and (Invoke-Api $player GET "$twin/heroes").heroes[0].whole.numbers.armorClass.total -eq 16)
    Wait-Copies $dm | Out-Null
    Invoke-Api $dm POST "/copies/$($copy.id)/campaigns/$($campaign.id)" | Out-Null
    $recovery = (Wait-Copies $dm).recovery
    Assert-That "and it also comes out of the copy of another day`n$($recovery | ConvertTo-Json)" ($recovery.campaign -and (Invoke-Api $dm GET "/campaigns/$($recovery.campaign)/story").covers.Count -ge 3)
    foreach ($spare in $moved.Campaign, $recovery.campaign) {
        Invoke-Api $dm DELETE "/campaigns/$spare" | Out-Null
        Invoke-Api $dm DELETE "/trash/$spare" | Out-Null
    }

    $server = Get-Server
    $again = Invoke-Script start '-NoBrowser'
    Assert-That 'starting twice keeps the one that is running' ($again.Worked -and $again.Text -match 'already running' -and (Get-Server).Id -eq $server.Id)
    $update = Invoke-Script update
    Assert-That 'it does not update while it is running' (-not $update.Worked -and $update.Text -match 'Stop it before')

    $database = Get-Database
    docker stop $database | Out-Null
    Assert-That 'without the database it says so' ((Get-Status).detail -eq 'The database is not responding.')
    docker start $database | Out-Null
    $deadline = (Get-Date).AddSeconds(90)
    while (-not ((Get-Text '/api/v1/status') -match '"starts"') -and (Get-Date) -lt $deadline) { Start-Sleep -Milliseconds 500 }
    Assert-That 'it recovers by itself when the database is back' ((Get-Text '/api/v1/status') -match '"starts"')

    # As if something in this PC had closed it. Whoever opens the server cannot be listened to, because it would never end.
    Stop-Process -Id $server.Id -Force
    $server.WaitForExit()
    cmd /c "`"$(Join-Path $PSScriptRoot 'watch.cmd')`" $port `"$TavernaHome`" $Instance >nul 2>&1"
    $fall = @((Invoke-Api $dm GET '/status/details').falls)
    Assert-That 'if it closes by itself, what looks after it opens it again and says so' ((Get-Status).starts -eq 2 -and $fall.Count -eq 1 -and (Get-Content $env:TAVERNA_NOTICES -Raw) -match 'ya est')
    $server = Get-Server
    foreach ($seat in $table, $desk) { $seat.Dispose() }
    $table = Open-Table $player $campaign.id
    Assert-That 'the player goes back to the table' (Test-News $table '"type":"PEOPLE"')

    $stopping = Start-Script stop
    Assert-That 'whoever is inside knows that it is going to close' (Test-News $table '"type":"CLOSING"')
    $table.Dispose()
    $stop = Wait-Script $stopping
    Assert-That 'stop closes the server and the database' ($stop.Worked -and $server.HasExited -and -not (Get-Database))
    Assert-That 'the server had time to finish what it was doing' ((Get-Content $LogFile -Raw) -match 'graceful shutdown')

    Remove-Item $PasswordFile
    docker kill $mailServer | Out-Null
    Add-Content $SettingsFile 'LOCAL_NETWORK=true'
    $restart = Invoke-Script start '-NoBrowser'
    Assert-That 'it starts again, even without the password of the database and with the mail server down' $restart.Worked
    Assert-That 'the data is still there' ((Get-Status).starts -eq 3)
    Assert-That 'nobody has to sign in again' (@(Invoke-Api $player GET '/campaigns')[0].name -eq 'La sombra del faro')
    $image = (Invoke-Api $player GET "/campaigns/$($campaign.id)/maps/$map").image
    $answer = Invoke-WebRequest "http://localhost:$port/api/v1/images/$image" -WebSession $player.Browser -UseBasicParsing
    Assert-That 'the map is still on the table, with its image' ($answer.Headers['Content-Type'] -eq 'image/png' -and $answer.RawContentLength -gt 100)
    $seen = Invoke-Api $dm GET "/campaigns/$address"
    $trasgo, $guard = $goblin, $arrival | ForEach-Object { $id = "$_"; $seen.tokens | Where-Object id -eq $id }
    Assert-That 'the combat goes on where it was' ($seen.combat.round -eq 1 -and $trasgo.creature.health.current -eq 3)
    Assert-That 'the dragon is still there, with what it can only do a few times' (@($guard.creature.sheet.secrets.nature.powers).Count -ge 1)
    $fighter = Invoke-Api $player GET "$story/heroes/$hero"
    Assert-That 'and so is the fighter, with their sheet' ($fighter.classes[0].level -eq 1 -and $fighter.whole.numbers.armorClass.total -eq 16)
    $page = (Invoke-Api $player GET "$story/pages/$scene").page
    Assert-That 'the scene is still on the screen, with what was shown and nothing else' ((Invoke-Api $player GET "$story/story").stage.scene -eq $scene -and $page.pieces.Count -eq 1 -and $page.pieces[0].text -eq 'La puerta se abre')
    $atlas = @(Invoke-Api $player GET "$story/atlas" | ForEach-Object { $_ })[0]
    $land = Invoke-WebRequest "http://localhost:$port/api/v1$story/atlas/$world/pieces/0/0" -WebSession $player.Browser -UseBasicParsing
    Assert-That 'the group is where it was on the map of the world, and the lands are still there' ($atlas.banner.place -eq $harbour -and $land.RawContentLength -gt 100)
    $invitation = Invoke-Api $dm POST "/campaigns/$($campaign.id)/invitation" @{ days = 1; people = 1 }
    $late = New-Person 'late@example.com'
    $refusal = Get-Refusal { Invoke-Api $late POST '/sign-ups' @{ email = $late.Email; invitation = ($invitation.link -split '#')[1] } }
    Assert-That 'only the new accounts have to wait for the mail server' ($refusal -match 'MAIL_NOT_SENT')
    Assert-That 'the password of the mail is not in the settings nor in the logs' (-not (Get-ChildItem $ConfigDir, $LogDir | Select-String $mailPassword -SimpleMatch))
    if ($network) {
        Assert-That 'with the local network allowed, other devices can open it' ((Test-Network) -and $restart.Text.Contains("http://${network}:$port"))
        Assert-That 'and the invitations lead to this PC' $invitation.link.StartsWith("http://${network}:$port/unirse#")
    }
    Assert-That 'and stops again' (Invoke-Script stop).Worked

    # From here on it does not send messages, as when somebody has just installed it.
    Set-Setting MAIL_HOST ''
    $env:TAVERNA_TAILSCALE = New-Tailscale
    $outside = 'https://taverna.pretend.ts.net'
    $ready = Invoke-Script internet 'on -Yes -NoBrowser'
    Assert-That "it says where to sign in and where to allow it, and gets its address on the Internet`n$($ready.Text)" ($ready.Worked -and $ready.Text -match 'com/a/sign-in' -and $ready.Text -match 'com/f/funnel' -and $ready.Text.Contains($outside))
    Assert-That 'but it does not open anything until Taverna starts' (-not (Get-Door))
    $open = Invoke-Script start '-NoBrowser'
    Assert-That 'now it starts open to the Internet' ($open.Worked -and $open.Text.Contains($outside) -and (Get-Door) -match "funnel --bg .*http://127\.0\.0\.1:$port$")
    $link = (Invoke-Api $dm POST "/campaigns/$($campaign.id)/invitation" @{ days = 1; people = 1 }).link
    Assert-That 'the invitations lead there' $link.StartsWith("$outside/unirse#")
    $visit = (curl.exe --silent --include --max-time 15 --header 'X-Forwarded-For: 203.0.113.7' --header 'X-Forwarded-Proto: https' "http://localhost:$port/api/v1/session") -join "`n"
    Assert-That 'and whoever comes from there only gets cookies with encryption' ($visit -match 'XSRF-TOKEN=[^\n]+Secure' -and $visit -match 'Strict-Transport-Security')
    $secret = ($link -split '#')[1]
    $guest = New-Person 'guest@example.com'
    $first = Invoke-Api $guest POST '/sign-ups' @{ email = $guest.Email; invitation = $secret }
    Invoke-Api $guest POST '/accounts' @{ secret = $first.secret; invitation = $secret; name = 'Elvira'; password = $guest.Password } | Out-Null
    Assert-That 'without a mail account, whoever has an invitation gets in at once' (Invoke-Api $guest GET '/session').account.name.Equals('Elvira')
    $lost = Invoke-Script recover "-NoCopy -Email $($guest.Email.ToUpper())"
    $new = [guid]::NewGuid().ToString()
    Assert-That 'and this PC makes a link for a lost password' ($lost.Worked -and $lost.Text -match "$([regex]::Escape($outside))/contrasena#([\w-]{43})\s")
    Invoke-Api $guest POST '/password-resets/completion' @{ secret = $Matches[1]; password = $new } | Out-Null
    $again = New-Person $guest.Email
    Invoke-Api $again POST '/session' @{ email = $guest.Email; password = $new } | Out-Null
    Assert-That 'which works' (Invoke-Api $again GET '/session').account.name.Equals('Elvira')
    Assert-That 'and nobody gets one without an account' (-not (Invoke-Script recover "-NoCopy -Email nobody@example.com' or 'a'='a").Worked)
    Assert-That 'stop closes the door too' ((Invoke-Script stop).Worked -and -not (Get-Door))

    # Somebody deletes everything and is sorry.
    $isReady = (Invoke-Script start '-NoBrowser').Worked
    Invoke-Api $dm DELETE "/campaigns/$($campaign.id)" | Out-Null
    Invoke-Api $dm DELETE "/trash/$($campaign.id)" | Out-Null
    Remove-Item $CopiesDir -Recurse -Force
    $back = Invoke-Script restore "-Copy $($copy.id) -Yes -NoBrowser"
    Assert-That "with the copy that was somewhere else, everything goes back to how it was`n$($back.Text)" ($isReady -and $back.Worked)
    Assert-That 'the sessions are not in the copies, so everybody signs in again' (-not (Invoke-Api $dm GET '/session').PSObject.Properties['account'])
    Invoke-Api $dm POST '/session' @{ email = $dm.Email; password = $dm.Password } | Out-Null
    $image = (Invoke-Api $dm GET "/campaigns/$($campaign.id)/maps/$map").image
    $answer = Invoke-WebRequest "http://localhost:$port/api/v1/images/$image" -WebSession $dm.Browser -UseBasicParsing
    Assert-That 'the campaign is there, with its images' ($answer.RawContentLength -gt 100 -and (Invoke-Api $dm GET "$story/heroes").heroes[0].whole.numbers.armorClass.total -eq 16)
    Assert-That 'and what there was before going back is in another copy' (@((Invoke-Api $dm GET '/copies').copies.reason) -contains 'RESTORE')
    Assert-That 'it stops' (Invoke-Script stop).Worked
    Assert-That 'and it can go back to being only for this PC' ((Invoke-Script internet 'off').Worked -and (Get-Settings).INTERNET -eq 'false')

    $listener = New-Object Net.Sockets.TcpListener ([Net.IPAddress]::Loopback), $port
    $listener.Start()
    $busy = Invoke-Script start '-NoBrowser'
    Assert-That 'a busy port is explained' (-not $busy.Worked -and $busy.Text -match "Port $port is already used by powershell" -and -not (Get-Database))
} catch {
    $problem = $_.Exception.Message
} finally {
    if ($listener) { $listener.Stop() }
    foreach ($seat in $table, $desk) { if ($seat) { $seat.Dispose() } }
    Stop-Server
    cmd /c "docker rm --force $mailServer >nul 2>&1"
    # Only the data of this test: its project has a name of its own.
    if (Test-Path $PasswordFile) { Invoke-Compose @{ DB_PORT = $dbPort } @('down', '--volumes') }
    if (-not $problem) { $TavernaHome, $away | Where-Object { Test-Path $_ } | Remove-Item -Recurse -Force }
}
if ($problem) {
    Write-Host $problem -ForegroundColor Red
    Write-Host "What it left behind is in $TavernaHome"
    exit 1
}
Write-Host ('Everything works together. {0:n0} seconds.' -f $clock.Elapsed.TotalSeconds) -ForegroundColor Green
