# Government of Yukon Forms Services Project

This is a project template for AEM-based applications. It is intended as a best-practice set of examples as well as a potential starting point to develop your own functionality.

## Modules

The main parts of the template are:

* core: Java bundle containing all core functionality like OSGi services, listeners or schedulers, as well as component-related Java code such as servlets or request filters.
* it.tests: Java based integration tests
* ui.apps: contains the /apps (and /etc) parts of the project, ie JS&CSS clientlibs, components, and templates
* ui.apps.structure: the repository structure package that defines the root paths the other packages install into
* ui.content: contains sample content using the components from the ui.apps
* ui.config: contains runmode specific OSGi configs for the project
* [ui.frontend:](ui.frontend/README.md) general Webpack + TypeScript front-end build that generates clientlibs
* ui.frontend.react.forms.af: React-based adaptive forms renderer (Webpack build that generates clientlibs)
* [ui.tests:](ui.tests/README.md) Cypress based UI tests
* dispatcher: Dispatcher configuration for AEMaaCS
* fonts: custom fonts package
* all: a single content package that embeds all of the compiled modules (bundles and content packages) including any vendor dependencies, and runs the AEMaaCS analyser (see Static Analysis)

## How to set up local development

Ensure node is install and its version is great or equal to v20.18.0+

    node --version
    v20.18.0

Install dev dependencies (only Husky, for the git hooks)

    npm install

Initialize Husky (commit hooks)

    npm run prepare

## How to commit code

Commit as usual (the pre-commit hook does not lint or format files)

    git commit -m "commit message here"

The pre-commit hook also prints a reminder (it does not block the commit) if you add new code, components or configs, or change `pom.xml`, without updating `README.md`.

Pull requests are pre-filled from `.github/pull_request_template.md`, which includes a short review checklist.

Run the following git push command would trigger mvn clean verify command to ensure it builds successfully before pushing to the git repo

    git push

## How to deploy code (Optional)

Add cloud manager origin

    git remote add cm-origin https://git.cloudmanager.adobe.com/governmentofyukon/yukon-forms-cloud/

Force push to dev branch on CM git repo to trigger deploy to DEV environment

    git fetch origin && git fetch cm-origin
    git push cm-origin refs/remotes/origin/dev:refs/heads/dev --force-with-lease=refs/heads/dev:cm-origin/dev

Force push to main branch on CM git repo to trigger deploy to STG environment

    git fetch origin && git fetch cm-origin
    git push cm-origin refs/remotes/origin/main:refs/heads/main --force-with-lease=refs/heads/main:cm-origin/main

## How to build

To build all the modules run in the project root directory the following command with Maven 3:

    mvn clean install

To build all the modules and deploy the `all` package to a local instance of AEM, run in the project root directory the following command:

    mvn clean install -PautoInstallSinglePackage

Or to deploy it to a publish instance, run

    mvn clean install -PautoInstallSinglePackagePublish

Or alternatively

    mvn clean install -PautoInstallSinglePackage -Daem.port=4503

Or to deploy only the bundle to the author, run

    mvn clean install -PautoInstallBundle

Or to deploy only a single content package, run in the sub-module directory (i.e `ui.apps`)

    mvn clean install -PautoInstallPackage

## Save and resume (Forms Portal drafts)

Authenticated users can save a draft of a long form and reopen it on the same site page (YUKONAEMF-81). See `docs/YUKONAEMF-81-save-resume-plan.md`.

- **Storage:** drafts are stored through the Unified Storage Connector (Tools › Cloud Services › Unified Storage Connector → Forms Portal → Azure). It isn't in Git; each environment needs its own configuration. To use Azurite locally, see §8.5 of the plan.
- **Page setup:** embed the form with "Adaptive Form - Embed" (`aemformscontainer`) **inline** ("Form covers entire width of the page" ticked). Place "Drafts and Submissions (Custom)" (`customdraftsandsubmissions`) on the same page. Add a "Save draft" button (Rule Editor → Save Form) to the form.
- **Resume:** clicking a draft, or its "Open" action, reloads the same page in the same tab with `?dataRef=service://FP/draft/<id>`.
- **`EmbeddedFormPrefillServlet`** (core): inside the embed, Adobe's form runtime requests `<embed>.af.prefilldata.json`. The servlet forwards that to the form's `guideContainer`. Without it the draft isn't restored, and on author the default POST servlet writes the query parameters onto the embed node. AEM only returns a draft to its owner.
- **Forked Adobe script:** `customdraftsandsubmissions/clientlibs/custom/js/draftsandsubmissions.js` is a copy of Adobe's Drafts & Submissions client script (Core Forms Components 3.0.172) with our filtering and resume changes; Adobe's version isn't loaded. On a Core Forms Components or Forms add-on upgrade, diff it against upstream and retest list, open and resume.
- **Don't use the iframe embed for this:** a page URL with `?dataRef=` makes Adobe's iframe embed template (Core Forms Components 3.0.172) return HTTP 500.
- **Repeatable entries in accordions:** AEM always turns on layout optimization for accordions, so an item is only drawn when it gets focus. Where an accordion has **Expand all / Collapse all** buttons, `clientlib-yukon/js/panel.js` replaces AEM's header click, so it draws the item itself (`_drawAccordionItem`) before showing it. Without that, entries 2+ that exist when the form loads (restored from a draft, or a panel with a minimum of 2) open empty.

## Directory lookups (ygDirectory)

Employee and department lookups for forms use the YG Directory API (https://api.gov.yk.ca/directory) through the `ygDirectory` form data model (YUKONAEMF-88). See `docs/YUKONAEMF-88-ygdirectory.md` for the design, the operations and the answers to the ticket's open questions.

- **`DirectoryService`** (core) keeps an in-memory copy of the directory on each AEM instance and refreshes it every 60 minutes by default (`YG_DIRECTORY_REFRESH_MINUTES`). A failed refresh keeps the last good copy. Nothing about staff is stored in the repository. The copy holds business contact information only (name, work email, title, org path, manager name and email), per the privacy approval; usernames, phone numbers and office addresses are dropped when the data loads.
- **`DirectoryLookupServlet`** serves the six operations at `/bin/yukon-forms/ygdirectory/*`. Only callers sending the shared key in `X-YG-Directory-Key` are served; the FDM sends it.
- **`DirectoryEndpointOverrideProvider`** sets the FDM data source's endpoint URL: `YG_DIRECTORY_FDM_ENDPOINT` if set, otherwise the instance's own URL from the Externalizer. The log says which (`ygDirectory FDM endpoint: … (from …)`).
- **`DirectorySignInFilter`** refuses `.af.dermis` calls to the `ygDirectory` FDM from anonymous users (403), so lookups only work for users signed in with MyYukon.
- **FDM:** `/content/dam/formsanddocuments-fdm/yukon-forms/ygdirectory`, data source `/conf/yukon-forms/settings/cloudconfigs/fdm/ygdirectory` (OpenAPI 3 spec in the cloud config). AEM caches both: after changing the spec or the model, update `jcr:lastModified` on the cloud config's `jcr:content` (the data source reloads on it, not on `cq:lastModified`) and `jcr:lastModified` on the FDM's `jcr:content` (or open and save each in the UI), or the FDM keeps returning the old fields.
- **Type-ahead:** the `employeelookup` component and the `fragEmployeeLookup` fragment (`/content/dam/formsanddocuments/yukon-forms/directory-lookup/frag-employee-lookup`). Test form: `.../directory-lookup/ygdirectory-test-form`.

Cloud Manager variables, per environment:

| Variable | Type | Value |
|---|---|---|
| `DIRECTORY_API_KEY` | Secret | YG Directory API subscription key (`Ocp-Apim-Subscription-Key`) |
| `DIRECTORY_API_BASE_URL` | Variable | Optional. YG Directory API address (default `https://api.gov.yk.ca/directory`). |
| `YG_DIRECTORY_FDM_KEY` | Secret | Any long random string; shared by the FDM and `DirectoryLookupServlet` |
| `YG_DIRECTORY_FDM_ENDPOINT` | Variable | Optional. The URL the FDM calls for `/bin/yukon-forms/ygdirectory`. Default: the instance's own URL from the Externalizer (author URL on author, publish URL on publish). |
| `YG_DIRECTORY_REFRESH_MINUTES` | Variable | Optional. Minutes between directory downloads, 5 to 1440 (default 60). |
| `YG_DIRECTORY_SEARCH_MAX_RESULTS` | Variable | Optional. Most results per search, 1 to 100 (default 10). |

Locally, start AEM with the same names exported (`export DIRECTORY_API_KEY=… YG_DIRECTORY_FDM_KEY=$(openssl rand -hex 24)`); without `YG_DIRECTORY_FDM_ENDPOINT` the FDM calls the Externalizer's URL (`http://localhost:4502` on a local author). Without `YG_DIRECTORY_FDM_KEY` the endpoint refuses every request, and searches report `unavailable`.

## Local AEM Forms setup

Some AEM Forms features need extra local setup on top of the AEM SDK quickstart.

### PDF generation (Document of Record)

The Forms add-on SDK renders PDFs (Document of Record, Output service) in a separate Docker container, `forms-native-sdk` on port 8007. If it isn't running, PDF generation fails with `Error getting shared temp directory, check whether the SDK started successfully` (`Connection refused`).

Start it from the extracted Forms add-on SDK folder (needs Docker), pointing `AEM_HOME` at your AEM author directory:

    export AEM_HOME=/path/to/aem/author
    ./sdk.sh start

`sdk.sh` calls the legacy `docker-compose` command. If you only have `docker compose` (Docker Desktop), install it with `brew install docker-compose`. The containers don't restart on their own after a reboot, so start them again before testing PDFs. Start them **after** AEM is up: AEM empties `crx-quickstart/temp` at startup, which deletes `temp/sdk`, the folder shared with the container, and PDFs then fail with `NoSuchFileException …/temp/sdk/rf_temp_dir…`. If that happens, stop and start the SDK again. Check they're running with:

    docker ps | grep forms-native-sdk

### Email (Send Email submit action)

AEM sends email through the Day CQ Mail Service. Its config (`ui.config/.../com.day.cq.mailer.DefaultMailService.cfg.json`) is set up for AEMaaCS: host and port come from the env vars `AEM_PROXY_HOST` and `SMTP_PORT`, the password from the secret `EMAIL_PASSWORD`, and STARTTLS is required. Without those env vars, local AEM tries `proxy.tunnel:30587` and email fails.

To test email locally without a real mail server, run [Mailpit](https://mailpit.axllent.org/), which catches every email and shows it, attachments included, at http://localhost:8025:

1. Start Mailpit with STARTTLS, using a certificate for `localhost` that the AEM JVM trusts (add it to the trust store passed with `-Djavax.net.ssl.trustStore`). It accepts any username and password:

       docker run -d --name mailpit -p 127.0.0.1:1025:1025 -p 127.0.0.1:8025:8025 \
         -v /path/to/certs:/certs:ro axllent/mailpit:v1.20 \
         --smtp-tls-cert /certs/cert.pem --smtp-tls-key /certs/key.pem --smtp-require-starttls --smtp-auth-accept-any

2. Start AEM with these env vars, so the repo config stays unchanged:

       export AEM_PROXY_HOST=localhost SMTP_PORT=1025 EMAIL_USERNAME=local

3. Submit a form whose submit action is "Send Email". The email and its Document of Record appear in Mailpit.

### Adobe Fonts for form themes

The Yukon form themes use the Adobe Fonts (Typekit) configuration `yg-fonts`. If it doesn't exist locally, forms using those themes fail to render (`TypekitConfiguration ... is null`). Create it under Tools > Cloud Services > Adobe Fonts in `/conf/global`, with name `yg-fonts` and kit ID `plb4eig` (the kit imported by `ui.apps/.../clientlibs/clientlibs-forms/theme-base-clientlibs/yukon-default-theme/css/style.css`).

## File Attachment (Custom)

`yukon-forms/components/adaptiveForm/customfileupload` extends AEM's Foundation File Attachment. It shows each file's size, a total row under the list (display only), and authorable messages.

- **Check order per added file:** file type (AEM's check, AEM's message), then file name characters, then a duplicate name (a file named like an attached one, ignoring case, isn't added: the submission identifies files by name), then the Maximum file size, then the Maximum total size. A file stops at its first failed check and gets its own message; valid files are added in selection order. The Required check is AEM's, unchanged.
- **Maximum total size (MB)** (Validation tab, optional): when set, a file that would push the total of the listed files over it isn't added (`current total + file > maximum`). With several files picked at once, each is checked against the total including the ones added before it. Same binary MB as the Maximum file size. Blank: the total shows but isn't checked. Attachments restored from a draft count once their size is known.
- **Server-side total check:** `FileUploadTotalSizeFilter` checks the Maximum total size again on submit (`.af.submit`, `.af.signSubmit`, `.af.agreement`), since the browser check can be bypassed. For each field of this component with a limit, it adds up the sizes of the field's file parts in the request (from `fileAttachmentMap`); over the limit, it answers 400 with a server-side validation error on that field, and the submit action doesn't run. Files not re-sent with the submission aren't counted. The message is fixed (English or French by the page's language, see below), not authorable. The submit goes to the form itself, so the language comes from the page in the `Referer` header.
- **Sizes:** limits are compared on raw bytes. AEM's Maximum file size uses binary MB (1 MB = 1,048,576 bytes), so the display does too. `formatSize(bytes, locale, base)` in `yukon-forms.utils` always rounds up: under 1 KB shows `1 KB`, then whole KB, then MB with one decimal (`5.7 MB`; French `5,7 Mo`). The total is the sum of raw bytes, formatted once.
- **Messages** (Validation tab; blank uses the default in the page's language). The script picks the default from `<html lang>` in the browser: inline, that's the Sites page the form is embedded in; in an iframe, the form takes the page's locale (`.iframe.fr.html`); a form opened directly uses its own locale (e.g. `?afAcceptLang=fr`). It isn't picked on the server because AEM caches the form's HTML by form path and locale, not by the page it's embedded in. The validation summary picks its default texts the same way. Only the server-side total check (above) works out the language on the server (`FormLanguage`): a submit isn't cached, and its `Referer` is the page.

  | Message | Placeholders |
  |---|---|
  | File name not allowed (`fileNamePatternMessage`) | `{fileName}`, `{size}` |
  | Duplicate file (`msgDuplicateFile`) | `{fileName}`, `{size}` |
  | File too large (`msgFileTooLarge`) | `{fileName}`, `{size}`, `{maxSize}` |
  | Total too large (`msgTotalTooLarge`) | `{fileName}`, `{size}`, `{maxTotal}` |
  | Total row (`msgTotal`) | `{total}` |

  `fillMessagePlaceholders(template, values, locale)` in `yukon-forms.utils` fills them; A placeholder without a value is left out, with any `()` or quotes around it. In French, the spaces inside « » and before `:` `;` `?` `!` become non-breaking.
- **Messages on screen** show at the bottom of the box, under the total row, and the box turns red. There's one per rejected file, and the button's `aria-describedby` points to them. They clear on the next add or remove. With **Show Alert Message** ticked, they show in one browser alert instead.
- **Save and resume:** a resumed draft gives AEM only each attachment's name and link, and the link is on Azure storage, which the browser can't read a size from without CORS. So the widget keeps each field's sizes in the form's `afSubmissionInfo` (`yfFileSizes`), which is saved with the draft. AEM doesn't load it back, so on resume the widget reads it from the draft (`.af.prefilldata.json?dataRef=service://FP/draft/<id>`, the request AEM makes to load a draft). The draft's data is XML, or JSON for forms bound to a Form Data Model or JSON schema (`afData.afSubmissionInfo.yfFileSizes`); both are read. Drafts saved without it fall back to a 1-byte `Range` request to the link. The total stays hidden until all sizes are known. AEM draws restored rows before the widget is patched, so the patch adds their sizes afterwards.

## Adaptive form custom functions

Custom functions for the Foundation adaptive form Rule Editor live in `ui.apps/.../clientlibs/clientlib-yukon` (category `yukon-forms.custom`). They include `validatePHN`, `validateDateByDaysPassed`, `calculatePug`, `downloadDorPreview` and `previewDorInNewTab`. A form uses them by listing the category in its container's **Client Library Category** (`clientLibRef`).

Set **one** category there, normally `yukon-forms.custom`. Server-side validation loads only a single client library: it treats a comma-separated list as one (non-existent) category name, and it doesn't load dependencies. Custom functions used by validation rules then don't exist on the server, and valid submissions are rejected. The browser still gets `yukon-forms.utils` and `yukon-forms.typeahead`, because `yukon-forms.custom` declares them as dependencies.

### Choices that depend on another field (Building UP activity type)

`getFieldOptions(fieldName)` ("Get options of field") returns the choices authored on another radio button, dropdown or checkbox field, so a "Set Options of" rule can copy them. Authors keep editing the choices on that field; no code change is needed.

Building UP uses it for Activity type. A single radio, `activityType`, is bound to `activities/type`. It has no choices of its own. One hidden, unbound radio per activity category holds that category's choices, e.g. `skillsDevelopmentActivityType`. One visual rule per category sets the choices: "Set Options of activityType to **Function Output** → Get options of field("skillsDevelopmentActivityType") When activityCategory is equal to Skills development". The French form does the same, with French labels on its hidden radios.

A single bound radio keeps each activity's type when a draft is resumed. Unbound fields inside a repeatable panel are saved once for all entries, so the last entry's value would overwrite the others. Binding several radios to the same field doesn't work either: the last one wins.

- The function shows in the "Set Options of" picker only while its JSDoc has an untyped `@param {*}` and no typed `@return`. The picker list loads as you scroll.
- Type the field name as text. A field picked as the argument passes its value, not its name.
- AEM ignores an options list with fewer than 2 items, so "Labour market information" (only "Research") can't use it. The form hides the bound radio for that category, sets it to "Research" with a Set Value rule, and shows a separate unbound one-option "Research" radio instead. The review summary skips hidden and disabled fields, and Foundation forms ignore a field's read-only setting, so that one-option radio is what users and the review step see.

### Download the submission PDF before submitting

`downloadDorPreview(fileName, allowInvalid)` downloads the form's submission PDF (Document of Record) for the data entered so far, without submitting. Add a button to the form, typically on the last panel before Submit, with a click rule that calls the function. In the visual Rule Editor, use "When [button] is clicked" → **Function Output** → "Download submission PDF before submitting", with an optional file name; no Code Editor is needed. The generated code is e.g. `downloadDorPreview("my-application.pdf")`.

By default the function first validates the whole form, the same way Submit does. If any field is invalid, no PDF is generated: the user sees the inline errors and the focus moves to the first invalid field, even on another panel. To allow the PDF while the form has errors, pass `true` as the last input (`allowInvalid`), e.g. `downloadDorPreview("my-application.pdf", true)` or `previewDorInNewTab(true)`. Only `true` (or the text `"true"`) turns the validation off; an empty value or `false` keeps it. Existing buttons don't pass it, so they validate.

The downloaded file is named `<name>-YYYYMMDD-HHmmss.pdf` in the user's local time, so repeated downloads don't share a name. `<name>` is the file name given (without `.pdf`), or the form's page name if none is given, e.g. `update-yhcip-information_e-20261023-142530.pdf`.

It posts the current data from `guideBridge.getDataXML()` to AEM's built-in endpoint `/adobe/forms/af/dor/{id}`. The PDF is the same one the form emails on submit, so the form needs a Document of Record configured. The existing dispatcher filter for `/adobe/forms/*` covers the endpoint.

To show the PDF in a new browser tab instead of downloading it, call `previewDorInNewTab(allowInvalid)` (Rule Editor: "Preview submission PDF in a new tab before submitting"). It validates the same way as above, before opening the tab, so an invalid form leaves no empty tab. It opens the tab during the click, so pop-up blockers allow it, then loads the PDF into it when it's ready. If the browser still blocks the tab, it downloads the PDF instead, named after the form's page as above (e.g. `update-yhcip-information_e-20261023-142530.pdf`).

## Testing

There are three levels of testing contained in the project:

### Unit tests

This show-cases classic unit testing of the code contained in the bundle. To
test, execute:

    mvn clean test

### Integration tests

This allows running integration tests that exercise the capabilities of AEM via
HTTP calls to its API. To run the integration tests, run:

    mvn clean verify -Plocal

Test classes must be saved in the `src/main/java` directory (or any of its
subdirectories), and must be contained in files matching the pattern `*IT.java`.

The configuration provides sensible defaults for a typical local installation of
AEM. If you want to point the integration tests to different AEM author and
publish instances, you can use the following system properties via Maven's `-D`
flag.

| Property | Description | Default value |
| --- | --- | --- |
| `it.author.url` | URL of the author instance | `http://localhost:4502` |
| `it.author.user` | Admin user for the author instance | `admin` |
| `it.author.password` | Password of the admin user for the author instance | `admin` |
| `it.publish.url` | URL of the publish instance | `http://localhost:4503` |
| `it.publish.user` | Admin user for the publish instance | `admin` |
| `it.publish.password` | Password of the admin user for the publish instance | `admin` |

The integration tests in this archetype use the [AEM Testing
Clients](https://github.com/adobe/aem-testing-clients) and showcase some
recommended [best
practices](https://github.com/adobe/aem-testing-clients/wiki/Best-practices) to
be put in use when writing integration tests for AEM.

## Static Analysis

The `all` module runs the AEMaaCS analyser (`aemanalyser-maven-plugin`) on the project for deploying into AEMaaCS. It is automatically
run when executing

    mvn clean install

from the project root directory. Additional information about this analysis and how to further configure it
can be found here https://github.com/adobe/aemanalyser-maven-plugin

### UI tests

They test the UI layer of your AEM application using Cypress.

Check the README file in the `ui.tests` module for more details.

## ClientLibs

The frontend module is made available using an [AEM ClientLib](https://helpx.adobe.com/experience-manager/6-5/sites/developing/using/clientlibs.html). When executing the NPM build script, the app is built and the [`aem-clientlib-generator`](https://github.com/wcm-io-frontend/aem-clientlib-generator) package takes the resulting build output and transforms it into such a ClientLib.

A ClientLib will consist of the following files and directories:

- `css/`: CSS files which can be requested in the HTML
- `css.txt` (tells AEM the order and names of files in `css/` so they can be merged)
- `js/`: JavaScript files which can be requested in the HTML
- `js.txt` (tells AEM the order and names of files in `js/` so they can be merged
- `resources/`: Source maps, non-entrypoint code chunks (resulting from code splitting), static assets (e.g. icons), etc.

## Maven settings

The project comes with the auto-public repository configured. To setup the repository in your Maven settings, refer to:

    http://helpx.adobe.com/experience-manager/kb/SetUpTheAdobeMavenRepository.html

## Tail error.logs on Cloud Manager/AEMaaCS via aio CLI
```
❯ node --version
v20.18.0

❯ npm install -g @adobe/aio-cli

❯ aio --version
@adobe/aio-cli/10.3.1 darwin-arm64 node-v20.18.0

❯ aio plugins:install @adobe/aio-cli-plugin-cloudmanager

## [Optional], remove existing aio config
❯ rm -f ~/.config/aio

## [Optional], log out from previous session
❯ aio logout

## Login, -f is optional
❯ aio auth login -f

## Select Yukon Org
❯ aio cloudmanager:org:select

## List Programs
❯ aio cloudmanager:list-programs

## Set Program
❯ aio config:set cloudmanager_programid <programId>

## List Environments
❯ aio cloudmanager:list-environments

## List Available Log Options for DEV
❯ aio cloudmanager:list-available-log-options <environmentId>

## Tail error log
❯ aio cloudmanager:tail-log <environmentId> author aemerror

```
