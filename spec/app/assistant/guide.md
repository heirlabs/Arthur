# Help at my level

How much Heir does for the owner in a task, from nothing to doing the
clicking, and what it never does at any level.

## Story: Help me at the level I want

> As the owner, I want to choose how much Heir does for me, to lower it
> with one tap, and to keep signing in and paying for myself, so that Heir
> helps without taking over.

### Help is one of three levels, and only the owner raises it

The levels are: Alone (Heir stays out of the way), Show (Heir marks the one
thing to look at) and Do (Heir fills, scrolls and opens inside a lease the
owner granted, as [External app control](../control/index.md) says).

```quint
type Level = Alone | Show | Do
type Who = Owner | Agent | Phone

pure def rank(l: Level): int =
  match l {
    | Alone => 0
    | Show => 1
    | Do => 2
  }

pure def canRaise(from: Level, target: Level, by: Who): bool = by == Owner and rank(target) > rank(from)

pure def lawOnlyTheOwnerRaises(from: Level, target: Level, by: Who): bool =
  canRaise(from, target, by) implies by == Owner

pure def lawTheAgentNeverRaises(from: Level, target: Level): bool = not(canRaise(from, target, Agent))
```

### One tap lowers help to Alone at once

The owner's tap on Stop, or on the mark of Heir, puts help at Alone and
stops anything Heir was doing. Nothing the agent asks undoes it.

```quint
pure def canLower(by: Who): bool = by == Owner

pure def lowered(l: Level, by: Who): Level = if (canLower(by)) Alone else l

pure def lawALoweringAlwaysWorks(l: Level): bool = lowered(l, Owner) == Alone

pure def lawTheAgentCannotKeepHelpUp(l: Level): bool = lowered(l, Agent) == l
```

### Signing in and paying are always the owner's, at every level

```quint
type Step = Look | Tap | Type | Pay | SignIn

pure def ownerOnly(s: Step): bool = s == Pay or s == SignIn

pure def mayDoStep(l: Level, s: Step): bool = l == Do and not(ownerOnly(s))

pure def lawPayAndSignInAreNeverDone(l: Level): bool =
  not(mayDoStep(l, Pay)) and not(mayDoStep(l, SignIn))
```

### A mark shows the one thing to look at, one at a time, and never over a protected screen

```quint
type Mark = { on: bool, target: int }

pure def canMark(l: Level, protectedScreen: bool): bool = (l == Show or l == Do) and not(protectedScreen)

pure def markTarget(m: Mark, target: int): Mark = { on: true, target: target }

pure def clearMark(m: Mark): Mark = { ...m, on: false }

pure def lawOneMarkAtATime(first: int, second: int): bool =
  markTarget(markTarget({ on: false, target: 0 }, first), second).target == second

pure def lawNoMarkOnAProtectedScreen(l: Level): bool = not(canMark(l, true))

pure def lawAloneNeverMarks(protectedScreen: bool): bool = not(canMark(Alone, protectedScreen))
```
