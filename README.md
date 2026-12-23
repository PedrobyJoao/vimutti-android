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
just not flexible enough to our crazy routines, besides they usually
require the permission to read your entire screen :P. What if we could
have just a reminder? That block us for a few seconds, not for hours.

Vimutti comes as a simple, gentle, but strict, reminder to rest your
attention for a few seconds/minutes.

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

| Level | Screen-time interval | Reminder duration |
| ----- | -------------------- | ----------------- |
| Mini  | 10 minutes           | 20 seconds        |
| Long  | 30 minutes           | 5 minutes         |

> these are defaults; user configuration will be added later.

A due reminder shows a mindful message and a countdown. Its dismissal
button is disabled until the countdown finishes.

During the reminder duration, you won't be able to change windows or
close the reminder itself.

Screen time counts while the screen is on and unlocked, including
reading and watching movies without touching the phone. Time away
reduces every counter one-to-one: one minute idle cancels one minute
of accumulated screen time.

The following categories of apps do not count as screen time: maps,
finance, transport, utilities, work, authentication, government and
e-readers. Not all apps are supported.

### Reminder messages

Open **Settings** to choose your messages:

- **Normal** (default): breathing messages and general reminders.
- **Mindfulness**: breathing messages only.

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
whereas usually user has to grant access to screen content which is
obviously very sensible data.

> When these apps are open source, it's _almost_ fine. But it's just
> insane to grant accessibility permissions to proprietary apps.

As a normal application, Vimutti uses the following **permissions**:

1. **Display over other apps**: just the ability to show the reminder
   overlay.
2. **Usage Access**: needed to hide reminders and exclude supported
   apps from screen time, such as maps and banking apps (you don't
   want reminders when you're using maps haha)
3. **Notifications (optional)**

On some Android versions, Usage Access might require users to allow
first **"Restricted access"** to Vimutti. Keep in mind though that the
only thing Vimutti uses from having this restricted access is the
Usage Access permission, nothing else.

TODO: security scam in the pipeline

## Contribute

Refer to [contributing docs](CONTRIBUTING.md)

### Features:

- [x] basic reminder functionality with a _non-annoying_ idle time
      tracking
- [x] supported apps do not count as screen time. No reminder shall be
      shown while using them: finance, transport, utilities, work,
      authentication, government and e-readers. Not all apps are
      supported.
- [x] reminder levels (mini, long)
- [x] pt-br, spanish
- [ ] calendar: if you have any specific work to do, e.g.: meeting, in
      your cellphone, you can select a date and time to disable the
      reminder.
  - [ ] google calendar integration: events disable reminder
  - [ ] strictness levels for specific days
- [ ] feat: kids version (different messages)
- [ ] maybe allow users to choose if they want strict version with
      accessibility permission or less strict version without
      accessibility permission.

## License

Licensed under the [MIT License](LICENSE).

Some reminder messages come from
[Stretchly](https://github.com/hovancik/stretchly) :)
