# Android

The rows that open a page of Android's own settings, from the Settings page
that offers it ([Settings](./index.md)). Android starts the page or says
it could not; Heir says which.

## Story: Change what only Android can change

> As the owner, I want a row to take me to the right page of Android's
> settings, and to be told when it opened a different page or none.

### Each Android page is offered on the Settings page it belongs to

Android's settings home is offered on the first page, and the warning
that its microphone may still be on can open it from Privacy.
On a phone, General is the page for Wi-Fi, Bluetooth, mobile networks,
airplane mode, the screen lock, default apps, and system updates.
Heir shows the System update row there only when Android reports that
a system package provides the updater. Display offers Android's display and
brightness; Sound its sound and Do Not Disturb; Battery the battery saver;
the Phone page default apps. Notifications offers Heir's alerts, each of
its channels and notification access.
App permissions sends Camera, Microphone, Location and Calendar to
Android's settings for Heir. Photos opens photo access and Files opens
all-files access. On Heir's own image every one of them and notification
access are already on, and these pages are where the owner turns one off;
the battery exemption is on too, and Android shows it as not changeable.
Notifications opens Heir's Notifications page.
Network offers Android's Internet panel and its Wi-Fi page;
Carrier & SIM setup offers About phone, mobile networks, the SIMs, the
access point names and default apps; the Calendar page Heir's
permissions. Developer offers Android's developer options; About phone
is on Carrier & SIM setup, not on About, as in Heir's earlier build.
The [Passwords](../passwords/index.md) page opens Android's confirmation
to use Heir for autofill.

```quint
import index as I from "./index"
import read as R from "../../kit/read"
import timed as T from "./timed"

type Target = AndroidHome | AccountsSync | WifiNetworks | BluetoothDevices | MobileNetworks | AirplaneMode | ScreenLock | DefaultApps | SystemUpdate | PasswordAutofill | DisplaySettings | Brightness | SoundSettings | DoNotDisturb | BatterySaver | HeirAlerts | AlertChannel | NotificationAccess | AppPermissions | PhotoPermissions | AllFilesAccess | LocationSettings | InternetPanel | SimCards | AccessPointNames | AboutPhone | DeveloperOptions

pure def offers(page: I::Page, target: Target): bool =
  if (page == I::Top or page == I::Privacy) target == AndroidHome
  else if (page == I::General)
    target == WifiNetworks or target == BluetoothDevices or target == MobileNetworks or target == AirplaneMode
      or target == ScreenLock or target == DefaultApps or target == SystemUpdate
  else if (page == I::Display) target == DisplaySettings or target == Brightness
  else if (page == I::Sound) target == SoundSettings or target == DoNotDisturb
  else if (page == I::Battery) target == BatterySaver
  else if (page == I::PhonePage) target == DefaultApps
  else if (page == I::Notifications or page == I::PrivacyNotifications) target == HeirAlerts or target == AlertChannel or target == NotificationAccess
  else if (page == I::Permissions) target == AppPermissions or target == PhotoPermissions or target == AllFilesAccess
  else if (page == I::NetworkPage) target == InternetPanel or target == WifiNetworks
  else if (page == I::CarrierPage)
    target == AboutPhone or target == MobileNetworks or target == SimCards or target == AccessPointNames or target == DefaultApps
  else if (page == I::CalendarApp) target == AppPermissions
  else if (I::passwordPage(page)) target == PasswordAutofill
  else if (page == I::Developer) target == DeveloperOptions
  else false
```

### Heir's alert, permission and photo pages open for Heir itself, never for another app, and a channel's page names its channel

```quint
type Scope = HeirsOwn | WholePhone

pure def aboutHeir(target: Target): bool =
  target == HeirAlerts or target == AlertChannel or target == AppPermissions or target == PhotoPermissions
    or target == AllFilesAccess or target == PasswordAutofill

pure def scopeOf(target: Target): Scope = if (aboutHeir(target)) HeirsOwn else WholePhone

pure def namesItsChannel(target: Target, channel: str): bool = (target == AlertChannel) == (channel != "")
```

### Android holds the last start of one of its pages, and what Heir said about it

Nothing here outlives Heir.

```quint
type Told = Silent | SaidNearby | SaidUnavailable | SaidNoAnswer
type Android = { start: T::Timed, target: Target, channel: str, told: Told }

type Effect = OpenAndroid({ target: Target, channel: str, scope: Scope, start: int })
type Started = { state: Android, out: List[Effect] }

pure val initial: Android = { start: T::unasked, target: AndroidHome, channel: "", told: Silent }
```

### One start of an Android page is in flight at a time, from the page that offers it

A start has ten seconds to be answered.

```quint
pure val startLimit = 10000
pure val atValues = Set(0, 4000, 20000)
pure val channelValues = Set("", "reminders")

pure def canHandOff(s: Android, page: I::Page, target: Target, channel: str, at: int): bool =
  offers(page, target) and namesItsChannel(target, channel) and not(T::busy(s.start))

pure def handOff(s: Android, page: I::Page, target: Target, channel: str, at: int): Started =
  val asking = T::ask(s.start, at, startLimit)
  {
    state: { ...s, start: asking, target: target, channel: channel, told: Silent },
    out: List(OpenAndroid({ target: target, channel: channel, scope: scopeOf(target), start: asking.read.ticket })),
  }
```

### Android says whether it opened that page, a nearby one, or none

Mobile networks, airplane mode, Do Not Disturb, screen lock, SIM cards, access point names, and the password autofill picker may open a related Android page. Heir says so when a nearby page opened, and says unavailable when none did.

```quint
type Opened = Exactly | Nearby | NotAtAll

pure val startValues = Set(1, 2, 3)

pure def hasNearby(target: Target): bool = target == MobileNetworks or target == AirplaneMode or target == DoNotDisturb or target == ScreenLock or target == SimCards or target == AccessPointNames or target == PasswordAutofill

pure def canAndroidAnswered(s: Android, start: int, opened: Opened): bool =
  T::canAnswer(s.start, start) and (opened == Nearby implies hasNearby(s.target))

pure def androidAnswered(s: Android, start: int, opened: Opened): Android =
  {
    ...s, start: T::answer(s.start, opened != NotAtAll),
    told: if (opened == Nearby) SaidNearby else if (opened == NotAtAll) SaidUnavailable else Silent,
  }
```

### A start not answered within ten seconds is given up, Heir says Android did not answer, and the owner may try again

Its answer, if it comes later, is refused.

```quint
pure val nowValues = Set(0, 4000, 20000, 40000)

pure def canGiveUpOnAndroid(s: Android, now: int): bool = T::canGiveUp(s.start, now)

pure def giveUpOnAndroid(s: Android, now: int): Android = { ...s, start: T::answer(s.start, false), told: SaidNoAnswer }
```

### Every start of an Android page ends, answered or given up

```quint
pure def leadsToAStartEnds(s: Android, later: Android): bool = T::busy(s.start) implies not(T::busy(later.start))

pure val fair_giveUpOnAndroid = "weak"
```

### Heir says a nearby page opened only when Android said so, for a page that has one, and unavailable or no answer only for a start that failed

```quint
pure def alwaysHeirSaysWhatAndroidSaid(s: Android): bool =
  (s.told == SaidNearby implies (s.start.read.status == R::Loaded and hasNearby(s.target)))
    and ((s.told == SaidUnavailable or s.told == SaidNoAnswer) implies s.start.read.status == R::Failed)
    and (T::busy(s.start) implies s.told == Silent)
    and namesItsChannel(s.target, s.channel)
```

### Android is asked to open a page only by its row, alone, for Heir itself when the page is about Heir, and never while another start is in flight

```quint
pure def isOpenAndroid(e: Effect): bool = match e { | OpenAndroid(o) => true | _ => false }

pure def stepOneAndroidStartAtATime(before: Android, via: str, after: Android, out: List[Effect]): bool =
  if (out.some(e => isOpenAndroid(e)))
    via == "handOff" and not(T::busy(before.start)) and out.length() == 1
      and out.every(e => match e {
        | OpenAndroid(o) => o.target == after.target and o.start == after.start.read.ticket
            and (aboutHeir(o.target) implies o.scope == HeirsOwn) and namesItsChannel(o.target, o.channel)
        | _ => false
      })
  else after.start.read.ticket == before.start.read.ticket
```

### Android can open a nearby page

```quint
pure def sometimesANearbyPageOpened(s: Android): bool = s.told == SaidNearby
```

### Android can refuse a page

```quint
pure def sometimesNoPageOpened(s: Android): bool = s.told == SaidUnavailable
```

### A start can go unanswered and be given up

```quint
pure def sometimesAStartGivenUp(s: Android): bool = s.told == SaidNoAnswer
```

### A channel's own page can open

```quint
pure def sometimesAChannelOpened(s: Android): bool = s.target == AlertChannel and s.start.read.status == R::Loaded
```
