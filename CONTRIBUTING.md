<!--
SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
SPDX-License-Identifier: AGPL-3.0-or-later
-->

# Contributing

Clone with `--recurse-submodules` (or run `git submodule update --init`) to get
[Veya-sdk](https://github.com/PVOT-OSS/Veya-sdk) and [Veya-model](https://github.com/PVOT-OSS/Veya-model)
inside this repo; checkouts of them next to it work too (without the model, Veya runs on its rules
alone). Then:

```sh
./gradlew spotlessApply
./gradlew spotlessCheck detekt dependencyGuard assembleDebug assembleRelease testDebugUnitTest test lintDebug
```

If that passes, send it.

- Sign off your commits (`git commit -s`).
- Small commits, one line each, starting with `feat:` or `fix:`.
- Words Veya understands go in the lexicon (`understanding/.../lexicon/en.lex`), not in Kotlin.
- No `INTERNET` permission. Ever.
- If an AI tool helped, add an `Assisted-By:` trailer.
