# YUKONAEMF-88: ygDirectory lookups

Summary note for the vendor deliverables: the `ygDirectory` form data model, the `fragEmployeeLookup` type-ahead fragment, the test form, and how the ticket's open questions were resolved against the YG Directory API.

## YG Directory API (as found, 2026-11-16)

- Base URL `https://api.gov.yk.ca/directory`, on Azure API Management. Public, reachable from AEM as a Cloud Service without Advanced Networking. Auth: subscription key in the `Ocp-Apim-Subscription-Key` header.
- Three endpoints, each returning its whole list. There is no search, paging or lookup by email; `?department=` is the only filter.

| Endpoint | Records | Size | Content |
|---|---|---|---|
| `/departments` | 25 | 1 KB | Department names |
| `/divisions` | 713 | 141 KB | One row per level: `department`, `division`, `branch`, `unit` (lower levels null) |
| `/employees` | 5,407 | 4.4 MB | `first_name`, `last_name`, `full_name`, `email`, `department`, `division`, `branch`, `unit`, `title`, `manager`, `username`, phone and office fields |

- No ID fields. `full_name` is not a display name: it is `First.Last`, the same as the email's local part. `manager` holds the manager's `full_name`.
- Some names carry extra spaces (136 in `/divisions`); every value is trimmed.

## Design

Because the API can't search, sort or look up by email, and an AEM Cloud FDM can only call REST, SOAP or OData services, the six operations are implemented in AEM and the FDM calls them over REST:

```
form (browser) ─ Invoke Service ─▶ <form>.af.dermis ─▶ ygDirectory FDM (REST, OpenAPI 3)
   ─▶ https://<this environment>/bin/yukon-forms/ygdirectory/<operation>   (X-YG-Directory-Key)
   ─▶ DirectoryLookupServlet ─▶ DirectoryService (in-memory copy, hourly by default) ─▶ YG Directory API
```

- The API key never reaches the browser. The browser only calls the form's `.af.dermis` endpoint.
- Lookups are for signed-in users only. `DirectorySignInFilter` refuses `.af.dermis` calls to the `ygDirectory` FDM from anonymous users with 403, which the type-ahead reports as `unavailable`. On publish, MyYukon (SAML) is the only way to sign in.
- Only business contact information is kept in memory: first and last name, work email, job title, the org path (department, division, branch, unit) and the manager's name and email. Usernames, phone numbers, office addresses and every other API field are dropped when the data loads; the manager is resolved at load time and the API's `full_name` and `manager` values are not kept (a record with no first or last name uses its `full_name`, dots as spaces, as its display name).
- Each AEM instance downloads `/divisions` and `/employees` when it starts and every 60 minutes by default (Cloud Manager variable `YG_DIRECTORY_REFRESH_MINUTES`, 5 to 1440). If a download fails, the previous copy stays in use. If there is no copy yet (the API was down when the instance started), the operations answer HTTP 503 at once, which forms see as a failed service call, and a request starts a new download in the background, at most once a minute. Requests never wait for a download, so the form's error handler runs within the board's 10 s.
- AEM only lets a field invoke FDM operations that its own rules reference. The type-ahead calls `searchEmployees` from `empSearch`, so `empSearch` carries an inert `initScript` naming that operation. Don't remove it.
- Logs name the operation only; no keyword, name or email is logged. A failed refresh logs the endpoint and HTTP status, or only the exception type (a parse error could quote the response).
- AEM caches the OpenAPI spec and the FDM model. After changing either, update `jcr:lastModified` on the cloud config's `jcr:content` (the data source reloads on this one, not on `cq:lastModified`) and `jcr:lastModified` on the FDM's `jcr:content` (all set in the repo), or open and save each in the UI.
- The `ui.content` filters use `mode="merge"`, so a deploy doesn't update the FDM, the cloud config or the forms once they exist on an environment. Install changes to them with a package, or make them in the UI.

## Privacy approval

Approved under the existing AEM and Adobe Sign PIA (HPW eServices, March 2026). Under ATIPP Act s. 3(a), an employee's business contact information is not personal information, and it is already public on the Find a government employee site. Conditions, and how they are met:

| Condition | How |
|---|---|
| Store business contact information only | `DirectorySnapshot` keeps name, work email, title, org path and manager name and email; other API fields are dropped while parsing: each record is copied into a `Position` holding only those fields (unit test `keepsBusinessContactInformationOnly` checks that no dropped field reaches any output). |
| No PII in logs | Logs name the operation, counts, and for a failed refresh the endpoint and status or the exception type only. |
| Search only on forms where the user is signed in with MyYukon | `DirectorySignInFilter` (403 for anonymous users). RAP and LDF require MyYukon sign-in before the form. |

## Multiple positions

Some people hold more than one position: same email, a different title and department, often a different manager. In the API data of 2026-11-19, 10 people hold 30 positions (up to 5 each); title and department always tell them apart.

- `searchEmployees` returns each position as a separate result with its `title`.
- The type-ahead shows "email · title · department" under each name, and the selected value reads "First Last, Title (email)".
- Selecting a result stores only the email (`empSelectedEmail`), as the requirement asks: the form doesn't keep which position was picked.
- `getEmployee` takes the optional `title` and `department` to return that position's org path and manager. Without them, or if they match none, it returns the person's first position by title, and its `title` says which. A rule that calls `getEmployee` with the email from the type-ahead therefore gets the first position of these 10 people, not necessarily the one selected.

## Operations

Every operation returns empty values (empty strings, an empty list, `count` 0) with HTTP 200 when nothing matches, or when an input is empty or missing. All inputs are optional in the FDM, so a rule that fires on a cleared field (for example a division emptied by its department's rule, or `empSelectedEmail` emptied when the user types again) gets an empty result rather than an error. All matching ignores case, accents and surrounding spaces.

| Operation | Input | Output |
|---|---|---|
| `searchEmployees` | `keyword` (3+ characters, not counting spaces, commas or semicolons) | `employees` (up to the maximum, 10 by default: `full_name`, `first_name`, `last_name`, `email`, `title`, `department`), `count` (returned), `total` (matches) |
| `getEmployee` | `email`; optional `title`, `department` (pick the position) | `first_name`, `last_name`, `email`, `title`, `department`, `division`, `branch`, `unit`, `manager_first_name`, `manager_last_name`, `manager_email` |
| `getDepartments` | — | `names`, `count` |
| `getDivisions` | `department` | `names`, `count` |
| `getBranches` | `department`, `division` | `names`, `count` |
| `getUnits` | `department`, `division`, `branch` | `names`, `count` |

In the FDM the operations appear as `GET /bin/yukon-forms/ygdirectory/<operation>`, described by the operation name.

`searchEmployees` matches employees with a word in their first name, last name or email that starts with each typed word: `ada lov` finds Ada Lovelace, `lov` too, `velace` doesn't. A typed email prefix such as `ada.lovelace@` also matches. Results are sorted by last name, then first name, then email, title and department.

## Open questions (TBCs) resolved

| Question | Resolution |
|---|---|
| Verify the API against the assumptions (operation names, parameters) | The API has three list endpoints only (above). The six operations, their names and parameters are provided by AEM as specified in the ticket. |
| Downstream fields | Name and email identify the employee. Forms also get the title and org path, and `getEmployee` the manager's name and email. No phone or office details. |
| Active employees only; filtering inactive/vacant records | The API has no status field and no vacant or placeholder names were found, so every record with an email is treated as active. Records without an email are left out. 20 records share a one-character placeholder `username`, but they have real names and emails, so they are kept. Rechecked on 2026-12-03 against live `/employees` (5,416 records): none of the 24 fields is a status, vacancy or end-date field; no record has an empty email, a blank name, or "vacant"/"vacancy"/"TBD" in its name or title; `?status=active`, `?active=true` and `?includeInactive=false` are ignored (same 5,416 records). 123 records have an email outside `yukon.ca` (Workers' Safety and Compensation Board, Water Board, Legislative Assembly, Elections Yukon, courts); they are kept. Vendor to confirm in the API spec that no status field or parameter exists. |
| Email lookup endpoint, or shape `getEmployee` via keyword search | There is no email endpoint. `getEmployee` looks the email up in the cached copy, ignoring case. |
| Manager name resolution | `manager` holds the manager's `full_name` (`First.Last`). It is matched against employees' `full_name`, ignoring case; several positions of one person count as one person. 4,260 of 4,358 managers match exactly one employee. When several people share the name, the one in the same department is used; if that is still ambiguous, or nobody matches, the manager values are empty. |
| Source of the branch and unit lists | `/divisions`: `getBranches` and `getUnits` filter its rows by the parent names. Every employee's organization path exists there. |
| `full_name` in `searchEmployees` | Returned as the display name "First Last" built from `first_name` and `last_name`, because the API's `full_name` is `First.Last`. |
| No employee ID | Confirmed: the API has no ID field. Email identifies the person; with several positions, email, title and department identify the position. |
| Missing levels (divisions without branches or units) | `getBranches` and `getUnits` return `names` empty and `count` 0 with HTTP 200, also when a parent is empty or missing. `getUnits` lists the units of a branch. In the `/divisions` data of 2026-11-23 (713 rows) every unit has a branch and every branch a division, so no unit is left out. |

## Differences from the boards

The build follows the boards of 2026-11-16 except where later client decisions changed them:

| Board | Built | Reason |
|---|---|---|
| Selected value "First Last (email)" | "First Last, Title (email)" | Multiple positions |
| Option line 2 "email · department" | "email · title · department" | Multiple positions |
| `getEmployee` input `email` | `email`, plus optional `title` and `department`; output adds `title` | Multiple positions; forms need the title |
| `searchEmployees` output without `title` | Adds `title` | Multiple positions |
| Manager: the single exact name match in the same department | The single person with that name in any department; when several share it, the one in the same department; otherwise empty | Finds managers in other departments; ambiguous names still give empty values |
| "The YG Directory API is public and returns no personal information" | Lookups need MyYukon sign-in; only business contact information is kept, logs are PII-free | Privacy approval |
| Max 10 options | Configurable, 10 by default | Requested |
| Operations named `searchEmployees`, `getEmployee`, … | In the rule editor they are named `GET /bin/yukon-forms/ygdirectory/searchEmployees` and so on, with the short name as their description | AEM names OpenAPI 3 operations by method and path |
| Matched text bold on line 1 | Also bold in the email on line 2 | Search matches the email too |
| Live region "{n} results available" | Same, followed by the count line ("Showing {n} of {total} results. …") when there are more results | The count line in the list is hidden from screen readers; they hear it here |
| Test form can be a copy of the RAP form | A separate test form | Allowed by the board |
| "Search for an employee" shown as required (*) | Not required by default | Fragment properties apply to every form that uses it; eServices decides per form |

## Type-ahead fragment `fragEmployeeLookup`

- `empSearch` (component `yukon-forms/components/adaptiveForm/employeelookup`; label "Search for an employee", help text "Type at least 3 letters of the employee’s first name, last name or email address, then select the employee from the list." behind the "?" icon and the same text as a prompt under the input (the short description, in a tan box), no placeholder, not required), and hidden `empSelectedEmail` and `empSearchStatus`. Nothing else: no other output fields, no fallback, no per-form settings.
- Searches from 3 characters, 300 ms after the last keystroke, with a 10 s timeout, through `searchEmployees`.
- List: line 1 "First Last" with the matching parts in bold (also in the email on line 2); line 2 "email · title · department", muted. A person with several positions appears once per position. Up to the maximum number of results (10 by default; Cloud Manager variable `YG_DIRECTORY_SEARCH_MAX_RESULTS`, 1 to 100), then "Showing {n} of {total} results. Keep typing to narrow the list."
- WAI-ARIA combobox: `role="combobox"`, `aria-autocomplete="list"`, `aria-expanded`, `aria-controls`, `aria-activedescendant` (always present: the highlighted option's id, or empty when none is highlighted, as in the WAI-ARIA example; it gets a value once Up/Down highlights an option); the list is a `listbox` of `option`s. Up/Down highlight (light blue-green background, dark text), Enter selects, Esc closes the list (and the no-match message) and keeps the typed text. Only Enter or a click selects: Tab moves on without picking the top result or the highlighted one (it puts back the typed text), and Right-arrow doesn't fill in a result. Focusing the field again after a selection doesn't search. A polite live region announces "{n} results available", followed by the count line when there are more results.
- No match: "No employees match “{text}”. Check the spelling or search by email address." in the list area (a box styled like the results list), and `empSearchStatus` = `noResults`.
- Error, timeout or user not signed in: `empSearchStatus` = `unavailable`, with no message (the form's own rules show the fallback).
- Selection: shows "First Last, Title (email)", sets `empSelectedEmail` and `empSearchStatus` = `ok`. Typing again clears `empSelectedEmail`.
- Both outputs are ordinary hidden fields, so form rules can start from "When … is changed". The script sets them with `guideBridge.setProperty`, which runs those rules and calculations; assigning `field.value` directly doesn't, in this AEM version.
- Text without a selection fails validation with "Select an employee from the list" (`validateExp` on `empSearch`, which finds the email field from its own name, so it also works with a prefix; also checked on the server when the form has server-side validation enabled).
- Messages (no results, more results, results announcement, "Select an employee from the list") are in the script, in English and French; the script reads the language from `<html lang>` in the browser. Embedded forms are inline, so that is the Sites page's language. A form opened directly (its `/content/dam/formsanddocuments/...` or `/content/forms/af/...` URL) uses the form's own locale, for example `?afAcceptLang=fr`. It isn't worked out on the server because AEM caches the form's HTML by form path and locale, not by the page it is embedded in, so the first page to render the form would decide the language for every page. French wording to be confirmed by the translator. There's no per-form setting. The label and help text are fragment properties in English: a French form that needs them in French uses a French copy of the fragment.
- Whether the field is required is a fragment property too, so it applies to every form that uses the fragment. It is not required by default; a form that needs it required uses its own copy of the fragment with `empSearch` marked required.
- The fragment can sit in any panel of any form, once per form. AEM keeps every field with the same name in sync across the whole form (the server lists such names in the form's `repeatBindRef`, and the runtime links them), so two copies of the fragment on one form share all three fields: picking in one fills the other, and typing in one clears both. Making the copies repeatable panels doesn't change this (checked on AEM 2026.11). For a second lookup, prefix the three names: add the Employee Lookup component and two hidden text boxes named, for example, `mgrEmpSearch`, `mgrEmpSelectedEmail` and `mgrEmpSearchStatus`. The script finds the outputs by replacing `empSearch` at the end of the field's name (any case), in the same panel. The FDM, the operation, 3 characters, 300 ms and 10 s are fixed in the component.

## Test form

`/content/forms/af/yukon-forms/directory-lookup/ygdirectory-test-form`:

1. A `fragEmployeeLookup` instance and a second lookup with prefixed names (`mgrEmpSearch`, `mgrEmpSelectedEmail`, `mgrEmpSearchStatus`), with their outputs shown, and a Validate button.
2. `searchEmployees`: keyword, count, total and the returned employees.
3. `getEmployee`: the email is filled from the first lookup's selection, or typed; title and department are optional and typed.
4. `getDepartments` → `getDivisions` → `getBranches` → `getUnits` as chained drop-downs, with each list's count.

Type-ahead states: 1 to 4 and 3C appear by using the first lookup. For 3B (`unavailable`), open the published form signed out and type 3 letters: the lookup is refused and the status field shows `unavailable`.

Its rules clear each lower list with `x.value = null;` before `x.items = [];`. In the other order the drop-down widget keeps the selected option, so a department without divisions still offered the previous department's division. Rules that empty a drop-down must clear the value first.

Its division and branch rules call the next operation only when the field has a value (`if (this.value) { … }`). Since the inputs became optional this only saves a call: without it, the next list is simply empty. The counts of the lower lists keep their last value when a parent is cleared.

Its rules use the code the rule editor's Invoke Service generates (`guidelib.dataIntegrationUtils.executeOperation` / `setOptionsFromService`), so they open in the code editor rather than the visual editor. The search button is the exception: it uses `executeOperationV2` with its own callback to list the returned employees in one text field.

## Deployment

The code (component, script, client libraries) deploys with the pipeline as usual. The fragment and the test form (`/content/forms/af/yukon-forms/directory-lookup`) do not: `ui.content` installs `/content/forms/af/yukon-forms/` with `mode="merge"`, which adds missing nodes but never changes or removes existing ones, so an environment that already has the fragment keeps its old version.

To update the fragment on an environment, install the content package `yukon-forms.directory-lookup` (group `yukon-forms`) manually in Package Manager, after the matching code is deployed. It replaces `/content/forms/af/yukon-forms/directory-lookup` (edits made there in AEM are lost) and merges `/content/dam/formsanddocuments/yukon-forms/directory-lookup`. Then refresh the cached HTML of each form that uses the fragment (save the form, or update its `jcr:lastModified`); until then it loads a client library that no longer exists.

Where Package Manager isn't available (on DEV it answers 406), download the fragment and the test form from Forms & Documents on an instance that has the right version, upload the zip with Create → File Upload, and publish both.

## Configuration

See README, "Directory lookups (ygDirectory)", for the Cloud Manager variables (`DIRECTORY_API_KEY`, `YG_DIRECTORY_FDM_KEY`, and the optional `DIRECTORY_API_BASE_URL`, `YG_DIRECTORY_FDM_ENDPOINT`, `YG_DIRECTORY_REFRESH_MINUTES` and `YG_DIRECTORY_SEARCH_MAX_RESULTS`). The FDM data source can only hold a fixed URL, so it is set per environment: the endpoint by `DirectoryEndpointOverrideProvider` (the variable if set, otherwise the instance's own URL from the Externalizer: author URL on author, publish URL on publish), the key by `OsgiConfigurationOverrideProvider~ygdirectory`; the dispatcher allows `/bin/yukon-forms/ygdirectory/*` (rule `/0120`) and forwards the `X-YG-Directory-Key` header (`clientheaders.any`). Without that header entry the servlet answers 401 on publish.
