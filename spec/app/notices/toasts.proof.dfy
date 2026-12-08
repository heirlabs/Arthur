lemma NonNegQuotient(a: int, b: int)
  requires a >= 0 && b > 0
  ensures quotient_app__notices__toasts(a, b) == a / b
{
  reveal quotient_app__notices__toasts;
}

lemma ScaleKeepsOrder(hi: int, lo: int, scale: int)
  requires hi >= lo >= 0 && scale >= 0
  ensures hi * scale >= lo * scale >= 0
  ensures quotient_app__notices__toasts(hi * scale, 100) >= quotient_app__notices__toasts(lo * scale, 100)
{
  assert (hi - lo) * scale >= 0;
  assert hi * scale - lo * scale == (hi - lo) * scale;
  NonNegQuotient(hi * scale, 100);
  NonNegQuotient(lo * scale, 100);
  assert (hi * scale) / 100 >= (lo * scale) / 100;
}

lemma lawUndoStaysLonger_ensures(chars: int, scale: int)
  ensures (lawUndoStaysLonger(chars, scale) == true)
{
  if scale >= 100 {
    var reading := (chars * 50) + 500;
    var capped := if reading > 12000 then 12000 else reading;
    var hi := if capped > 10000 then capped else 10000;
    var lo := if capped > 1900 then capped else 1900;
    ScaleKeepsOrder(hi, lo, scale);
    ScaleKeepsOrder(hi, 10000, scale);
    ScaleKeepsOrder(scale, 100, 10000);
    assert duration(chars, true, scale) == quotient_app__notices__toasts(hi * scale, 100);
    assert duration(chars, false, scale) == quotient_app__notices__toasts(lo * scale, 100);
    NonNegQuotient(1000000, 100);
    assert quotient_app__notices__toasts(1000000, 100) == 10000;
  }
}

lemma RetractKeepsTheRest(s: Toasts, area: string, about: int)
  ensures !(s.showing && offers(s.current, area, about)) ==> retract(s, area, about) == s.(undos := ProofLib.Filter((t: Toast) => !(offers(t, area, about)), s.undos))
{
}

lemma retract_ensures(s: Toasts, area: string, about: int)
  ensures (inv(s) ==> canRetract(s, area, about) ==> alwaysTheScaleNeverShortens(retract(s, area, about)))
  ensures (inv(s) ==> canRetract(s, area, about) ==> alwaysAToastStaysItsTime(retract(s, area, about)))
  ensures (inv(s) ==> canRetract(s, area, about) ==> alwaysOnlyBehindAnUndoToastsWait(retract(s, area, about)))
  ensures (inv(s) ==> canRetract(s, area, about) ==> alwaysToastsAreNumbered(retract(s, area, about)))
  ensures (inv(s) ==> canRetract(s, area, about) ==> alwaysAToastIsShownOnTop(retract(s, area, about)))
  ensures (inv(s) ==> canRetract(s, area, about) ==> alwaysFewNoticesAreKept(retract(s, area, about)))
  ensures (inv(s) ==> canRetract(s, area, about) ==> stepAToastGoesOnlyInItsTime(s, "retract", retract(s, area, about)))
  ensures (inv(s) ==> canRetract(s, area, about) ==> stepNoToastIsRefused(s, "retract", retract(s, area, about)))
  ensures (inv(s) ==> canRetract(s, area, about) ==> stepAnUndoIsNeverPushedAside(s, "retract", retract(s, area, about)))
  ensures (inv(s) ==> canRetract(s, area, about) ==> stepUndoIsPassedOnOnce(s, "retract", retract(s, area, about), []))
  ensures (inv(s) ==> canRetract(s, area, about) ==> stepAKeptNoticeLeavesOnlyWhenDismissedOrPushedOut(s, "retract", retract(s, area, about)))
{
  if inv(s) && canRetract(s, area, about) && s.showing && offers(s.current, area, about) {
    FollowingShowsInItsTime(s);
  }
  if inv(s) && canRetract(s, area, about) && !(s.showing && offers(s.current, area, about)) {
    RetractKeepsTheRest(s, area, about);
    var p := (t: Toast) => !(offers(t, area, about));
    var after := retract(s, area, about);
    assert after.undos == ProofLib.Filter(p, s.undos);
    forall t | t in after.undos ensures t in s.undos {
      ProofLib.FilterMember(p, s.undos, t);
    }
    if |s.undos| == 0 {
      ProofLib.FilterNil(p, s.undos);
    }
  }
}

lemma FilterNeverGrows<T>(p: T -> bool, xs: seq<T>)
  ensures |ProofLib.Filter(p, xs)| <= |xs|
{
  if |xs| > 0 {
    FilterNeverGrows(p, xs[1..]);
  }
}

lemma dismiss_ensures(s: Toasts, area: string, about: int)
  ensures (inv(s) ==> canDismiss(s, area, about) ==> alwaysTheScaleNeverShortens(dismiss(s, area, about)))
  ensures (inv(s) ==> canDismiss(s, area, about) ==> alwaysAToastStaysItsTime(dismiss(s, area, about)))
  ensures (inv(s) ==> canDismiss(s, area, about) ==> alwaysOnlyBehindAnUndoToastsWait(dismiss(s, area, about)))
  ensures (inv(s) ==> canDismiss(s, area, about) ==> alwaysToastsAreNumbered(dismiss(s, area, about)))
  ensures (inv(s) ==> canDismiss(s, area, about) ==> alwaysAToastIsShownOnTop(dismiss(s, area, about)))
  ensures (inv(s) ==> canDismiss(s, area, about) ==> alwaysFewNoticesAreKept(dismiss(s, area, about)))
  ensures (inv(s) ==> canDismiss(s, area, about) ==> stepAToastGoesOnlyInItsTime(s, "dismiss", dismiss(s, area, about)))
  ensures (inv(s) ==> canDismiss(s, area, about) ==> stepNoToastIsRefused(s, "dismiss", dismiss(s, area, about)))
  ensures (inv(s) ==> canDismiss(s, area, about) ==> stepAnUndoIsNeverPushedAside(s, "dismiss", dismiss(s, area, about)))
  ensures (inv(s) ==> canDismiss(s, area, about) ==> stepUndoIsPassedOnOnce(s, "dismiss", dismiss(s, area, about), []))
  ensures (inv(s) ==> canDismiss(s, area, about) ==> stepAKeptNoticeLeavesOnlyWhenDismissedOrPushedOut(s, "dismiss", dismiss(s, area, about)))
{
  if inv(s) && canDismiss(s, area, about) {
    var target := Kept(area := area, about := about);
    var p := (k: Kept) => (k != target);
    var after := dismiss(s, area, about);
    assert after.kept == ProofLib.Filter(p, s.kept);
    FilterNeverGrows(p, s.kept);
    forall k | k in after.kept ensures k in s.kept {
      ProofLib.FilterMember(p, s.kept, k);
    }
  }
}

lemma lawExtendedTimeoutsStayLonger_ensures(chars: int, undo: bool, scale: int)
  ensures (lawExtendedTimeoutsStayLonger(chars, undo, scale) == true)
{
  if scale >= 100 {
    var base := if undo then 10000 else 1900;
    var reading := (chars * 50) + 500;
    var capped := if reading > 12000 then 12000 else reading;
    var longest := if capped > base then capped else base;
    ScaleKeepsOrder(scale, 100, longest);
    assert longest * scale == scale * longest;
    assert duration(chars, undo, scale) == quotient_app__notices__toasts(longest * scale, 100);
    assert duration(chars, undo, 100) == quotient_app__notices__toasts(longest * 100, 100);
    NonNegQuotient(100 * longest, 100);
    assert quotient_app__notices__toasts(100 * longest, 100) == longest;
  }
}

// The toast `following` brings up is numbered, and a plain one is given at least the time it has at 100%.
lemma FollowingShowsInItsTime(s: Toasts)
  requires inv(s)
  ensures |s.undos| > 0 ==> s.undos[0].undo && s.undos[0].number > 0
  ensures s.next.number > 0 ==> duration(s.next.chars, false, s.scale) >= duration(s.next.chars, false, 100)
{
  if |s.undos| > 0 {
    assert s.undos[0] in s.undos;
  } else if s.next.number > 0 {
    lawExtendedTimeoutsStayLonger_ensures(s.next.chars, false, s.scale);
  }
}

lemma raise_ensures(s: Toasts, chars: int, undo: bool, area: string, about: int)
  ensures (inv(s) ==> canRaise(s, chars, undo, area, about) ==> alwaysTheScaleNeverShortens(raise(s, chars, undo, area, about)))
  ensures (inv(s) ==> canRaise(s, chars, undo, area, about) ==> alwaysAToastStaysItsTime(raise(s, chars, undo, area, about)))
  ensures (inv(s) ==> canRaise(s, chars, undo, area, about) ==> alwaysOnlyBehindAnUndoToastsWait(raise(s, chars, undo, area, about)))
  ensures (inv(s) ==> canRaise(s, chars, undo, area, about) ==> alwaysToastsAreNumbered(raise(s, chars, undo, area, about)))
  ensures (inv(s) ==> canRaise(s, chars, undo, area, about) ==> alwaysAToastIsShownOnTop(raise(s, chars, undo, area, about)))
  ensures (inv(s) ==> canRaise(s, chars, undo, area, about) ==> alwaysFewNoticesAreKept(raise(s, chars, undo, area, about)))
  ensures (inv(s) ==> canRaise(s, chars, undo, area, about) ==> stepAToastGoesOnlyInItsTime(s, "raise", raise(s, chars, undo, area, about)))
  ensures (inv(s) ==> canRaise(s, chars, undo, area, about) ==> stepNoToastIsRefused(s, "raise", raise(s, chars, undo, area, about)))
  ensures (inv(s) ==> canRaise(s, chars, undo, area, about) ==> stepAnUndoIsNeverPushedAside(s, "raise", raise(s, chars, undo, area, about)))
  ensures (inv(s) ==> canRaise(s, chars, undo, area, about) ==> stepUndoIsPassedOnOnce(s, "raise", raise(s, chars, undo, area, about), []))
  ensures (inv(s) ==> canRaise(s, chars, undo, area, about) ==> stepAKeptNoticeLeavesOnlyWhenDismissedOrPushedOut(s, "raise", raise(s, chars, undo, area, about)))
{
  lawExtendedTimeoutsStayLonger_ensures(chars, false, s.scale);
}

lemma started_ensures(s: Toasts)
  ensures (inv(s) ==> canStarted(s) ==> alwaysTheScaleNeverShortens(started(s)))
  ensures (inv(s) ==> canStarted(s) ==> alwaysAToastStaysItsTime(started(s)))
  ensures (inv(s) ==> canStarted(s) ==> alwaysOnlyBehindAnUndoToastsWait(started(s)))
  ensures (inv(s) ==> canStarted(s) ==> alwaysToastsAreNumbered(started(s)))
  ensures (inv(s) ==> canStarted(s) ==> alwaysAToastIsShownOnTop(started(s)))
  ensures (inv(s) ==> canStarted(s) ==> alwaysFewNoticesAreKept(started(s)))
  ensures (inv(s) ==> canStarted(s) ==> stepAToastGoesOnlyInItsTime(s, "started", started(s)))
  ensures (inv(s) ==> canStarted(s) ==> stepNoToastIsRefused(s, "started", started(s)))
  ensures (inv(s) ==> canStarted(s) ==> stepAnUndoIsNeverPushedAside(s, "started", started(s)))
  ensures (inv(s) ==> canStarted(s) ==> stepUndoIsPassedOnOnce(s, "started", started(s), []))
  ensures (inv(s) ==> canStarted(s) ==> stepAKeptNoticeLeavesOnlyWhenDismissedOrPushedOut(s, "started", started(s)))
{
  if inv(s) && canStarted(s) {
    FollowingShowsInItsTime(s);
  }
}
