# Releasing

1. Merge changes into `main`. CI tests and builds an unsigned APK,
   then Release Please opens or updates a release PR
2. Review the release PR's version and changelog, wait for its CI
   checks, and merge it when ready to publish.
3. After the merged commit passes CI, Release Please creates its tag
   and GitHub Release. CI signs that run's tested APK without
   rebuilding and attaches it as `vimutti-vX.Y.Z.apk`.

Versions and Android's `versionCode` are managed automatically. Do not
manually bump versions or push tags for normal releases.

Use Conventional Commit messages, or PR titles when squash-merging:

- `fix:` bumps the patch version.
- `feat:` bumps the minor version.
- `feat!:` or another commit with `BREAKING CHANGE:` bumps the major
  version.

## GitHub setup

Enable **Settings → Actions → General → Allow GitHub Actions to create
and approve pull requests**. No personal access token is needed.

The `production` environment must allow deployments from `main`. Keep
the existing signing secrets and any required approvals.

If signing or upload fails, use **Re-run failed jobs** on the original
workflow run, rather than rerunning the entire workflow.

## First release after migration

The first release notes include changes since `v0.1`. If their
comparison link uses `v0.1.0`, correct it to the existing `v0.1` tag
before merging.
