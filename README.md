# NIVA-CVPARTNER-NVA-INTEGRATION

Kotlin Azure Function that syncs researcher publications from NVA to CVPartner, replacing the deprecated Cristin-based integration.

## Application

The application connects to NVA and CVPartner in multiple steps:

1. Gets all users from CVPartner (NIVA)
2. Gets each user's CV and extracts the NVA person ID stored on the user in CVPartner
3. Fetches publications from NVA for each user, filtered to supported [categories](src/main/kotlin/no/niva/cvpartner/nva/model/Publication/CategoryType.kt)
4. Groups publications by [type](src/main/kotlin/no/niva/cvpartner/nva/model/Publication) and takes 20 of each type
5. Creates / Updates / Deletes publications in CVPartner so that it reflects NVA

Each type is stringified in a different way based on how NIVA wants it to look, found in the `toString` method for that type.

### Starred publications

A user can "star" a publication in CVPartner (publications in CVPartner are called "Blog"). A starred publication will not be deleted, but will be updated if there is new data in NVA. Starred publications count towards the 20-per-type limit, so they may cause another publication to be excluded instead.

## Runtime

This is a Kotlin application that runs as an Azure Function.

The Azure Function starts from the [Functions](src/main/kotlin/no/niva/cvpartner/nva/Functions.kt) file. It runs once per day at 01:00 UTC. The function has a 10-minute timeout (the maximum for Consumption plan Azure Functions).

Logging is available in Application Insights in Azure.

## Environment variables

| Variable | Description |
|---|---|
| `cvtoken` | CVPartner API token |
| `tagIdNva` | CVPartner custom tag ID for NVA publications |
| `cvPartnerUrl` | CVPartner API base URL |
| `dryRun` | Optional. Writes to CVPartner only when set to `false`; otherwise the run only reads and logs the planned changes |
| `userAllowlist` | Optional. Comma-separated NVA person IDs to limit the run to; empty means every user |
| `nvaContactEmail` | Optional. Contact email sent to NVA in the `User-Agent` header, as Sikt's API README asks |

In production these are set in the Azure Portal under the Function's **Settings > Configuration > Application Settings**.

## Deploying

1. Install the Azure CLI and log in: `az login`
2. Copy `gradle.properties.example` to `gradle.properties` and fill in your Azure `subscriptionId` and `resourcegroup` (find them in the Azure Portal under the Function overview; function name is `Nva-CVPartner-Integration`)
3. Run: `./gradlew azureFunctionsDeploy`

## Lint

This project uses ktlint. Run before pushing:

```bash
./gradlew ktlintFormat
```
