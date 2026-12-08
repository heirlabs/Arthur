# Everyday errands

Paying a bill, booking an appointment, asking for a refill and booking a
ride, done with the owner one question at a time. Heir asks, the owner
answers with a word, and every step that moves money or signs in stays the
owner's ([Help at my level](./guide.md)).

## Story: Finish an errand with me

> As the owner, I want Heir to ask me one simple question at a time and to
> wait for my answer, so that nothing is done that I did not agree to.

### An errand is a bill, an appointment, a refill or a ride, and each ends in a result the owner can read

```quint
type Errand = Bill | Appointment | Refill | Ride
type Task = Running | Paused | Finished | Dropped

pure def needsOwnerStep(e: Errand): bool = e == Bill or e == Ride
```

### Only one question is open at a time, and it can be answered Yes, No or Later

```quint
type Answer = Yes | No | Later
type Question = { open: bool, shown: int }

pure def canAsk(q: Question): bool = not(q.open)

pure def ask(q: Question, what: int): Question = { open: true, shown: what }

pure def canAnswer(q: Question, latest: int): bool = q.open and q.shown == latest

pure def answer(q: Question, a: Answer): Question = { ...q, open: false }

pure def lawOneQuestionAtATime(shown: int): bool =
  not(canAsk({ open: true, shown: shown }))

pure def lawAnAnswerOnlyCoversWhatWasShown(shown: int, latest: int): bool =
  canAnswer({ open: true, shown: shown }, latest) implies shown == latest
```

### Silence is never a Yes: an errand the owner left waits as Paused and is offered back once

```quint
pure def leave(t: Task): Task = if (t == Running) Paused else t

pure def canResume(t: Task, yes: bool): bool = t == Paused and yes

pure def resume(t: Task, yes: bool): Task = Running

pure def lawAPausedErrandNeverResumesWithoutAYes(t: Task): bool =
  not(canResume(t, false))

pure def lawLeavingNeverFinishes(t: Task): bool = leave(t) != Finished or t == Finished
```

### A payment for an errand is one the owner decides themselves, after a review of its exact terms

The wallet already holds this for transfers
([Transfer](../wallet/transfer.md)); an errand's payment on a website stops
for the owner as [External app control](../control/index.md) says.

```quint
pure def heirPaysByItself(e: Errand): bool = false

pure def lawHeirNeverPaysByItself(e: Errand): bool = not(heirPaysByItself(e))
```
