# Changelog

All notable changes to JPostman are listed here, grouped by release. Versions follow
[semantic versioning](https://semver.org); see "Versioning" in the README.

## [Unreleased]

## [0.2.0] - 2026-12-24

### Added

- Close all tabs, from the File menu (`Ctrl+Shift+W`) or the tab menu
  ([#35](https://github.com/roysitumorang/jpostman/pull/35)).

### Changed

- Updated RSyntaxTextArea to 4.1.0 and Jackson to 2.23.1.

## [0.1.0] - 2026-12-07

First release.

### Added

- Request editor with method, URL, query params kept in sync with the URL, headers and body;
  `Ctrl+Enter` sends ([#1](https://github.com/roysitumorang/jpostman/pull/1)).
- Body types: raw (JSON, XML, text, HTML, JavaScript), multipart form-data, `x-www-form-urlencoded`
  and binary file ([#2](https://github.com/roysitumorang/jpostman/pull/2)).
- Response viewer with Pretty, Raw and Preview modes, headers and cookies
  ([#3](https://github.com/roysitumorang/jpostman/pull/3)).
- Request tabs, restored on the next start ([#4](https://github.com/roysitumorang/jpostman/pull/4)).
- Request history sidebar, grouped by day ([#5](https://github.com/roysitumorang/jpostman/pull/5)).
- Collections with nested folders and drag and drop ([#6](https://github.com/roysitumorang/jpostman/pull/6)).
- Environments, globals and `{{variable}}` substitution, including dynamic variables
  ([#7](https://github.com/roysitumorang/jpostman/pull/7)).
- Import and export for Postman collections and environments, OpenAPI 3 / Swagger 2 and cURL
  ([#8](https://github.com/roysitumorang/jpostman/pull/8)).
- Code snippets for cURL, Java, Python, JavaScript, Go and Rust
  ([#9](https://github.com/roysitumorang/jpostman/pull/9)).
- Auth: Basic, Bearer token, API key and Digest, inherited from folders and collections
  ([#10](https://github.com/roysitumorang/jpostman/pull/10)).
- API documentation generated from a collection, as HTML or Markdown
  ([#11](https://github.com/roysitumorang/jpostman/pull/11)).
- Dark and light themes ([#12](https://github.com/roysitumorang/jpostman/pull/12)).
- Save responses as examples under collection requests, kept in Postman export and import
  ([#18](https://github.com/roysitumorang/jpostman/pull/18)).
- Wrap lines option for the response body ([#19](https://github.com/roysitumorang/jpostman/pull/19))
  and the code snippet window ([#20](https://github.com/roysitumorang/jpostman/pull/20)).
- Save button next to Send ([#21](https://github.com/roysitumorang/jpostman/pull/21)).
- Help → About with the version, build commit, build time and project link
  ([#22](https://github.com/roysitumorang/jpostman/pull/22)).
- Faster startup with the JDK 25 AOT cache, using the `jpostman.sh` and `jpostman.cmd` launchers
  ([#25](https://github.com/roysitumorang/jpostman/pull/25)).

### Changed

- Requires Java 25 ([#24](https://github.com/roysitumorang/jpostman/pull/24)).
- Clearer button labels in the environments dialog ([#15](https://github.com/roysitumorang/jpostman/pull/15)).
- Body editors use the same font size as the UI labels ([#16](https://github.com/roysitumorang/jpostman/pull/16)).
- File → Save request and its `Ctrl+S` shortcut are replaced by the Save button
  ([#21](https://github.com/roysitumorang/jpostman/pull/21)).
- The launchers run with compact object headers, which use less memory for large responses
  ([#26](https://github.com/roysitumorang/jpostman/pull/26)).
- Requests are sent on virtual threads, so many requests at once stay responsive
  ([#27](https://github.com/roysitumorang/jpostman/pull/27)).
- Code updated for Java 25: unnamed variables, flexible constructor bodies, a stream gatherer for
  history and Markdown documentation comments
  ([#28](https://github.com/roysitumorang/jpostman/pull/28),
  [#29](https://github.com/roysitumorang/jpostman/pull/29),
  [#30](https://github.com/roysitumorang/jpostman/pull/30),
  [#31](https://github.com/roysitumorang/jpostman/pull/31)).
- The launchers find the built jar whatever its version.

### Fixed

- Editing a header or param cell no longer freezes the request editor
  ([#17](https://github.com/roysitumorang/jpostman/pull/17)).
- About shows the real build time instead of 1980-01-01 ([#23](https://github.com/roysitumorang/jpostman/pull/23)).

[Unreleased]: https://github.com/roysitumorang/jpostman/compare/v0.2.0...dev
[0.2.0]: https://github.com/roysitumorang/jpostman/releases/tag/v0.2.0
[0.1.0]: https://github.com/roysitumorang/jpostman/releases/tag/v0.1.0
