# AI-Powered Test Automation Framework

A production-quality, self-healing test automation framework built on **Java 21**, **Spring Boot 3.3**, **Playwright**, and **TestNG**. It automatically generates UI and API tests from YAML module definitions, detects failures, classifies them using an LLM, heals broken locators or API schemas autonomously, and raises GitHub pull requests with AI-generated explanations — all without human intervention.

---

## Table of Contents

1. [Architecture Overview](#architecture-overview)
2. [Self-Healing Pipeline](#self-healing-pipeline)
3. [Project Structure](#project-structure)
4. [Tech Stack](#tech-stack)
5. [Quick Start](#quick-start)
6. [Configuration](#configuration)
7. [Writing a Module YAML](#writing-a-module-yaml)
8. [Generating Tests from a Module](#generating-tests-from-a-module)
9. [Running Tests](#running-tests)
10. [Switching LLM Providers](#switching-llm-providers)
11. [AI Memory Layer](#ai-memory-layer)
12. [Reporting](#reporting)
13. [CI/CD Integration](#cicd-integration)
14. [Environment Variables Reference](#environment-variables-reference)

---

## Architecture Overview

The framework follows an **event-driven architecture**. No component calls another directly — all communication happens through Spring Application Events. A correlation ID is stamped on every event and propagated through MDC logging so every log line for a given test run is traceable end-to-end.

```
┌─────────────────────────────────────────────────────────────────────┐
│                        Module YAML                                  │
│                  (login.yaml, checkout.yaml …)                      │
└──────────────────────────┬──────────────────────────────────────────┘
                           │  mvn spring-boot:run -Dgenerate-module=…
                           ▼
┌──────────────────────────────────────────────────────────────────────┐
│                   TestGenerationAgent                                │
│  LLM → Page Object + TestNG test (UI)                               │
│  LLM → Feign Client + DTO + Service + TestNG test (API)             │
└──────────────────────────┬───────────────────────────────────────────┘
                           │ writes files to src/
                           ▼
┌─────────────────────────────────────────────────────────────────────┐
│              Test Execution (TestNG + Playwright)                   │
│                     mvn test -P ui / -P api                         │
└──────────────────────────┬──────────────────────────────────────────┘
                           │ failure triggers
                           ▼
              ┌────────────────────────┐
              │  FailureDetectedEvent  │
              └────────────┬───────────┘
                           │
              ┌────────────▼───────────┐
              │ FailureClassifiedEvent │  ← FailureClassificationAgent (LLM)
              └────────────┬───────────┘
                           │
              ┌────────────▼─────────────────────────────────┐
              │  LOCATOR_FAILURE?    API_FAILURE/SCHEMA?      │
              └──────┬──────────────────────────┬────────────┘
                     ▼                          ▼
         LocatorHealingAgent          ApiHealingAgent
         (memory-first, then LLM)    (memory-first, then LLM)
              │                          │
              ▼                          ▼
         LocatorHealedEvent         ApiHealedEvent
              │                          │
              └──────────┬───────────────┘
                         ▼
                CompilationStartedEvent
                         │
                         ▼
               CompilationService  (mvn compile)
                         │
                         ▼
               RerunRequestedEvent
                         │
                         ▼
              SelectiveTestRunner  (TestNG programmatic API)
                         │
                         ▼
               RerunCompletedEvent
                         │ (allPassed=true)
                         ▼
              RootCauseAnalysisAgent  (LLM)
                         │
                         ▼
               PullRequestRequestedEvent
                         │
                         ▼
           GitService (JGit) → GitHub PR (OkHttp)
                         │
                         ▼
              HealingCompletedEvent → Reports
```

---

## Self-Healing Pipeline

When a test fails, the following fully-autonomous sequence runs **without any human input**:

| Step | Component | What happens |
|------|-----------|--------------|
| 1 | `BaseUITest` / `BaseAPITest` | Captures screenshot, DOM snapshot, console/network logs. Publishes `FailureDetectedEvent`. |
| 2 | `FailureClassificationAgent` | Calls LLM with failure message + stack trace + DOM. Classifies into one of: `LOCATOR_FAILURE`, `API_SCHEMA_FAILURE`, `ASSERTION_FAILURE`, `TIMEOUT`, `NETWORK_ERROR`, `UNKNOWN`. |
| 3a | `LocatorHealingAgent` | Checks the **AI Memory layer** first (Jaro-Winkler fuzzy match). If a cached fix exists with ≥ 70% confidence, applies it directly. Otherwise calls LLM with DOM snapshot; gets ranked alternative locator strategies. Skips if confidence < 0.65. |
| 3b | `ApiHealingAgent` | Reads the Feign client + DTO source. Checks memory. Calls LLM to generate fixed DTO/Feign code. Applies `String.replace` patches. |
| 4 | `CompilationService` | Runs `mvn -B compile -q`. Publishes `CompilationSucceededEvent` or `CompilationFailedEvent`. |
| 5 | `ImpactAnalyser` + `SelectiveTestRunner` | Scans test sources to find only the tests impacted by the healed class. Re-runs them in-process via the TestNG programmatic API. |
| 6 | `RootCauseAnalysisAgent` | On full pass, calls LLM to generate a human-readable root cause, fix explanation, potential side effects, and a PR title/description. Records RCA in memory. |
| 7 | `GitService` + `GitHubService` | Creates a branch, stages only the changed files, commits with the AI-generated message, pushes, and opens a GitHub PR. |
| 8 | `HealingReportService` + `AiDecisionLogger` | Attaches a structured healing report to the Allure run. Every LLM call (confidence score, input, output) is saved to `target/ai-decisions-*.json`. |

---

## Project Structure

```
src/
├── main/java/com/aiframework/
│   ├── agent/                   # LLM-backed agents (classification, healing, RCA, PR, generation)
│   ├── api/                     # AuthService (wraps Feign client)
│   ├── config/                  # FrameworkProperties, JacksonConfig
│   ├── events/                  # 18 Spring Application Events
│   ├── feign/                   # LoginFeignClient (@FeignClient interfaces)
│   ├── github/                  # GitService (JGit), GitHubService (OkHttp)
│   ├── listeners/               # TestNG listeners (AllureTestNgListener, HealingTestListener, CorrelationIdListener)
│   ├── llm/                     # LlmProvider interface + OpenAI / Claude / Gemini implementations
│   ├── memory/                  # JsonFileMemoryStore (Jaro-Winkler), MemoryQueryService
│   ├── model/                   # DTOs: LoginRequest/Response, AgentContext/Result, LlmRequest/Response …
│   ├── orchestrator/            # AgentOrchestrator (event router, all @Async)
│   ├── pages/                   # BrowserFactory, BasePage, LoginPage
│   ├── reporting/               # AllureReportService, HealingReportService, AiDecisionLogger
│   ├── runner/                  # CompilationService, SelectiveTestRunner, ImpactAnalyser, CliRunner
│   └── utils/                   # PromptLoader, JavaSourcePatcher
│
├── main/resources/
│   ├── application.yml          # All framework config (switch LLM provider here)
│   ├── logback-spring.xml       # Structured logging with correlationId in MDC
│   ├── modules/
│   │   └── login.yaml           # Sample module definition
│   └── prompts/                 # FreeMarker-style LLM prompt templates
│       ├── failure_classification.txt
│       ├── locator_healing.txt
│       ├── api_healing.txt
│       ├── root_cause_analysis.txt
│       ├── test_generation.txt
│       └── pull_request.txt
│
├── test/java/com/aiframework/
│   ├── api/
│   │   ├── BaseAPITest.java     # Abstract: HttpClient, assertStatusCode, publishApiFailure
│   │   └── LoginAPITest.java    # 12 tests: positive, negative, boundary, SQL injection
│   └── ui/
│       ├── BaseUITest.java      # Abstract: Playwright lifecycle, screenshot, FailureDetectedEvent
│       └── LoginUITest.java     # 7 tests + 5-scenario DataProvider
│
└── test/resources/
    └── testng.xml               # Suite: UI + API + Integration, parallel=classes, thread-count=4
```

---

## Tech Stack

| Layer | Technology | Version |
|-------|-----------|---------|
| Language | Java | 21 |
| Framework | Spring Boot | 3.3.0 |
| Browser Automation | Playwright Java | 1.44.0 |
| Test Runner | TestNG | 7.10.2 |
| API Client | Spring Cloud OpenFeign | 2023.0.2 |
| Reporting | Allure | 2.27.0 |
| Git Automation | JGit | 6.9.0 |
| GitHub API | OkHttp | 4.12.0 |
| Code Templates | FreeMarker | 2.3.32 |
| JSON Schema | networknt/json-schema-validator | 1.3.1 |
| Swagger Parsing | swagger-parser | 2.1.22 |
| Build | Maven | 3.9+ |

---

## Quick Start

### Prerequisites

- Java 21 (`JAVA_HOME` must point to a JDK 21 installation)
- Maven 3.9+
- At least one LLM API key (OpenAI, Anthropic Claude, or Google Gemini)
- A running web application to test against (set `BASE_URL`)

### 1. Clone and build

```bash
git clone <your-repo-url>
cd LamdaTest
JAVA_HOME=/path/to/jdk-21 mvn compile -q
```

### 2. Install Playwright browsers

```bash
JAVA_HOME=/path/to/jdk-21 mvn exec:java \
  -Dexec.mainClass=com.microsoft.playwright.CLI \
  -Dexec.args="install chromium"
```

### 3. Set environment variables

```bash
export OPENAI_API_KEY=sk-...          # or CLAUDE_API_KEY / GEMINI_API_KEY
export BASE_URL=https://your-app.com
export GITHUB_TOKEN=ghp_...           # for automated PRs
export GITHUB_OWNER=your-org
export GITHUB_REPO=your-repo
```

### 4. Generate tests from a module YAML

```bash
JAVA_HOME=/path/to/jdk-21 mvn spring-boot:run \
  -Dspring-boot.run.arguments="generate-module src/main/resources/modules/login.yaml"
```

This produces:
- `src/main/java/com/aiframework/pages/LoginPage.java`
- `src/test/java/com/aiframework/ui/LoginUITest.java`
- `src/main/java/com/aiframework/feign/LoginFeignClient.java`
- `src/main/java/com/aiframework/model/LoginRequest.java` / `LoginResponse.java`
- `src/test/java/com/aiframework/api/LoginAPITest.java`

### 5. Run tests

```bash
# UI tests only
JAVA_HOME=/path/to/jdk-21 mvn test -P ui

# API tests only
JAVA_HOME=/path/to/jdk-21 mvn test -P api

# Full suite
JAVA_HOME=/path/to/jdk-21 mvn test
```

### 6. View the Allure report

```bash
JAVA_HOME=/path/to/jdk-21 mvn allure:report
open target/allure-report/index.html
```

---

## Configuration

All framework settings live in `src/main/resources/application.yml` under the `framework:` prefix.

### LLM provider

```yaml
framework:
  llm:
    provider: openai       # switch to: claude | gemini
```

### Playwright

```yaml
framework:
  playwright:
    browser-type: chromium # chromium | firefox | webkit
    headless: true
    tracing: true          # saves .zip traces on failure to target/traces/
    screenshots: true
    default-timeout-ms: 30000
    base-url: ${BASE_URL:https://example.com}
```

### Self-healing

```yaml
framework:
  healing:
    enabled: true
    max-healing-attempts: 3
    min-confidence-threshold: 0.70   # ignore LLM suggestions below this
    auto-commit: true
    auto-create-pr: true
```

### Memory

```yaml
framework:
  memory:
    file-path: target/ai-memory.json  # persisted fix cache
```

---

## Writing a Module YAML

Module YAMLs drive code generation. Place them in `src/main/resources/modules/`.

```yaml
# src/main/resources/modules/login.yaml
module: Login
description: User authentication module

frontend:
  page: /login
  fields:
    - name: username
      selector: "[data-testid='username']"
      type: text
    - name: password
      selector: "[data-testid='password']"
      type: password
  actions:
    - name: clickLogin
      selector: "[data-testid='login-button']"
  assertions:
    - name: successDashboard
      selector: "[data-testid='dashboard']"
    - name: errorMessage
      selector: "[data-testid='error-message']"

backend:
  method: POST
  path: /auth/login
  payload:
    - name: username
      type: string
      required: true
    - name: password
      type: string
      required: true
  responseFields:
    - name: token
      type: string
    - name: userId
      type: string
    - name: role
      type: string
  openApiUrl: https://your-app.com/v3/api-docs  # optional: for schema validation
```

---

## Generating Tests from a Module

The `TestGenerationAgent` makes separate LLM calls for UI and API artifacts:

| Artifact | Template used | Output location |
|----------|--------------|-----------------|
| Page Object class | `test_generation.txt` | `src/main/java/…/pages/{Module}Page.java` |
| UI TestNG test | `test_generation.txt` | `src/test/java/…/ui/{Module}UITest.java` |
| Feign Client | `test_generation.txt` | `src/main/java/…/feign/{Module}FeignClient.java` |
| Request/Response DTOs | `test_generation.txt` | `src/main/java/…/model/{Module}Request.java` etc. |
| API TestNG test | `test_generation.txt` | `src/test/java/…/api/{Module}APITest.java` |

Generated tests include Allure annotations (`@Epic`, `@Feature`, `@Story`, `@Severity`), DataProviders for boundary/security scenarios, and `@BeforeMethod` / `@AfterMethod` lifecycle hooks.

---

## Running Tests

### Maven profiles

| Profile | Command | What runs |
|---------|---------|-----------|
| UI | `mvn test -P ui` | All `*UITest.java` under `com.aiframework.ui` |
| API | `mvn test -P api` | All `*APITest.java` under `com.aiframework.api` |
| Healing | `mvn test -P healing` | Triggers the full self-healing pipeline on failure |
| (default) | `mvn test` | Full testng.xml suite (UI + API + Integration) |

### Selective rerun (automatic)

After a successful self-healing cycle, only the impacted tests are re-run — not the entire suite. `ImpactAnalyser` scans `src/test/java` for test classes whose source references the healed class, then `SelectiveTestRunner` executes them programmatically via the TestNG API.

---

## Switching LLM Providers

Change a single YAML property — no code changes required:

```yaml
# application.yml
framework:
  llm:
    provider: claude       # was: openai
```

Then set the matching key:

| Provider | Property | Env variable |
|----------|----------|-------------|
| OpenAI | `framework.llm.openai.api-key` | `OPENAI_API_KEY` |
| Claude | `framework.llm.claude.api-key` | `CLAUDE_API_KEY` |
| Gemini | `framework.llm.gemini.api-key` | `GEMINI_API_KEY` |

All three providers share the same `LlmProvider` interface. Adding a new provider means implementing that interface and registering it as a Spring `@Service`.

---

## AI Memory Layer

The memory layer (`JsonFileMemoryStore` + `MemoryQueryService`) prevents redundant LLM calls by caching every fix the framework discovers.

### How it works

1. Before calling the LLM, a healing agent queries memory with the failing locator or schema signature.
2. `findSimilar()` uses **Jaro-Winkler distance** (threshold 0.85) to find near-matches — handles minor selector drift without exact string matching.
3. If a match is found with confidence ≥ 70%, the cached fix is applied directly (zero LLM tokens consumed).
4. Every successful LLM-generated fix is saved back to memory with its confidence score and use count.
5. Entries are ranked by confidence descending, then use count descending.
6. The memory file persists at `target/ai-memory.json` between runs.

### Memory record types

| Type | Key | What's stored |
|------|-----|--------------|
| Locator fix | Old locator string | New locator, strategy, confidence |
| API schema fix | Endpoint + method | Fixed DTO/Feign snippet, confidence |
| Flaky test | Test FQCN | Flakiness reason, occurrence count |
| RCA | Correlation ID | Root cause, fix summary, PR URL |

---

## Reporting

### Allure report

Every test run produces an Allure report in `target/allure-report/`. Key attachments:

- **Screenshots** — captured on every UI test failure (full-page PNG)
- **Playwright traces** — `.zip` trace files per test, viewable at [trace.playwright.dev](https://trace.playwright.dev)
- **DOM snapshot** — full HTML at point of failure
- **Healing summary** — structured JSON showing old locator → new locator, confidence, healed file
- **AI decisions log** — every LLM call with prompt type, confidence score, and output

### Healing report

`HealingReportService` writes `target/healing-reports/healing-{timestamp}.json` after each healing cycle:

```json
{
  "generatedAt": "2026-07-03T10:30:00Z",
  "totalHealings": 3,
  "successfulHealings": 3,
  "failedHealings": 0,
  "events": [
    {
      "type": "LOCATOR",
      "module": "Login",
      "oldLocator": "#login-btn",
      "newLocator": "[data-testid='login-button']",
      "updatedFile": "src/main/java/.../LoginPage.java"
    }
  ]
}
```

### AI decisions log

`AiDecisionLogger` writes `target/ai-decisions-{timestamp}.json`:

```json
[
  {
    "timestamp": "2026-07-03T10:29:55Z",
    "correlationId": "a3f2b1c0",
    "decisionType": "LOCATOR_HEALING",
    "input": "#login-btn",
    "output": "[data-testid='login-button']",
    "confidence": 0.94
  }
]
```

---

## CI/CD Integration

The included `.github/workflows/ci.yml` defines:

```
build → test-api + test-ui (parallel) → healing (on failure) → publish-report (always)
```

Key behaviors:
- Playwright browsers are installed as part of the build step
- Allure results are uploaded as artifacts on every run
- The Allure HTML report is deployed to GitHub Pages on pushes to `main`
- The `healing` job runs only when `test-api` or `test-ui` fails, triggering the self-healing pipeline automatically in CI

### Required GitHub secrets

```
OPENAI_API_KEY      (or CLAUDE_API_KEY / GEMINI_API_KEY)
GITHUB_TOKEN        (built-in, already available in Actions)
BASE_URL            your application URL
```

---

## Environment Variables Reference

| Variable | Required | Default | Description |
|----------|----------|---------|-------------|
| `OPENAI_API_KEY` | One of these three | — | OpenAI API key |
| `CLAUDE_API_KEY` | One of these three | — | Anthropic Claude API key |
| `GEMINI_API_KEY` | One of these three | — | Google Gemini API key |
| `BASE_URL` | Yes | `https://example.com` | Base URL of the application under test |
| `GITHUB_TOKEN` | For PR creation | — | GitHub personal access token (repo scope) |
| `GITHUB_OWNER` | For PR creation | — | GitHub organisation or username |
| `GITHUB_REPO` | For PR creation | — | GitHub repository name |
| `GIT_REPO_PATH` | No | `.` (project root) | Local path to the git repository |
| `GIT_DEFAULT_BRANCH` | No | `main` | Branch to base healing branches off |

---

## Design Principles

- **Event-driven, no direct coupling** — components communicate only through Spring Application Events. Adding a new agent requires zero changes to existing code.
- **Memory-first, LLM-second** — every healing agent checks the fix cache before making an LLM call, reducing cost and latency.
- **Confidence gating** — fixes below the configured confidence threshold are discarded rather than applied blindly.
- **Selective reruns** — only the tests impacted by a change are re-run after healing; the full suite is never triggered unnecessarily.
- **Pluggable LLM** — switching AI providers is a one-line YAML change; no code modifications needed.
- **SOLID throughout** — every component has a single responsibility; the `LlmProvider` interface allows open/closed extension; all dependencies are injected via Spring DI.
