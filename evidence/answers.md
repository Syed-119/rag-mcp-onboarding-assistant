# Evidence — Answers

======================================================================
## Q1. How do I build the project from source?

### Answer
To build JUnit from source, you need JDK 25. Gradle toolchains detect and can download additional JDKs for compilation and test execution. All modules can be built and tested with the Gradle Wrapper using `./gradlew build`. To install all modules into a local Maven repository, run `./gradlew publishToMavenLocal` (source: README.md :: README > Develocity | Building from Source | Dependency Metadata).

The CONTRIBUTING.md excerpt is cut off mid-sentence, so it doesn't add further build commands I can confirm (source: CONTRIBUTING.md :: Contributing > Contributing > Building the Project).

### Cited files
README.md, CONTRIBUTING.md

- Chunks used: 5
- Prompt tokens: 2764
- Completion tokens: 541
- Citation check: yes

======================================================================
## Q2. How do I run the full test suite?

### Answer
I don't know based on the provided documentation.

### Cited files
(none)

- Chunks used: 5
- Prompt tokens: 5157
- Completion tokens: 340
- Citation check: NO — no citations found

======================================================================
## Q3. What is the branching and pull request process for contributing?

### Answer
The context covers the pull request requirements but says nothing about branching.

**Pull requests:**
- Check the project's [Definition of Done](https://github.com/junit-team/junit-framework/wiki/Definition-of-Done) (DoD), which gives guidelines on what the project expects from a pull request. (source: CONTRIBUTING.md :: Contributing > Pull Requests)
- You may open a pull request that doesn't meet all DoD criteria, for example to discuss a change before polishing it. The project will only merge it once the DoD is met. (source: CONTRIBUTING.md :: Contributing > Pull Requests)
- Add the following lines to your pull request description:

  ```markdown
  ---

  I hereby agree to the terms of the JUnit Contributor License Agreement.
  ```
  (source: CONTRIBUTING.md :: Contributing > Pull Requests)

**Before starting work:** Post a comment on the issue asking whether it can be started, and wait for the core team to respond and assign it to you before making code changes. (source: CONTRIBUTING.md :: Contributing > Getting Started)

**Commit messages:** Any commit related to an existing issue must reference that issue, for example by adding `Issue: #999` at the bottom of the commit message. (source: CONTRIBUTING.md :: Contributing > Commit Messages)

I don't have information on branching conventions, such as branch naming or which branch to base work on.

### Cited files
CONTRIBUTING.md

- Chunks used: 5
- Prompt tokens: 6714
- Completion tokens: 862
- Citation check: yes

======================================================================
## Q4. How do I write a custom extension in JUnit Jupiter?

### Answer
I don't know based on the provided documentation.

### Cited files
(none)

- Chunks used: 5
- Prompt tokens: 3593
- Completion tokens: 235
- Citation check: NO — no citations found

======================================================================
## Q5. Which extension points (callback interfaces) can a custom extension implement?

### Answer
Based on the provided excerpts, a custom extension can implement these callback interfaces:

**Named in full in the wrapping-behavior section:**
- `BeforeAllCallback` and `AfterAllCallback`
- `BeforeClassTemplateInvocationCallback` and `AfterClassTemplateInvocationCallback`
- `BeforeEachCallback` and `AfterEachCallback`
- `BeforeTestExecutionCallback` and `AfterTestExecutionCallback`

(source: documentation/modules/ROOT/pages/extensions/relative-execution-order-of-user-code-and-extensions.adoc :: Relative Execution Order of User Code and Extensions > Wrapping Behavior of Callbacks)

**Named in the execution-order table:**
- `org.junit.jupiter.api.extension.AfterClassTemplateInvocationCallback`, which runs only when the test class is a class template
- `org.junit.jupiter.api.extension.AfterAllCallback`, which runs after all tests of the container have executed
- `org.junit.jupiter.api.extension.LifecycleMethodExecutionExceptionHandler#handleAfterAllMethodExecutionException`, which handles exceptions thrown from `@AfterAll` methods

(source: documentation/modules/ROOT/pages/extensions/relative-execution-order-of-user-code-and-extensions.adoc :: Relative Execution Order of User Code and Extensions > User and Extension Code)

The table also contains an entry for a callback that runs after each test, but its interface name is cut off in the excerpt, so I can't confirm its full name from the context.

The wrapping-behavior text introduces its list with "such as," and the excerpt is truncated, so this may not be the complete set of callback interfaces. The overview also states that `Extension` itself is only a marker interface. (source: documentation/modules/ROOT/pages/extensions/overview.adoc :: Extension Model > Extension Model)

### Cited files
documentation/modules/ROOT/pages/extensions/relative-execution-order-of-user-code-and-extensions.adoc, documentation/modules/ROOT/pages/extensions/overview.adoc

- Chunks used: 5
- Prompt tokens: 5996
- Completion tokens: 1569
- Citation check: yes

======================================================================
## Q6. How do I register a custom extension so that JUnit uses it?

### Answer
JUnit provides three ways to register an extension (source: documentation/modules/ROOT/pages/extensions/registering-extensions.adoc :: Registering Extensions > Registering Extensions):

1. **Declaratively with `@ExtendWith`.** Annotate a test interface, test class, test method, or composed annotation with `@ExtendWith(...)` and pass the extension class. For example, to register `WebServerExtension` for one test method:

   ```java
   @Test
   @ExtendWith(WebServerExtension.class)
   void getProductList(@WebServerUrl String serverUrl) {
       // ...
   }
   ```

   Applied to a class, it registers the extension for all tests in that class and its subclasses. Multiple extensions can be listed in one annotation, such as `@ExtendWith({ DatabaseExtension.class, WebServerExtension.class })`, or in separate `@ExtendWith` annotations (source: documentation/modules/ROOT/pages/extensions/registering-extensions.adoc :: Registering Extensions > Declarative Extension Registration).

2. **Programmatically with `@RegisterExtension`.** The context names this option and says it can be used on fields, but it does not show an example or explain the details, so I can't describe more here (source: documentation/modules/ROOT/pages/extensions/registering-extensions.adoc :: Registering Extensions > Extension Inheritance).

3. **Automatically via Java's `ServiceLoader` mechanism.** Set the configuration parameter `junit.jupiter.extensions.autodetection.enabled` to `true`, for example with `-Djunit.jupiter.extensions.autodetection.enabled=true`. It can also be supplied in the `LauncherDiscoveryRequest` or the JUnit Platform configuration file (source: documentation/modules/ROOT/pages/extensions/registering-extensions.adoc :: Registering Extensions > Automatic Extension Registration > Enabling Automatic Extension Detection). Detected extensions can be narrowed with the `junit.jupiter.extensions.autodetection.include` and `junit.jupiter.extensions.autodetection.exclude` patterns (source: documentation/modules/ROOT/pages/extensions/registering-extensions.adoc :: Registering Extensions > Automatic Extension Registration > Filtering Auto-detected Extensions). The context does not say which file must list the extension class for this mechanism, so I can't give that detail.

### Cited files
documentation/modules/ROOT/pages/extensions/registering-extensions.adoc

- Chunks used: 5
- Prompt tokens: 7141
- Completion tokens: 1307
- Citation check: yes


## Run totals

```
Total prompt (input) tokens:      31365
Total completion (output) tokens: 4854
Run cost @ Claude Haiku 5.5 ($0.10/M in, $0.50/M out): $0.0056
```
