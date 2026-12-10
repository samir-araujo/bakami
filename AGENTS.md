# Bakami

## Glossary

- **Source** ("fonte"): an entry in Browse → Sources, usually from an extension (`Source` in code).
- **Scanlator** (subsource, "subfonte"): a group a source aggregates, such as Vortex or Asura on Atsumaru
  (`Chapter.scanlator`). The same chapter can come from several scanlators; they are copies of one chapter, not
  separate chapters.

## Code

- Android app in Kotlin and Jetpack Compose, split into Gradle modules (`app`, `domain`, `data`,
  `presentation-core`, `source-api`, ...).
- Comment only a non-obvious why: a constraint, a workaround or a decision the code can't show, as short as it can
  be. Short KDoc is fine on any declaration whose purpose its name doesn't make clear. No comments that restate the
  code, no section banners, no TODOs without an issue.
- No speculative abstractions, settings or "just in case" error handling.
- Write for the reader, not the line limit. Break complex expressions over lines and name their intermediate
  values rather than packing logic onto one line.
- Prefer plain values and direct calls. Add indirection only when something actually needs it.
- Don't shadow names. When two values would clash, give each a name that says what it is, not an arbitrary
  variant of the other.
- Add behaviour through the shared interface so every implementation gets it, rather than casting to one concrete
  type to special-case it.
- Every file holding substantial code copied from elsewhere names its source, copyright holders and licence in
  its header, wherever the code lands: `// From <repo url>` for a verbatim copy or `// Adapted from <repo url>` for
  code that was modified, split or taken partially, followed by `// Copyright <holders>, <licence>`. A source file
  that already has such a header keeps it. Licence texts reach users through the app's licences screen, not the
  repo. Code taken from a pull request to this repo needs no header; the commit credits it instead.

## Scope

- Stay on the task and match the surrounding code. Report unrelated issues instead of fixing them.
- Don't touch `gradle/` unless asked.

## Verification

Run `./gradlew check` before committing and fix what fails; never skip or disable a check. If you can't run it,
stop and tell the user.

A change to behaviour or UI isn't done when it compiles. Run it on a device or emulator through every path it
touches, edge cases included. Report what you ran, what you saw and what you couldn't check.

To test, use the emulator already running from Android Studio, or start whatever else the change needs, such as a
tablet or another Android version, creating the virtual device if it doesn't exist. `adb`, `emulator` and
`avdmanager` live in the Android SDK (`$ANDROID_HOME`, `~/Library/Android/sdk` on macOS), which may not be on `PATH`.

## Commits

- One concern per commit; each compiles on its own.
- Imperative title in the style of the history, e.g. `Restore the window size on launch`, at most 72 characters.
  Body only for context the title can't carry.
- A change users notice gets a `CHANGELOG.md` entry in plain words, without technical terms.
- When a change builds on someone else's work, name it and its authors in the body. Add closing keywords for the
  issues and pull requests it settles.
- Never add `Co-authored-by` or any other trailer to a commit, whoever wrote the change, including AI attribution
  lines.

## Releases

"Close the release" ("fechar a release") means all of these, in order:

1. Merge every branch holding work for the release into `master`.
2. Delete the merged branches, locally and on GitHub.
3. On `master`, commit `Release vX.Y.Z`: bump `versionCode` and `versionName` in `app/build.gradle.kts`, the
   version in `.github/ISSUE_TEMPLATE/`, and move `[Unreleased]` in `CHANGELOG.md` into a dated section with its
   compare link. A minor version when the release adds something, a patch version when it only fixes.
4. Tag `master` with `vX.Y.Z` and push `master` and the tag.
5. The Release workflow builds the APKs and creates a draft release with notes from the changelog. Check the notes
   follow the earlier releases: the changelog section, the link to past release notes and the tip on which APK to
   download.
6. Once the release exists on GitHub, publish it to everyone and mark it as the latest.

## Communication

Never speak for the user to anyone else. Don't write, post or send comments, review replies, chat messages or
any other message to maintainers, reviewers or other contributors, even when asked to. The user writes these
themselves, in their own words and whatever language they're comfortable with: maintainers would rather read a
message in another language than one an agent wrote. Give the user what they need to write it, such as facts,
links and test results, and leave the wording to them.

## Pull requests

Don't open pull requests. Give the user a link that opens one prefilled for them to submit:
`https://github.com/<repo>/compare/<base>...<fork owner>:<branch>?quick_pull=1&title=<title>&body=<body>`, with
the title and body URL-encoded. In the body, fill in only the closing keywords and, at the end, two collapsed
summaries: how the change was tested, and the prompt, covering what the user asked for and the decisions they made
along the way. Leave a placeholder for the description; the user writes it in their own words.

```markdown
<details>
<summary>Testing summary</summary>

...
</details>

<details>
<summary>Prompt summary</summary>

...
</details>
```

## Authorship

Every commit is authored by the user, with the identity git is configured with. Never set an agent or AI as the
author, with `--author` or otherwise, whoever supplied the ideas. Never amend pushed commits.
