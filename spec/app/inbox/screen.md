# Screening my mail for scams

Heir may point out a message that looks like a scam, and suggest moving it
to Trash. Heir never moves it itself: the owner's tap moves it, through
[Operations](./sending.md) with its review, Undo and Restore, under the
owner's switch for Gmail changes ([Agent access to Google](../account/access.md)).

## Story: Set aside a message that looks like a scam

> As the owner, I want Heir to point out mail that looks like a scam, to
> suggest moving it out of my way, and to let me decide and bring it back,
> so that I am not tricked.

### Heir suggests moving a message to Trash only when the owner turned screening on and the message looks like a scam

When screening is off, a message that looks like a scam is only pointed
out. A message Heir is not sure about is pointed out, never suggested for
Trash.

```quint
type Verdict = Fine | LooksLikeScam | NotSure
type Advice = Leave | SuggestTrash | TellOwner

pure def advise(screening: bool, v: Verdict): Advice =
  if (screening)
    (match v { | LooksLikeScam => SuggestTrash | NotSure => TellOwner | Fine => Leave })
  else if (v == LooksLikeScam) TellOwner
  else Leave

pure def lawNothingIsSuggestedWithoutScreening(v: Verdict): bool =
  advise(false, v) != SuggestTrash

pure def lawOnlyALikelyScamIsSuggested(screening: bool, v: Verdict): bool =
  advise(screening, v) == SuggestTrash implies v == LooksLikeScam
```

### Only the owner's tap moves a suggested message to Trash, and only while the switch for Gmail changes is on

The tap starts the move to Trash of [Operations](./sending.md), reviewed
and held for its Undo like any other. Heir's suggestion moves nothing.

```quint
type Mover = Owner | Agent

pure def canMoveSuggested(by: Mover, canChangeMail: bool, a: Advice): bool =
  by == Owner and canChangeMail and a == SuggestTrash

pure def lawTheAgentNeverMovesMail(canChangeMail: bool, a: Advice): bool =
  not(canMoveSuggested(Agent, canChangeMail, a))

pure def lawNoMoveWithoutTheSwitch(by: Mover, a: Advice): bool =
  not(canMoveSuggested(by, false, a))
```

### A message moved goes to Trash, never deleted for good, and the owner can restore it

Gmail keeps a message in Trash for thirty days, as
[Operations](./sending.md) shows with its Undo and Restore.

```quint
type Place = Inbox | Trash | Gone

pure def moveToTrash(p: Place): Place = Trash

pure def canRestore(p: Place): bool = p == Trash

pure def lawAMoveNeverDeletes(p: Place): bool = moveToTrash(p) == Trash and canRestore(moveToTrash(p))
```

### Heir never opens a link or an attachment of a message it screens, and says it only "looks like" a scam

```quint
type Part = Text | Link | Attachment

pure def mayOpenWhileScreening(part: Part): bool = part == Text

pure def lawLinksAndAttachmentsStayClosed(part: Part): bool =
  mayOpenWhileScreening(part) implies part == Text
```
