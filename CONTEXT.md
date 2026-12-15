# Heartfelt

A private prayer book. Prayers are written by one person, prayed through in sessions, and recorded when answered. Nobody but the owner can read them.

## Language

**Prayer**:
A single request the owner keeps, with a title and a body.
_Avoid_: Request, entry, note

**Tag**:
A coloured label the owner puts on prayers to group them by theme.
_Avoid_: Category, label

**Set**:
A named, ordered collection of prayers the owner chooses to pray together.
_Avoid_: List, folder, playlist

**Answered**:
A prayer the owner has marked as answered, with an optional note on how.
_Avoid_: Done, completed, resolved

**Archived**:
A prayer put away without being answered; kept but not prayed.
_Avoid_: Deleted, hidden

**Prayer session**:
One pass through a chosen group of prayers (all, a Set, or a Tag), either in order or shuffled.
_Avoid_: Session on its own, which also means a login

**Login session**:
The signed-in state of a device. Always say "login session" so it is not confused with a Prayer session.
_Avoid_: Session on its own

**Today's reading**:
The verse of the day and, optionally, the day's lectionary reading, shown for the current date.
_Avoid_: Daily devotion

**Account key**:
The secret that unlocks all of the owner's prayers. It is never held by the server in usable form.
_Avoid_: Password (the password protects the Account key, it is not the key)

**Recovery phrase**:
The twelve words shown once at signup that can unlock the Account key if the password is lost.

**Spoken session**:
A Prayer session read aloud, prayer by prayer, over quiet music, for use where the screen cannot be read, such as in a car.
_Avoid_: Audio mode

**Advancing**:
How a Spoken session moves between prayers. While playing it advances by itself after a pause; while paused, next and previous only move the place, and nothing is spoken until play. There is no setting for this.

## Relationships

- A **Prayer** has any number of **Tags** and belongs to any number of **Sets**.
- A **Prayer session** draws from all prayers, one **Set**, or one **Tag**; **Answered** and **Archived** prayers are not prayed.
- A **Spoken session** is a **Prayer session** with a voice and **Advancing**.
