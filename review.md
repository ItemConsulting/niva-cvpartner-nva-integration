# Review of the NVA integration

Reviewed 4 Nov 2026, comparing this app with the Cristin app it was based on (`niva-cvpartner-cristin-integration`), `xp-nva`, and the live NVA and Cristin APIs.

**The NVA app isn't ready to deploy: as written, its first run would delete every non-starred synced publication on every CV that has the NVA tag.** The structure is sound and fixable. Cristin doesn't look shut down, so the customer shouldn't be told that it is.

## Why the Cristin app is failing

`api.cristin.no` still answers the app's exact calls with HTTP 200. The break is in the response data. Running the app's real `CristinService` for 5 researchers showed:

- **Rejected publications:** 118 of about 205 were rejected and only 87 came through. Contributors now often arrive without `cristin_person_id`, which `Contributor.kt` requires.
- **Missing and lost entries:** rejected publications look "no longer in Cristin". New ones are never created, and ones already on a CV should be deleted by the diff. `main` of the Cristin app is what's in production (confirmed by the team on 9 Nov). The customer reports publications that "don't show up in Flowcase", which fits both effects.
- **Which publications (9 Nov rerun):** 111 of 227 results (49%) for the same 5 researchers would be rejected. Every rejected one has at least one contributor without a Cristin person ID, usually a co-author who isn't identified. Rejections are spread across publication years from 2016 to 2026, so older publications are affected, not only new ones.
- **Possible timeout:** it took about 10.6 s per researcher, so the 10-minute limit allows only about 55. This is a theory until we see the logs.

The October note in `xp-niva/docs/flowcase-publication-integrations.md` says the Cristin app won't fail "today", but it only checked HTTP status codes, so that's now out of date.

## Status, 9 Nov 2026

On the branch `upgrade-and-fixes`, not yet committed:

- **Done:** #1–#4, all of "Should also fix", and the `nvaInstitution` default without `/cristin/`.
  - **#2:** any failed NVA request now skips that user and changes nothing on the CV.
  - **#3:** starred publications are fetched through search with `id=`.
- **Tests:** 16 tests, including the Cristin app's tests ported without `javafaker`.
- **Live check:** for the same 5 researchers, the search now works without the proxy, and the results came back with no errors: 197 publications.
  - **Changed citations:** 31 reports, 16 articles and 14 chapters, from full author lists, "(Ed.)"/"(Eds.)" and one handle per report.
  - **New:** one anthology.
  - **Single lookups:** 12 gave the same citation as search.
- **Publication types match the old app:** the old app used 8 Cristin categories. Looking up NIVA's Cristin results in NVA by Cristin ID showed that each one became exactly one NVA type, with the same count at NIVA:
  - ARTICLE → `AcademicArticle` (2,900)
  - ACADEMICREVIEW → `AcademicLiteratureReview` (194)
  - ANTHOLOGYACA → `BookAnthology` (9)
  - MONOGRAPHACA → `AcademicMonograph` (5)
  - NONFICTIONBOOK → `NonFictionMonograph` (6)
  - CHAPTERACADEMIC → `AcademicChapter` (186)
  - CHAPTER → `NonFictionChapter` (106)
  - REPORT → `ReportResearch` (2,182)

  The popular science book and chapter types, `ReportPolicy` and `ReportWorkingPaper` were removed, which drops 2 publications in the sample. The type filter now uses the documented `category_should`.
- **Search API checks** against the NVA OpenAPI spec:
  - A bare person ID gives the same results as the full person URI.
  - The original code had the field and the direction swapped between `sort` and `order`.
- **Still open:** #5, #6, the dry run, the allowlist and failing the run on errors (`plan.md`, phase 2).

## Must fix before any test that writes

| # | Problem | Evidence |
|---|---|---|
| 1 | `order=desc` makes every NVA search fail (`NvaService.kt:43`); use `sort=publication_date:desc` | Unmodified code: four 400s, 0 publications |
| 2 | A failed search counts as "no publications", which triggers deletes (`NvaService.kt:57`) | From the code; should skip that user instead |
| 3 | Starred publications lose their authors, journal and book details, because `/publication/{id}` returns less than search | Real output: `(2026). Estuarine mixing… 23, 5533-5548.` and `In Title is missing…` |
| 4 | Authors are cut off at 10 (`NvaService.kt:111`) and not sorted by `sequence` | 38 of 184 publications truncated, 44 of 184 out of order |
| 5 | Migration from Cristin IDs is destructive | Non-starred entries are deleted and recreated, which should lose custom order and bring hidden ones back; old starred entries go stale and can appear twice |
| 6 | No rate limiting on Flowcase calls | Rough estimate: 1,200 writes a night, about 15 researchers, using the 150/min limit noted in `xp-niva` |

For #5, the search parameter `cristin_identifier` found the right NVA publication in one test, so entries could probably be mapped and updated in place. It hasn't been checked that Flowcase allows changing `external_unique_id`. The two apps must also never run together, because they would delete each other's entries.

## Should also fix

- **Anthologies:** the filter says `Anthology`, but NVA uses `BookAnthology` (`CategoryType.kt:6`, `:21`, `:60`), so NIVA's 9 are never fetched.
- **Chapter citations:** "(Eds.)" disappears because the embedded book contributors have no role (`Chapter.kt:40`).
- **Multiple links:** 7 reports in the sample would print more than one handle link.
- **Tests and lint:** the copy dropped the Cristin app's tests and its `.editorconfig`, which explains the lint failures. There is also no dry-run mode.

## What looks good

- `Program.kt` and `CVService.kt` are essentially unchanged from the Cristin app.
- NVA fetching took about 1.3 s per researcher, and all 184 publications parsed without errors.
- `azureFunctionsPackage` produces a valid `function.json`.
- Most citations match or improve on Cristin's output, which now loses chapter authors and report series.

## Dependencies

See `upgrade.md` for the package review, Azure runtime settings and upgrade plan.

## Limits of this review

- **Sample:** 5 researchers, chosen for having many publications.
- **Proxy:** to get past #1, the NVA results ran through a local proxy that removes `order`.
- **Not tested:** nothing touched Flowcase, so the write path is still untested.
- **Deployed version:** the team confirmed on 9 Nov that `main` of the Cristin app is deployed and the NVA app never was. The Cristin app's unmerged NVA branches were abandoned upgrade attempts.
- **Runtime:** Microsoft lists Java 8 as supported until September 2027, but runtime 3.x is retired, so check which version the function app uses.

## Draft message to the customer

> Hi,
>
> We've looked into the failing publication sync. The Cristin API is still up, but the data it returns has changed, and the current integration can't read many publications. It may be removing valid publications from CVs in Flowcase each night, which we need the logs to confirm.
>
> The replacement NVA integration exists but has never been tested, and our review found errors we'll fix before it runs. To move forward, we need:
>
> 1. Application Insights logs from `Cristin-CVPartner-Integration` for recent weeks, and a description of what you're seeing fail.
> 2. A decision on pausing the nightly job until the replacement is ready. We recommend it if the logs confirm the removals.
> 3. Whether a Flowcase test environment exists. If not, we suggest a read-only trial against production, then a pilot with 1–2 researchers.
> 4. Azure access, or someone who can deploy with us, plus the current `tagIdCristin` value.
> 5. Two content decisions:
>    - Should CVs show only publications linked to NIVA, or all of a researcher's publications? The current integration shows all, while the new one filters to NIVA. For one researcher in our sample, that's 64 instead of 201.
>    - Which publication types should be included, for example basic reports, textbooks and encyclopedia chapters?

## Next steps

The full release plan, including the Azure meeting and the deploy pipeline, is in `plan.md`.

1. Upgrade the dependencies and Azure runtime settings first, following `upgrade.md`, in a separate commit.
2. Fix #1–#4, add a dry-run mode with a single-user allowlist, and bring back the tests. The dry run only reads Flowcase and logs what it would change, so it doesn't need a test environment.
3. Design #5 and #6 once the customer has answered, since their answers affect the migration.

## Sources

- [Supported languages in Azure Functions](https://learn.microsoft.com/en-us/azure/azure-functions/supported-languages)
- [Migrate apps from Azure Functions version 3.x to 4.x](https://learn.microsoft.com/en-us/azure/azure-functions/migrate-version-3-version-4)
- [Compare Azure Functions runtime versions](https://learn.microsoft.com/en-us/azure/azure-functions/functions-versions)
