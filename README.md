# jpostman

A desktop API client written in Java 21 and Swing, using [FlatLaf](https://www.formdev.com/flatlaf/)
for the look and feel and [RSyntaxTextArea](https://bobbylight.github.io/RSyntaxTextArea/) for code editing.

## Build and run

```sh
mvn package
java -jar target/jpostman-0.1.0-SNAPSHOT-all.jar
```

Requires JDK 21 or newer. App data is stored in `~/.jpostman` (override with `-Djpostman.home=/path`).

## Features

- Request editor: method, URL, query params (kept in sync with the URL), headers and body.
- `Ctrl+Enter` (`Cmd+Enter` on macOS) sends the current request.
