# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

Kotlin Azure Function (timer trigger, daily at 01:00 UTC) that syncs researchers' publications from NVA into CVPartner. It replaces an older Cristin-based integration. See `README.md` for the business rules and environment variable table.

**Status (9 Nov 2026):** this app has never been deployed (confirmed by the team) or tested against Flowcase. Production runs the older `niva-cvpartner-cristin-integration` app. Read `review.md` for the findings, evidence and progress before changing or running it. `plan.md` is the overall release plan: it stays a standalone Azure Function with a GitHub Actions deploy pipeline.

- **Done, on the branch `upgrade-and-fixes`:**
  - the upgrade in `upgrade.md`
  - fixes #1–#4 and the "should also fix" items in `review.md`
  - tests
  - publication types cut to the 8 the Cristin app synced (see "Status" in `review.md`)
- **Still missing before any run that writes:** a dry-run mode, a user allowlist, a failing run when there are errors, the migration (#5) and rate limiting (#6).
- **Waiting on the customer:** a questions document (English and Norwegian) was sent on 9 Nov 2026 ahead of a meeting with their Azure contact. It covers:
  - the current Azure hosting, logs, alerts and app settings
  - who creates the new resources, and deploying from GitHub
  - whether a Flowcase test environment exists
  - whether the publication types and the limit of 20 per kind should stay as they are
  - NIVA-linked publications only, or all of them (the code currently filters to NIVA)
  - the pilot researchers

  Continue with the dry run and allowlist, or wait for their answers before decisions that depend on them.
- **Settings:** `tagIdNva` is the same custom tag category ID as the Cristin app's `tagIdCristin`; the tag on the CVs hasn't changed.

**Deadline:** Sikt switches off Cristin API v2 and removes `/cristin/` from the NVA Cristin Proxy API's endpoint names on 28 Feb 2027. Sikt's migration guide is due 30 Nov 2026. This app must be live, or the Cristin app disabled, before then; see "Deadline" in `plan.md`.

## Commands

Kotlin 2.4, Java 21, Gradle 9.8.

```bash
./gradlew build                   # compile, ktlint and tests
./gradlew ktlintFormat            # autoformat
./gradlew test --tests 'no.niva.cvpartner.nva.NvaConversionTest'  # single test class
./gradlew azureFunctionsPackage   # build the function package
./gradlew azureFunctionsDeploy    # deploy (needs `az login` and gradle.properties)
```

**Lint:** `.editorconfig` sets 2-space indentation and the `intellij_idea` ktlint style, and turns off `package-name` because the model packages are capitalised. `ktlintCheck` passes, so run `ktlintFormat` before committing.

`./gradlew run` starts `Main.kt`, a local entry point without the Functions runtime. It needs `cvtoken`, `tagIdNva` and `cvPartnerUrl` in the environment. **It is not a dry run: it deletes, updates and creates blogs on whichever CVPartner instance `cvPartnerUrl` points to.**

`NVA_BASE_URL` is an optional override for the NVA API (read in `NvaService.kt`) that the README doesn't list.

## Architecture

Control flow: `Functions.kt` (Azure trigger) or `Main.kt` (local) → `getAllUsers` → `runFunction` (logs the results) → `runProgram` in `Program.kt` → `CVService` / `NvaService`.

**Naming:** a publication in CVPartner is a `Blog`; a publication from NVA is a `Publication`. The two are linked by `Blog.external_unique_id == Publication.id` (the NVA identifier).

**Sync for each user (`runProgramForSingleUser`):**
1. The NVA person ID comes from the CV's custom tag whose category ID equals `tagIdNva` (`CV.getNvaId`). Users without it return `CVPartnerNoAction` and are skipped.
2. Blogs are split into starred and normal. Starred blogs are never deleted, and each one is fetched individually from NVA so it can still be updated.
3. `takeTotal20PerPublicationType` caps each type at 20 including starred ones, sorted by `publishYear`, then `created`.
4. `groupByActionInCVPartner` diffs IDs into delete, update and create.

**Publication types:** `Publication` is a sealed interface implemented by `Article`, `Book`, `Chapter` and `Report`. Each has a secondary constructor that maps from the raw `NvaResult`, and `NvaService.convertToPublication` chooses the class. Adding a supported NVA type means updating `CategoryType` (the enum, `NVA_TYPE_MAP`, the `is*Type` helpers and `getPublicationTypeGroups`).

## Behaviour to keep in mind

- **`toString()` on publication classes is production output.** It is the text written to CVPartner's `long_description`, and it is also the change-detection key: an update is skipped when `long_description["no"] == publication.toString()`. Changing a format therefore rewrites every blog of that type on the next run.
- **NVA failures skip the user.** `NvaService` throws `NvaError` when a request fails, and `runProgramForSingleUser` then returns `CVPartnerSkipped` without touching the CV. Treating a failed request as "no publications" would make them look removed and delete them, so keep it that way when changing error handling.
- **Single publications come from search.** `NvaService.getPublication` (used for starred blogs) searches with `id=` instead of calling `/publication/{id}`, which lacks the contributors and journal or book details. An unknown ID, such as an old Cristin ID, returns no hits rather than an error.
- **Contributors:** use the full `contributors` list sorted by `sequence`; `contributorsPreview` stops at 10. The book contributors embedded in a chapter have no role, so for a `BookAnthology` they are treated as editors.
- **Only blogs with an `external_unique_id` are deleted.** Blogs without one, such as manually added entries, are left alone.
- **Missing titles:** new publications without a title are created disabled, with `Utils.defaultTitleText()` as a placeholder. `CVService.shouldBeDisabled` re-enables them once NVA has a title by detecting that placeholder in the blog name, so changing the text breaks the detection for existing blogs. Updates are skipped while the NVA title is missing.
- **Failure counting:** service calls return `null` on failure instead of throwing, and `CVPartnerAction` counts those nulls as failures.
- **Initialization order:** `Env` throws at class load if a required variable is missing, and `CVService` reads it during its own initialization. Loggers are captured with `getLogger()` at initialization too, so entry points must call `setLogger` before touching services or `Program.kt`.
- **Default package:** `utils/Env.kt` has no `package` declaration, so `Env`, `getLogger` and `setLogger` are imported as `import Env` and `import getLogger`.
- **Time limit:** users are processed sequentially within the 10-minute limit of the Consumption plan (`host.json`).

## Testing

`tasks.test` in `build.gradle.kts` sets dummy values for the required environment variables, so `Env` loads under test, and points `NVA_BASE_URL` at a closed local port, so no test reaches NVA. Mocks are in `src/test/kotlin/.../Mocks.kt`. `NvaConversionTest` parses JSON shaped like real NVA search hits through `NvaService.convertToPublication`. The diffing functions in `Program.kt` take plain lists, but `formatUpdateBlogsToCVPartner` and `formatCreateBlogsToCVPartner` also go through `CVService`, and all CVPartner HTTP calls use Fuel directly, so there are no tests of the write path.
