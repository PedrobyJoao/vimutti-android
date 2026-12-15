# Vimutti - Android 8.0+

Sometimes, we lose control of our smartphone usage. Suddenly, 1 hour
has passed and you have been just mindless scrolling through
everywhere and nowhere for no specific reason at all.

While your brain just sits there receiving non-stop information, using
your energy and time.

Sometimes we do have a reason, be work or some other responsability,
but still our brain needs some rest. Besides the fact that sometimes
we jump from our responsabilities to consume other unintended things:
"Oh, this email is boring. I'll read in a second, let me just check
instagram for a while."

We already have some app blockers which may come handy but sometimes
just not flexible enough to our crazy routines. What if we could have
just a reminder? That block us for a few seconds, not for hours.

Vimutti comes as a simple, gentle, but strict, reminder to breathe and
be aware of the present moment.

It breaks the spell of an infinite reward system that our smartphones
provide. It gives some rest to our precious brains.

After the reminder block timer elapses, you may just go back to what
you were doing. Or naturally, being more aware of your actions for a
moment, you might decide to do something else, or simply just breathe
and be.

```
Breathing in, I'm aware of my mind and body
Breathing out, I take care of my mind and body
```

## How it works

Three rest reminder levels track accumulated phone screen time
independently:

| Level | Screen-time interval | Reminder duration |
| ----- | -------------------- | ----------------- |
| Mini  | 10 minutes           | 20 seconds        |
| Long  | 30 minutes           | 5 minutes         |
| Rest  | 2 hours              | 30 minutes        |

> these are defaults; user configuration will be added later.

A due reminder shows a mindful message and a countdown. Its dismissal
button is disabled until the countdown finishes.

During this interval, you won't be able to change windows, check
notifications or close the reminder itself.

Screen time counts while the screen is on and unlocked, including
reading and watching movies without touching the phone. Time away
reduces each counter proportionally: an idle period as long as that
level's interval clears its accumulated time.

The following categories of apps do not count as screen time: maps,
finance, transport, utilities, work, authentication, government and
e-readers. Not all apps are supported.

### Security and data privacy

Vimutti is **NOT** an accessibility service!

- Vimutti can NOT read your screen content!!!
- Vimutti does NOT transmit or share your data
- Vimutti does NOT need internet access
- Vimutti does NOT save your app-usage history.
- Vimutti does NOT read other apps’ notifications.
- Vimutti does NOT access your location, contacts, camera or
  microphone.

Most of the screen-usage control apps work as accessibility services
whereas user has to grant access to screen content which is obviously
very sensible data.

> When these apps are open source, it's _almost_ fine. But it's just
> insane to grant accessibility permissions to proprietary apps.

As a normal application, Vimutti uses the following **permissions**:

1. **Display over other apps**: just the ability to show the reminder
   overlay.
2. **Usage Access**: needed to hide reminders and exclude supported apps
   from screen time, such as maps and banking apps (you don't want
   reminders when you're using maps haha)
3. **Notifications (optional)**

TODO: security scam in the pipeline

## Contribute

Refer to [contributing docs](CONTRIBUTING.md)

### Features:

- [x] basic reminder functionality with a _non-annoying_ idle time
      tracking
- [x] supported maps apps do not count as screen time. No reminder shall
      be shown while using them!
- [x] more apps excluded from screen time: finance, transport, utilities,
      work, authentication, government and e-readers. Not all apps are
      supported.
- [ ] automatic language detection
  - [ ] some different languages: english, pt-br, spanish...
- [ ] calendar: if you have any specific work to do, e.g.: meeting, in
      your cellphone, you can select a date and time to disable the
      reminder.
  - [ ] google calendar integration: events disable reminder
- [x] reminder levels (mini, long and rest)
  - [ ] strictness levels for specific days
- [ ] EXTREME-STRICT option: save last reminder info when phone goes
      off, keep blocking on recovery
- [ ] feat: kids version (different messages)
- [ ] maybe allow users to choose if they want strict version with
      accessibility permission or less strict version without
      accessibility permission.

## License

Licensed under the [MIT License](LICENSE).
