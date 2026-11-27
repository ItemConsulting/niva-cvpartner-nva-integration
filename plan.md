# Plan: release the NVA integration as a standalone app

Written 9 Nov 2026. The tech lead's decision is to keep this as a separate app rather than move it into `xp-niva`, and to add a GitHub Actions pipeline that deploys to production, so more developers at Item can work on it.

The findings behind this plan are in `review.md`, and the dependency upgrade is in `upgrade.md`.

**Unknown:** we have no access to the customer's Azure and don't know how the current app is hosted. Everything about hosting below is a proposal until the meeting with the customer's technical contact, planned for the week of 9 Nov.

## Deadline: 28 Feb 2027

Sikt has announced by email that on 28 Feb 2027 it will:

- **Switch off Cristin API v2:** requests will no longer be answered.
- **Rename the NVA Cristin Proxy API:** `/cristin/` is removed from its endpoint names.

Until then, both APIs keep working as today but only get critical fixes. The email said a migration guide would come on 30 Nov 2026 and warned that endpoints, data model and authentication may differ. The guide came out on 6 Nov; see the checkpoint below.

**Effect on the Cristin app:** when Cristin API v2 stops answering, every request fails. The app treats a failed request as "no publications", so the first run after the switch-off would delete every non-starred synced publication on every CV. **The NVA app must be live, or the Cristin app disabled, before 28 Feb 2027.**

**Effect on this app:** none. The only `/cristin/` reference was the default for `nvaInstitution`, and that setting was removed on 11 Nov when the customer chose all publications instead of NIVA's only. `contributor` accepts the bare person ID. The new endpoint names didn't work yet on 9 Nov (`/organization/7464.0.0.0` and `/person/{id}` returned 403).

**Effect on the website (outside this plan, but on the same deadline):**

- **`xp-nva`:** `lib/nva/client.ts` calls `/cristin/person` (lines 94 and 131), `/cristin/organization` (166) and `/cristin/funding-sources` (193 and 218). These feed the person selector, organization names and funding sources, and will break.
- **`xp-niva`:** `lib/niva/nva-utils.ts:43` builds `.../cristin/person/{id}` URIs to match contributors in the stored NVA data. `employee-cleanup.ts` parses the same form. If the person URIs inside NVA's data also change, the employee ↔ publication matching breaks. The guide doesn't say whether they change, so the plan is to match on numeric person IDs that `xp-nva` stores.

Tell the website team and the customer that both website apps need changes by the same date. The details are in `nva-upgrade.md` in `xp-nva` and `docs/nva-upgrade.md` in `xp-niva`. The order is this app first, then `xp-nva`, then `xp-niva`.

**Checkpoint, done 10 Nov 2026:** Sikt's guide (`migrating-from-cristin-api-v2.md` in `~/apps/nva-api-documentation`, published 6 Nov) was checked against:

- **The search parameters and response fields this app uses:** unchanged. `/search/resources` with `contributor` stays as it is. Sikt's README promises never to change or delete existing fields.
- **Authentication:** not required. Read endpoints are open, and a token only protects against throttling under high load. With one run a night it isn't needed.
- **The person and organization URI forms in the data:** the guide doesn't say whether the URI values in the data change when the prefix goes. Match on the numeric ID, not the full URI, and the change can't break anything.

Phase 2 needs no changes. The guide asks clients to send a `User-Agent` header with a contact email, which this app doesn't do yet.

## Phases

| # | Phase | Depends on | Writes to Flowcase? |
|---|---|---|---|
| 0 | Meeting with the customer's Azure contact | — | No |
| 1 | Repo basics, upgrade and CI (`upgrade.md`) | — | No |
| 2 | Fixes from `review.md` #1–#4, dry run, tests | 1 | No |
| 3 | Azure resources and deploy pipeline | 0 | No |
| 4 | Dry run in production | 2, 3 | No |
| 5 | Migration design and pilot (`review.md` #5, #6) | 4, content decisions | 1–2 researchers |
| 6 | Cutover: Cristin off, NVA on | 5 | All |
| 7 | Clean-up | 6 | — |

Phases 1 and 2 don't need the customer and can start now.

**Progress, 11 Nov 2026:** the phase 1 upgrade is done, apart from CI. Phase 2 items 1–4, 6 and 7 are also done, on the branch `upgrade-and-fixes`; see "Status" in `review.md`. Next are failure alerts and a local dry run for the pilot candidates. The local dry run only reads Flowcase and NVA, so it can run before phase 3.

## 0. Meeting with the customer's Azure contact

### What we need to find out

- **What's deployed:** the team confirmed on 9 Nov that `main` of the Cristin app is in production and the NVA app was never deployed. The unmerged branches `change-cristin-to-nva` and `nva-api-gen` were earlier upgrade attempts, abandoned in favour of this app. Still to confirm: that `Cristin-CVPartner-Integration` is the only function app, and that `cristin-cvpartner-integration`, named on those branches, was never created.
- **How it's hosted:**
  - **Plan:** Consumption, Flex Consumption or App Service.
  - **OS:** Windows or Linux.
  - **Runtime:** Functions runtime version (`FUNCTIONS_EXTENSION_VERSION`) and Java version.
  - **Location:** region, subscription and resource group.
- **Whether it's running:** last successful run, recent failures and timeouts, and the Application Insights logs for recent weeks. Look for `SEVERE` lines and `getCristinResultsForCategory failed`. Is the function enabled?
- **Settings:** the names of the app settings, and the value of `cvPartnerUrl`. No secret values need to be shared. `tagIdCristin` can be read from Flowcase instead (see below).
- **Alerts:** what alert exists, who receives it, and whether it fires.
- **Rules:** who owns the subscription, whether GitHub can be given deploy access, and whether there are policies on identities, regions or naming.

### Check first

**Runtime version:** `main`'s build config says Windows Consumption, so the 30 Sep 2026 shutdown of runtime 3.x on Linux Consumption shouldn't apply. Still check the runtime version in the portal, since 3.x is out of support on any OS.

### What to agree

1. **Pausing the Cristin job:** whether to pause it now, if the logs confirm it's removing valid publications. Disabling it in the portal is reversible.
2. **Where the new app runs:** see "Hosting" below.
3. **Who creates the Azure resources:** they do, or they give us rights in one resource group.
4. **Pipeline access:** a deploy identity for GitHub, see "Deploy pipeline" below.
5. **Flowcase key:** a key that can write to CVs, stored as an app setting in Azure, never in GitHub.
6. **Flowcase test environment:** whether one exists. If not, we use the production dry run and a pilot.
7. **Content decisions:** answered by NIVA's librarian on 11 Nov; see "Customer answers" in `review.md`. All publications are shown, whatever the affiliation, and fagbok and faglig kapittel are dropped. Still to confirm: anthology versus commentary edition.

## 1. Repo basics, upgrade and CI

Follow `upgrade.md`, including its baseline step before changing anything. Add a CI workflow on every push:

- **Steps:** `setup-java` (Temurin 21, Gradle cache), then `./gradlew build azureFunctionsPackage`, which runs compile, ktlint and tests.
- **Artifact:** upload the package folder `build/azure-functions/Nva-CVPartner-Integration` so the deploy job uses what CI built.

## 2. Fixes, dry run and tests

1. Fix `review.md` #1–#4. The `nvaInstitution` filter was removed instead, on 11 Nov (see "Deadline" above).
2. **Abort on errors:** if a user's NVA call fails, skip that user and delete nothing.
3. **Dry run:** an app setting, defaulting to on, that reads Flowcase and logs every planned create, update and delete without writing.
4. **Allowlist:** an app setting that limits a run to the listed users, for the pilot.
5. **Failure alerts:** make the run fail if there were errors, so the Application Insights alert fires. Today the function always succeeds.
6. **Tests:** bring back the Cristin app's tests, with the mocks adapted to the NVA models, and add tests for the fixes.
7. Fix the "should also fix" items in `review.md`.

## 3. Hosting and deploy pipeline

### Hosting

**Decided 27 Nov 2026: Windows Consumption, like today.** The new function app goes in `rg-sharepoint-prod-flowcase-nva-int` in NIVA's subscription. This matches the existing app and the build config (`os("Windows")`, `Consumption`), so no Linux build changes are needed.
- **The 10-minute limit isn't destructive:** a run that times out simply continues the next night. Users already synced need few writes, so each night gets further.
- **Watch the first full run** (the migration), which could take longer than 10 minutes.
- **If the limit becomes a problem**, Flex Consumption is the fallback.

Earlier proposal, kept for reference: a **new** function app for NVA, created by the customer or in a resource group we're given.

| | Flex Consumption (proposed) | Consumption (Windows, like the build config today) |
|---|---|---|
| Timeout | 30 min default, unbounded maximum | 10 min maximum |
| Java | 8 to 25 | Not checked for this plan |
| Status | Microsoft's recommended serverless plan | Linux Consumption retires 30 Sep 2028; Windows not checked |

Flex removes the 10-minute limit, which matters most for the first full migration run.

**Settings for the new app:**

- **Runtime and Java:** runtime 4.x and Java 21.
- **Logging:** Application Insights enabled.
- **App settings:** `cvtoken`, `tagIdNva`, `cvPartnerUrl`, the dry-run flag set to on, and the allowlist.
- **`tagIdNva`:** the same custom tag category ID as the Cristin app's `tagIdCristin`. The tag on the CVs hasn't changed, since nobody has touched the old import. Read the ID from Flowcase: it's the `custom_tag_category_id` of the tag holding the researcher's Cristin person ID.

**Not yet checked:**

- whether the app needs build changes to run on Linux, since the build config says `os("Windows")`
- whether Flex works with the extension bundle

### Deploy pipeline

- **Deploy job:** `azure/login` with OIDC, no stored password, then `Azure/functions-action` with the package from CI. The Gradle plugin's `azureFunctionsDeploy` can also change app settings and runtime configuration, and the pipeline should only deploy code.
- **Identity:**
  - **Credential:** a managed identity or app registration, with a federated credential limited to this repo and its `production` environment.
  - **Role:** Website Contributor on this one function app only.
  - **Stored in GitHub:** only the client, tenant and subscription IDs.
- **Triggers:** a manual run (`workflow_dispatch`) and a published release. Don't deploy on every push to `main`.
- **Approval:** the GitHub environment `production` requires a reviewer from Item.
- **Concurrency:** one deploy at a time.
- **Fallback:** if they won't allow OIDC, use a publish profile stored as a GitHub secret, as `item-dashboard` does. It's a long-lived credential, and community reports say it fails on Flex.

The pipeline should never create resources or change app settings, so a pipeline mistake can't change the app's configuration or data.

## 4. Dry run in production

1. Deploy with the dry run on and no allowlist.
2. Trigger a run by hand and read the log.
3. Check:
   - every CV with the tag is reached
   - the planned deletes per user match what's expected
   - no NVA errors
   - the run time
4. Compare a few planned citations with the researchers' NVA pages.

## 5. Migration design and pilot

- **Cristin IDs:** map old Cristin IDs to NVA IDs (search parameter `cristin_identifier`, or `additionalIdentifiers`). Update entries in place where Flowcase allows changing `external_unique_id`, so order, hidden flags and starred entries survive. Test this first on a pilot CV.
- **Rate limit:** add throttling and retry on 429 for Flowcase (150 requests a minute, shared with the `xp-niva` import at 04:00).
- **Pilot:**
  1. Candidates A, B and C were proposed on 11 Nov (see `review.md`). Pick 1–2 of them, run the dry run for them first, and save copies of their current CVs.
  2. Run with writes on and the allowlist set to those researchers.
  3. Have NIVA's librarian, who offered to do it, and the researchers check the CVs.

## 6. Cutover

1. **Disable the Cristin function first**, on the same day.
2. Turn the dry run off and clear the allowlist.
3. Watch the first nights: run time, failures, and samples of CVs.
4. Keep the Cristin app disabled but not deleted until the NVA app has run cleanly for an agreed period.

## 7. Clean-up

- **README:** how to run locally, the dry run, the pipeline, logs and alerts, and the decisions taken.
- **Retire the Cristin app:** delete the Azure resources and archive the repo.
- **Update `xp-niva` docs:** `docs/flowcase-publication-integrations.md` and the "Other systems writing to Flowcase" section of `docs/cv-partner-employee-fixes.md`.

## Sources

- [Deploy to Azure Functions by using GitHub Actions](https://learn.microsoft.com/en-us/azure/azure-functions/functions-how-to-github-actions)
- [Azure Functions hosting options](https://learn.microsoft.com/en-us/azure/azure-functions/functions-scale)
- [Migrate Consumption plan apps to Flex Consumption](https://learn.microsoft.com/en-us/azure/azure-functions/migration/migrate-plan-consumption-to-flex)
- [Flex Consumption plan (docs source)](https://github.com/MicrosoftDocs/azure-docs/blob/main/articles/azure-functions/flex-consumption-plan.md)
- [Report of the Linux Consumption retirement dates](https://github.com/robhunter/agentdeals/issues/2457) (secondary source; confirm in Microsoft's docs or the portal)
- [Functions-action issue with Flex and .NET](https://github.com/Azure/functions-action/issues/245)
