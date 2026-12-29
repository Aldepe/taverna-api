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

## The messages stop arriving

**Cause.** With Gmail, changing the password of the account [cancels its app passwords](https://support.google.com/accounts/answer/185833). `taverna.log` says `Refused: MAIL_NOT_SENT` and what the mail server answered.

**Solution.** Create another app password, leave `MAIL_HOST` empty in `config\settings.txt` and start Taverna: it asks for the account again. The accounts, the sessions and the campaigns are not affected.

## The table says that this browser cannot draw the map

**Cause.** The map is drawn by the graphics card, and the browser is not using it. In Edge and in Chrome that happens with the setting "Use graphics acceleration when available" turned off, or with a very old driver.

**Solution.** Turn that setting on, in the section System, and open the browser again. The page `edge://gpu` or `chrome://gpu` has to say that WebGL is accelerated.

## An invitation does not open in another device

**Cause.** With `LOCAL_NETWORK=false` the links lead to `localhost`, which in each device is that same device. The other possibility is that the router has given this PC another address since the link was copied.

**Solution.** Allow the local network if it was closed, start Taverna again and copy the link again. The invitation is still the same, and only its address changes.

## The web could not be built, and its log says EPERM

**Cause.** The windows of `dev.bat` are open. When a new version needs other libraries, npm has to replace files that the development web is using, and Windows does not allow it.

**Solution.** Close those two windows and run `update.bat` again. What was installed keeps working meanwhile.
