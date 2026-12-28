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
