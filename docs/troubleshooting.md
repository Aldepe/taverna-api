# Problems that already have a known cause

## The server takes 30 seconds to stop and then closes by force

**Cause.** Windows lets a program turn Ctrl+C off, and everything it opens inherits that. If the program that ran `start.ps1` had it off, the server never heard the request to close.

**Solution.** `Start-Server` turns Ctrl+C on again just before opening the server. `smoke-test.ps1` checks that the server closes by itself.

## "mvnw.cmd" is not recognized as a command

**Cause.** Some computers are configured not to look for programs in the current folder (the variable `NoDefaultCurrentDirectoryInExePath`).

**Solution.** The scripts call it as `.\mvnw.cmd`.

## The password of the database got lost

**Cause.** `config\db-password.txt` was deleted, or came from another copy.

**Solution.** Delete the file if it is still there and start Taverna: it creates another password and gives it to the database. The data is not affected.

## Windows says that there is no copy

**Cause.** «Cómo va Taverna» says which one of the two it is. Either the copy could not be made, and below it there is what the script said, or it is only in this PC, because the folder of `COPIES_AWAY` was not there: a disk that is not connected, or OneDrive without any space left.

**Solution.** When what was missing is there again, it goes on by itself within an hour. To try it now, press «Hacer una copia ahora».

## Taverna opens again by itself

**Cause.** The task that looks after it thinks that it should be open. That happens when it was closed in another way than with `stop.bat`, such as from the Task Manager.

**Solution.** Close it with `stop.bat`. If it should never open by itself, write `WATCH=false` in the settings and open it once more: the task goes away.

## Nobody can open «Cómo va Taverna»

**Cause.** It is only for the account that looks after Taverna, which is the first one that was made in it. If that person has deleted it, there is none.

**Solution.** Open `recover.bat` with your address. When nobody looks after Taverna, it asks whether you want to do it.

## A campaign came from a file, and its players are not in it

**Cause.** The file was saved by another Taverna, or somebody has changed it. A name inside of a file is not enough to put anybody in a campaign.

**Solution.** Invite them again. When they are in, the DM gives each one their character in «El grupo».

## The messages stop arriving

**Cause.** With Gmail, changing the password of the account [cancels its app passwords](https://support.google.com/accounts/answer/185833). `taverna.log` says `Refused: MAIL_NOT_SENT` and what the mail server answered.

**Solution.** Create another app password and write it in `mail.bat`, or tell it to stop sending messages. Then stop Taverna and start it again. The accounts, the sessions and the campaigns are not affected.

## Google does not let me create the app password

**Cause.** It needs the verification in two steps. Google [does not offer it](https://support.google.com/accounts/answer/185833) to the accounts of a company or a school, to the ones that only use security keys for the second step, nor to the ones with Advanced Protection.

**Solution.** Leave it. Taverna works without a mail account: an invitation is enough, and `recover.bat` makes the links for a lost password.

## The table says that this browser cannot draw the map

**Cause.** The map is drawn by the graphics card, and the browser is not using it. In Edge and in Chrome that happens with the setting "Use graphics acceleration when available" turned off, or with a very old driver.

**Solution.** Turn that setting on, in the section System, and open the browser again. The page `edge://gpu` or `chrome://gpu` has to say that WebGL is accelerated.

## An invitation does not open in another device

**Cause.** With `INTERNET=false` and `LOCAL_NETWORK=false` the links lead to `localhost`, which in each device is that same device. With only the local network, they do not work outside the house, and the router can give this PC another address some day.

**Solution.** Open `internet.bat`, start Taverna again and copy the link again. The invitation is still the same, and only its address changes.

## Nobody can come in from the Internet

**Cause.** It depends on what they see:

| What they see | What happens |
|---|---|
| The browser does not find the address | It is new, and it can take ten minutes. Or Taverna is stopped, or Tailscale is closed in this PC |
| Bad gateway, or error 502 | Tailscale is open and Taverna is not. The PC may have been turned off without `stop.bat` |

**Solution.** Look at what `start.bat` says. If Tailscale is not ready, `internet.bat` opens the page that is needed. Every six months it asks to sign in again.

## The web could not be built, and its log says EPERM

**Cause.** The windows of `dev.bat` are open. When a new version needs other libraries, npm has to replace files that the development web is using, and Windows does not allow it.

**Solution.** Close those two windows and run `update.bat` again. What was installed keeps working meanwhile.
