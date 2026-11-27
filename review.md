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
- **Dry run and allowlist (11 Nov):** `dryRun` is on unless set to exactly `false`. It is checked in each write function and again in the request builders, which throw. `userAllowlist` limits a run to the listed NVA person IDs.
- **Still open:** #5, #6 and failing the run on errors (`plan.md`, phase 2).

## Customer answers, 11 Nov 2026

NIVA's librarian answered the content questions. The Azure and Flowcase test environment questions are still open for the technical meeting.

- **Agreed as they are:**
  - who is synced (CVs with an NVA person ID) and when (nightly)
  - the grouping into article, book, chapter and report
  - the 20 newest per kind, with starred entries kept and counted in the 20
  - removing entries older than the 20 newest, while manual entries stay
  - the "Title is missing" placeholder. They asked how a title can be missing when NVA requires one. It was a Cristin case and is unlikely with NVA.
- **All publications, not only NIVA's:** CVs should show all of a researcher's publications, whatever the affiliation. The `unit` filter and the `nvaInstitution` setting are removed. The filter matched publications with any NIVA contributor, not the researcher's own affiliation, so it was never an exact match for "linked to NIVA" anyway.
- **Types:** fagbok (`NonFictionMonograph`, 6 at NIVA) and faglig kapittel (`NonFictionChapter`, 106 at NIVA) are dropped, which leaves 6 types. Their table maps "vitenskapelig antologi" to "vitenskapelig kommentarutgave" as the 2026 name. In NVA that is a separate type, `AcademicCommentary`, with 0 at NIVA on 11 Nov, while NIVA's 9 anthologies are `BookAnthology`. The app keeps `BookAnthology`. **Confirm with them** whether they meant the anthology or want commentary editions as well.
- **Pilot:** three candidates, A, B and C. Their names and person IDs are in the customer's answer and stay out of the repo. The librarian offers to check the CVs after the run. They found no starred entries on any of the three, and asked whether starred entries can be searched for. The dry run can list starred and manual entries for each user.

**Current Flowcase CVs (Cristin app), as the librarian saw them, against NVA on 11 Nov.** NVA counts are for the 8 types synced at the time, with no affiliation filter, so the chapter counts include the faglige kapitler that are now dropped. "Expected" is what this app would sync with the cap of 20 per kind.

| | In NVA (article / book / chapter / report) | Expected after sync | Librarian's notes on Flowcase today |
|---|---|---|---|
| A | 68 / 2 / 9 / 27 | 51 | Five entries of the same report, not in order, 4 of 6 publications from 2026 missing, some entries look manual |
| B | 10 / 0 / 1 / 19 | 30 | 4 manual entries |
| C | 30 / 0 / 6 / 1 | 27 | 76 publications in NVA, only 4 in Flowcase, no manual entries |

### Follow-up from the librarian, 12 Nov 2026

- **Types: the scientific (NVI) types plus research reports.** Include `AcademicCommentary` (vitenskapelig kommentarutgave), which gives publication points. Drop `BookAnthology`, which doesn't. That gives `AcademicArticle`, `AcademicLiteratureReview`, `AcademicMonograph`, `AcademicCommentary`, `AcademicChapter` and `ReportResearch`. The app still has `BookAnthology`, so `CategoryType.kt` needs changing. NIVA's 9 anthologies will be removed from CVs unless starred.
- **Order: newest first, across all kinds.** Their example (researcher A) shows publications in no logical order. A likely cause: `formatCreateBlogsToCVPartner` sets `order` to 1, 2, 3 and so on within each run, so new entries collide with existing ones, and updates keep the old `order`. Not yet checked: whether the Flowcase CV template sorts by `order` or by date.
- **Researchers' own edits must be kept, and they must still be able to edit.** This changes what we told them on 10 Nov (F4). Today an update overwrites `long_description` whenever it differs from NVA, so an edited entry is reset the next night. Without a design change, the app fails this requirement. It also limits #5: the migration must not reset edited entries.
- **Stars:** they found no starred entries on any CV and asked how stars are shown in Flowcase. Still to answer. A dry run over all users would count starred entries per CV.
- **"Title is missing":** OK.
- **Pilot:** all three, A, B and C. The librarian will check the CVs afterwards.

The missing entries fit the Cristin rejections in "Why the Cristin app is failing". The duplicates still need explaining: they could be manual copies or several Cristin IDs for one report. The dry run for A will show which ones have an `external_unique_id`.

## Tech meeting, 27 Nov 2026

NIVA's tech staff had few answers, because a former colleague of ours set the integration up. What came out of it:

- **Azure access:** we now have access to the existing resource group and can view and change its resources.
- **Naming:** the new app goes in the resource group `rg-sharepoint-prod-flowcase-nva-int`.
- **Contact email:** `helpdesk@niva.no`, both in the NVA `User-Agent` (`nvaContactEmail`) and for the app's alerts.
- **What's in the existing resource group** (`rg-sharepoint-prod-cvpartner-…`):
  - Function app `Cristin-CVPartner-Integration` (Norway East) on the App Service plan `ASP-rgsharepointprodcvpartnercristi-89d9`
  - Application Insights `cvpartner-cristin-api-logs`
  - Alerts: the metric alert `CVPartner Cristin Integration Failure monitor`, the log search alert `Cvpartner-Cristin-Failure`, the smart detector `Failure Anomalies - cvpartner-cristin-api-logs`, and the action group `cvpartner-cristin-error-monitor`
  - Storage accounts `rgsharepointprodcvp8836` and `rgsharepointprodcvp9e63` (North Europe), and `rgsharepointprodcvp8f23` (Norway East)
- **Only one function app:** `cristin-cvpartner-integration`, named on the abandoned branches, doesn't exist.
- **Portal check, 27 Nov.** The app still runs nightly, but every run fails.
  - **Setup:** status Running, Windows, Consumption (`Dynamic Y1`), Functions runtime 4.x (4.1055), Java 1.8, `cvPartnerUrl` `https://niva.cvpartner.com`. It uses the storage account `rgsharepointprodcvp8f23`.
  - **Portal warnings:** extension bundle 3.41.0 is deprecated, and the minimum inbound TLS version is 1.0 or 1.1.
  - **Runs:** 30 failed runs in the last 30 days, with errors such as `getCristinResultsForCategory failed … missing (therefore NULL) value for creator parameter cristin_person_id`.
  - **What that error does:** in the Cristin app's `CristinService`, a contributor without a Cristin person ID fails the whole category response of up to 20 results. That category then comes back empty, the diff treats its entries as removed, and they are deleted. So the app is probably still removing valid publications every night.
  - **Alerts:** the action group sends to `helpdesk@niva.no` and one NIVA employee, yet nothing seems to have fired. Check whether the alert rules are enabled.
- **Access:** we only have rights in the existing resource group, so NIVA has to create `rg-sharepoint-prod-flowcase-nva-int`. We asked them for it on 27 Nov.
- **Hosting:** we told NIVA we'd keep today's setup (Windows Consumption, in NIVA's own subscription). See "Hosting" in `plan.md`.

## First dry run against production, 27 Nov 2026

This was run locally with `./gradlew run` against production Flowcase, for A, B and C (`userAllowlist`), with `dryRun=true` forced.
- **Safety:** no writes were made, the key isn't in the log, and the run took 60 s. The log is kept outside the repo, since it contains names and publication text.
- **Reads:** two changes made this run gentler than before. With an allowlist, the app now stops reading CVs once every listed user is found. All Flowcase requests are now at least 400 ms apart.
- **Rerun with the 12 Nov types:** after `AcademicCommentary` was added and `BookAnthology` dropped, the run was repeated with the same safeguards. A has 1 book instead of 2, so 46 publications; B and C are unchanged. The table shows the rerun.
- **Allowlist:** all 3 of 3 listed users were found, so the IDs match the tags on the CVs. The labels B and C were matched to the librarian's table by publication counts: B has 10/0/1/19 in NVA, and C has 30/0/6/1.

| | Entries in Flowcase | Synced (has external ID) | Manual | Starred | NVA publications | Planned delete / update / create |
|---|---|---|---|---|---|---|
| A | 75 | 20 | 55 | 0 | 46 | 20 / 0 / 46 |
| B | 33 | 26 | 7 | 0 | 30 | 26 / 0 / 30 |
| C | 5 | 4 | 1 | 0 | 27 | 4 / 0 / 27 |

What it shows:
- **The migration (#5) is confirmed.** No existing entry is updated in place. Every synced entry carries a Cristin ID, so all of them would be deleted and created again with NVA IDs. Researchers' own edits would be lost, and the order reset.
- **A's five duplicate MIKRONOR reports have no external ID.** The ID of a Flowcase entry encodes when it was created, and these five were created a day apart in early Feb 2026. It looks like something automated made them without an external ID, but what made them is unknown. Neither app treats them as synced, so they stay unless removed by hand.
- **Churn:** many synced entries were created recently, between Aug and Nov 2026: 15 of 20 for A, 13 of 26 for B and 4 of 4 for C. That fits the Cristin app deleting entries on nights a category fails and creating them again when it succeeds.
- **The librarian's notes match:** B has 4 visible manual entries, and C has 4 synced entries plus 1 manual one.
- **Stars (C4):** none of the three has a starred entry.
- **Manual entries:** 4 of B's 7 manual entries were created in Nov 2026, probably added by hand after the Cristin app dropped them.

**The raw CVs, fetched with GET only** (`/api/v3/cvs/{user}/{cv}`, kept outside the repo). A publication has these fields: `_id`, `created_at`, `updated_at`, `owner_updated_at`, `modifier_id`, `disabled`, `starred`, `order`, `year`, `month`, `name`, `long_description`, `url`, `external_unique_id`, `origin_id`, `diverged_from_master`, `recently_added` and `version`.
- **Researchers' edits (C3):** `owner_updated_at` is empty on every entry created through the API and never edited. 9 of B's 26 synced entries have it set, together with `year` and often `url`, so B has edited them. The new app can treat a synced entry with `owner_updated_at` set as edited by the researcher and leave its text alone. Still to confirm: that an API update doesn't set `owner_updated_at` itself.
- **Sorting (C2):** `order` collides. A's synced entries have `order` 0, then 1 fifteen times, then 2 five times, and so on, as expected from `formatCreateBlogsToCVPartner`. Entries created through the API have no `year` or `month`, while entries made by hand do. The new app should set `year` and `month` from NVA, and set `order` by date across all kinds. Not yet checked: which of these Flowcase uses to sort.
- **The number after report titles (C7):** the two numbers in the librarian's screenshot match those reports' `external_unique_id`, the Cristin ID. They aren't part of `name`. The article and chapter in the same screenshot also have external IDs but show no number, possibly because their long titles run past the cropped edge. Not yet known: whether Flowcase shows the ID in the finished CV or only in the editor (G4). If it shows in the finished CV, the long NVA identifiers would show there after the migration.
- **Hidden entries:** A has 29 hidden (`disabled`), all of them manual, and B has 3, also manual.
- **A's duplicates:** the five February 2026 MIKRONOR entries have no `external_unique_id`, `owner_updated_at`, `modifier_id` or `year`. That fits creation through the API by something other than the researcher. What created them is unknown.
- **Stars (C4):** none of the 113 entries is starred.

**Flowcase's API docs** (docs.flowcase.com, read 27 Nov 2026) answer most of the rest:
- **Rate limit (C6)** ([rate-limits](https://docs.flowcase.com/rate-limits)): 10 requests a second and 300 a minute per API key, and 600 a minute for all keys on the account. Going over returns `429` with `Retry-After`. Flowcase recommends one key per integration. Our 400 ms spacing (150 a minute) is within the limit, but the app doesn't handle `429` yet.
- **`external_unique_id` can be set on an existing entry with `PUT` (C5)** ([integration-locks](https://docs.flowcase.com/integration-locks), "Bring existing records under the lock"). The migration (#5) can therefore switch entries from Cristin IDs to NVA IDs in place. The ID must be unique within the CV, or the request returns `400`.
- **Sorting (C2)** ([cvs](https://docs.flowcase.com/cvs), "Section ordering"): entries are listed by `order`, ascending. Gaps and duplicates are allowed, and reordering in the web app rewrites the order as 0, 1, 2… What `year` and `month` do isn't documented.
- **`owner_updated_at`**: "When the section was last updated by the CV owner." Whether API writes set it isn't documented, but our data shows API-created entries without it.
- **Partial updates:** a `PUT` changes only the fields sent. Multilingual fields such as `name` and `long_description` must be sent whole.
- **Guidance for integrations** (integration-locks):
  - Leave `starred`, `disabled` and `order` out of updates unless the integration owns them. The app sends all three today.
  - Store each entry's `version` after writing it.
  - An admin can lock entries that have an external ID, making them read-only in the web app. Don't turn this on, since NIVA wants researchers to keep editing.
- **`can_write`** on the CV response says whether writes to that CV are allowed. If it's false, writes return `403`.
- **Search by custom tag:** `POST /api/v4/search` can find CVs by custom tag (master CVs only). That would avoid reading every CV, but it needs the tag ID of each person's value.
- **Starred:** "Whether the section is highlighted in the CV." Where it shows in the web app isn't documented.
- **Test environment:** none is documented.

## Must fix before any test that writes

| # | Problem | Evidence |
|---|---|---|
| 1 | `order=desc` makes every NVA search fail (`NvaService.kt:43`); use `sort=publication_date:desc` | Unmodified code: four 400s, 0 publications |
| 2 | A failed search counts as "no publications", which triggers deletes (`NvaService.kt:57`) | From the code; should skip that user instead |
| 3 | Starred publications lose their authors, journal and book details, because `/publication/{id}` returns less than search | Real output: `(2026). <title>. <volume>, <pages>.` and `In Title is missing…` |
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
