## By release

- [ ] v0.2
  - [x] going back to non-accessbility
  - [x] UI: get version from config
  - [x] feat: reminder levels
  - [x] feat: notification before reminder
  - [x] feat: postpone
  - [x] feat: idle apps: uber-like apps, banks, calculator, clock,
        work apps (google meeting, zoom, slack...), ... (find a better
        to identify them)
  - [x] feat: idle time resets screen time in 1-to-1 proportion
  - [x] general messages instead of mindfulness
    - [x] mindfulness mode
  - [x] settings section, a few things moved to the three-dots
        dropdown
  - [x] feat: disable rest reminder instead
  - [x] refact: more readable config
  - [x] feat: music apss as idle
  - [x] feat: pt-br, spanish
  - [x] ui-fix: version at the very bottom
  - [x] CICD: release-please (just copy style from linux-vimutti)
  - [ ] Icon
  - [ ] CI/CD: publish Google Play when release

- [ ] v0.3
  - [ ] CI/CD: security scan
    - [ ] feat: mention security scan in the app
    - [ ] feat: mention security scan in the README
  - [ ] feat: allow users to set their own times for config but put a
        limit of min and max minutes/seconds (or presets of timers:
        soft, hard...)
  - [ ] reminder/temporary-blocker when accessing social medias (are u
        sure?)
  - [ ] feat: debug version with shorter defaults
  - [ ] feat: italian, french...

- [ ] Donation

- [ ] v0.4
  - [ ] feat: kids version
  - [ ] refact: tests asserting texts :(
  - [ ] CICD: skip md files
  - [ ] github: unallow direct commit to main/release branches
  - [ ] github: unallow merge to main without tests+build passing
  - [ ] feat: calendar
  - [ ] allow users to choose the app language
  - [ ] feat: strictness levels for specific days

- [ ] v0.5:
  - [ ] CI/CD: publish F-Droid when release (just possible on the end
        of April)
  - [ ] feat: google calendar integration
  - [ ] feat: maybe allow users to choose if they want strict version
        with accessibility permission or less strict version without
        accessibility permission.
  - [ ] feat: nix flake check and add to CI/CD?
  - [ ] feat: allow user to choose different languages
  - [ ] feat: EXTREME-STRICT option: save database, and keep blocking
  - [ ] UsageAcess optional

## Archived

- [x] v0.1
  - [x] initial complete version
  - [x] message defaults
  - [x] timer defaults
  - [x] feat: improve idle time (it's not simple screen on/off,
        because user might be off for a long time).
  - [x] feat: actually, when the reminder comes, it's ok if the user
        turn its screen off because it means they're actually resting
        and doing something else. So we should continue the reminder
        countdown.
  - [x] tests: review if more useful tests shall be added
  - [x] CI/CD: tests + build
  - [x] CI/CD: release
  - [x] feat: idle when using maps apps!
  - [x] app name is not Stop&Breathe anymore, is StopAndBreathe
  - [x] UI: better UI app
    - [x] Be VERY clear about real permissions (pointing out line of
          code where we're setting) and what is asked by android
    - [x] simple how to give accessibility permission
    - [x] background color
    - [x] improve fonts of reminder message (not hardcoded)
    - [x] feat: features
  - [x] README (written by me)
    - [x] Document supported android version
    - [x] Be VERY clear about real permissions (pointing out line of
          code where we're setting) and what is asked by android
    - [x] prod APK
    - [x] UI: encourage user to do the breathing
    - [x] review PR
    - [x] License
