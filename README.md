# KJS - Kotlin Multiplatform JavaScript Engine

A Kotlin Multiplatform library that provides a unified JavaScript execution engine API for both Android and iOS.

## Features

- **Unified API**: Common interface for executing JavaScript on both platforms
- **Android**: Uses the Rhino JavaScript engine
- **iOS**: Uses JavaScriptCore via Kotlin/Native interop
- **Type-safe**: Generic `evaluate<T>()`, `getVariable<T>()`, and `callFunction<T>()` methods
- **Whole-number detection**: JavaScript whole numbers are automatically returned as `Int` instead of `Double`

## Installation

### Gradle

Add the dependency to your Kotlin Multiplatform or Android module:

```kotlin
dependencies {
    implementation("com.paulcoding:kjs:0.1.0")
}
```

For iOS, the library is published as a Gradle module. Compose Multiplatform projects can consume it directly. If you need a native iOS framework, grab the `shared.xcframework.zip` from the [GitHub Releases](https://github.com/OWNER/kjs/releases) page.

## Usage

```kotlin
import com.paulcoding.kjs.engine.createJsEngine

val engine = createJsEngine()

try {
    // Evaluate script
    val result: Int? = engine.evaluate("2 + 3")
    println(result) // 5

    // Set variables
    engine.setVariable("x", 10)
    engine.setVariable("name", "Kotlin")

    // Get variables
    val x: Int? = engine.getVariable("x")

    // Call functions
    engine.evaluate<Any?>("function add(a, b) { return a + b; }")
    val sum: Int? = engine.callFunction("add", 5, 3)

    // Objects and arrays
    engine.setVariable("data", mapOf("a" to 1, "b" to 2))
    val json: String? = engine.evaluate("JSON.stringify(data)")

} finally {
    engine.close()
}
```

## Building

```bash
./gradlew shared:build
```

## Testing

```bash
./gradlew shared:test
```

## Publishing

Pushing a tag matching `v*` triggers the [Release workflow](.github/workflows/release.yml), which publishes Android artifacts to Maven Central and attaches the iOS XCFramework to a GitHub Release.

### Required secrets

| Secret | Description |
|--------|-------------|
| `MAVEN_USERNAME` | Sonatype (Maven Central) username |
| `MAVEN_PASSWORD` | Sonatype (Maven Central) password/token |
| `SIGNING_KEY` | ASCII-armored GPG private key |
| `SIGNING_PASSWORD` | GPG key passphrase |

### Local publishing

```bash
./gradlew :kjs:publishToMavenLocal
```

## License

MIT
