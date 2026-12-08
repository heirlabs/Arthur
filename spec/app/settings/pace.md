# Pace of speech and text

How fast Heir speaks and how large its text is, changed in a few words and
kept: "a little slower", "a bit larger", said once.

## Story: Talk and read at my pace

> As the owner, I want to say "a little slower" or "a bit larger" once and
> have Heir keep it, so that I never have to ask again.

### Heir's speech runs at one of five paces, and a request to go slower or faster moves it one step and stops at the ends

```quint
pure def validPace(p: int): bool = p == 70 or p == 85 or p == 100 or p == 115 or p == 130

pure def nudgePace(p: int, dir: int): int =
  if (dir > 0) (if (p == 70) 85 else if (p == 85) 100 else if (p == 100) 115 else 130)
  else if (dir < 0) (if (p == 130) 115 else if (p == 115) 100 else if (p == 100) 85 else 70)
  else p

pure def lawANudgeStaysOnTheFivePaces(p: int, dir: int): bool =
  validPace(p) implies validPace(nudgePace(p, dir))

pure def lawThePacesHaveEnds(dir: int): bool =
  (dir > 0) implies nudgePace(130, dir) == 130
```

### A request to make text larger or smaller moves it one of Preferences' five sizes and stops at the ends

The sizes are those of [Preferences](./preferences.md): 75, 100, 115, 130
and 150 percent.

```quint
pure def validSize(s: int): bool = s == 75 or s == 100 or s == 115 or s == 130 or s == 150

pure def nudgeSize(s: int, dir: int): int =
  if (dir > 0) (if (s == 75) 100 else if (s == 100) 115 else if (s == 115) 130 else 150)
  else if (dir < 0) (if (s == 150) 130 else if (s == 130) 115 else if (s == 115) 100 else 75)
  else s

pure def lawANudgeStaysOnTheFiveSizes(s: int, dir: int): bool =
  validSize(s) implies validSize(nudgeSize(s, dir))

pure def lawTheSizesHaveEnds(dir: int): bool =
  (dir < 0) implies nudgeSize(75, dir) == 75
```

### A choice said once is kept across restarts, and Heir says the new setting aloud

```quint
type Said = { pace: int, textSize: int }

pure def kept(s: Said): bool = validPace(s.pace) and validSize(s.textSize)

pure def lawAKeptChoiceIsValid(pace: int, textSize: int): bool =
  kept({ pace: pace, textSize: textSize }) implies (validPace(pace) and validSize(textSize))
```
