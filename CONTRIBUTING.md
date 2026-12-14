<!--
SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
SPDX-License-Identifier: AGPL-3.0-or-later
-->

# Contributing

Clone [Veya-sdk](https://github.com/PVOT-OSS/Veya-sdk) next to this repo. A model export in
`../Veya-model/exports/phase-2.5` is optional; without it Veya runs on its rules alone. Then:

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
