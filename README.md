# jpostman

A desktop API client written in Java 25 and Swing, using [FlatLaf](https://www.formdev.com/flatlaf/)
for the look and feel and [RSyntaxTextArea](https://bobbylight.github.io/RSyntaxTextArea/) for code editing.

## Build and run

```sh
mvn package
java -jar target/jpostman-*-all.jar
```

### Faster startup

`./jpostman.sh` (macOS/Linux) or `jpostman.cmd` (Windows) starts the app with the JDK's
[AOT cache](https://openjdk.org/jeps/514), which makes the window open about twice as fast
(about 1.6 s down to 0.8 s in testing). The first start after each `mvn package` runs a short
training run: a window opens and closes by itself and writes `target/jpostman.aot` (about 50 MB).
Later starts reuse it. To do it by hand:

```sh
java -XX:+UseCompactObjectHeaders -XX:AOTCacheOutput=target/jpostman.aot -Djpostman.aotTraining=true -jar target/jpostman-*-all.jar
java -XX:+UseCompactObjectHeaders -XX:AOTCache=target/jpostman.aot -jar target/jpostman-*-all.jar
```

The cache only works with the same JDK and the same jar, so rebuild it after updating either.

The launchers also turn on [compact object headers](https://openjdk.org/jeps/519)
(`-XX:+UseCompactObjectHeaders`), which shrink every Java object by 4 bytes: a 200,000-item JSON
response took 67 MB instead of 76 MB in testing. Use the flag for both commands above, because
the cache must be created with the same setting.

Requires JDK 25 or newer. App data is stored in `~/.jpostman` (override with `-Djpostman.home=/path`).

## Features

- Request editor: method, URL, query params (kept in sync with the URL), headers and body.
- `Ctrl+Enter` (`Cmd+Enter` on macOS) sends the current request.
- Body types: raw (JSON, XML, text, HTML, JavaScript with highlighting and Beautify), multipart
  form-data (text and file fields), `x-www-form-urlencoded` and binary file. A matching
  `Content-Type` is added unless you set one yourself.
- Response viewer: colored status, time and size; body as Pretty (JSON/XML formatted), Raw or
  Preview (HTML and images); headers and cookies tables; copy or save the body. Cookies are kept
  for the session and sent on later requests.
- Tabs: open many requests at once (`Ctrl+T` new, `Ctrl+W` close, `Ctrl+Shift+W` close all, middle-click
  to close), rename/duplicate/close others/close all from the tab menu. Open tabs are restored on the next start.
- History: every sent request is listed in the sidebar by day (up to 500, filterable). Double-click
  to reopen one in a new tab.
- Collections: organize saved requests in collections and nested folders (drag and drop to move),
  with descriptions. The **Save** button next to Send saves the request to its collection or asks where to put it.
- Saved responses (examples): **Save response** in the response panel stores the response (status,
  headers, body) and the request as sent under the request in its collection, in
  `collections.json`. Examples appear under the request in the sidebar; double-click to view one.
  They are kept in Postman export/import (the item's `response` array).
- Environments and globals: `{{name}}` variables in URL, params, headers and body. Scopes are
  globals < collection variables < active environment. Dynamic variables: `{{$guid}}`,
  `{{$timestamp}}`, `{{$isoTimestamp}}`, `{{$randomInt}}`. Hover the URL to see it resolved.
- Import/export: File → Import… detects Postman collections (v2.0/v2.1), Postman environments and
  OpenAPI 3 / Swagger 2 (JSON or YAML). Export a collection as Postman or OpenAPI (YAML or JSON)
  from its context menu, and environments from File → Export environment…. Import cURL from the
  File menu or just paste a `curl …` command into the URL bar; "Copy as cURL" is on the tab menu.
- Code snippets (`</>` next to Send): cURL, Java (HttpClient), Python (requests), JavaScript (fetch),
  Go (net/http) and Rust (reqwest), with variables resolved.
- Auth: Basic, Bearer token, API key (header or query) and Digest (MD5/SHA-256, answers the 401
  challenge automatically). Requests can inherit auth from their folder or collection.
- API docs: right-click a collection → "Generate API docs…" to write a self-contained HTML page
  (sidebar, filter, light/dark) or Markdown (`.md`) with descriptions, params, headers, bodies,
  auth and example cURL commands.
- Themes: Light, Dark, macOS Light and macOS Dark (View → Theme, the toolbar button, or
  `Ctrl+Shift+L`). Code editors switch color schemes too, and the choice is remembered.

## Versioning

JPostman uses [semantic versioning](https://semver.org) (`MAJOR.MINOR.PATCH`): bug fixes bump
PATCH, new features bump MINOR, and breaking changes (such as a new `collections.json` format)
bump MAJOR. While the version is `0.x`, a MINOR bump can still break things.

- `dev` is where work lands, with `-SNAPSHOT` versions such as `0.2.0-SNAPSHOT`.
- `main` only gets releases. Each release is tagged `vX.Y.Z` on `main`, and its notes come from
  [CHANGELOG.md](CHANGELOG.md).
- Help → About shows the version, commit and build time of the running build.
