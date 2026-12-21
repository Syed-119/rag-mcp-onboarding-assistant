# JUnit 5 RAG — evidence prototype

[![CI](https://github.com/Syed-119/rag-mcp-onboarding-assistant/actions/workflows/ci.yml/badge.svg?branch=develop)](https://github.com/Syed-119/rag-mcp-onboarding-assistant/actions/workflows/ci.yml)

A deliberately minimal Retrieval-Augmented-Generation prototype whose only purpose is to
produce screenshot evidence. One Maven module, no web UI, no database,
no Docker. It indexes a slice of the public JUnit 5 documentation, answers questions
strictly from the retrieved context, cites its sources, and declines when the context does not
support an answer.

## MCP server

[`mcp-server/`](mcp-server/README.md) is a read-only MCP server that gives the assistant live access to the repository's documentation and issues on GitHub, so answers can be checked against the current version of each document.

## Stack

| Concern | Choice |
|---|---|
| Language / runtime | Java 21 |
| Framework | Spring Boot 4 + Spring AI 2.0.x |
| Chat model | Anthropic **`claude-haiku-5-5`**, `max-tokens=2048` (via `spring-ai-starter-model-anthropic`) |
| Embeddings | Local ONNX **all-MiniLM-L6-v2**, in-process, no key, no cost (via `spring-ai-starter-model-transformers`) |
| Vector store | `SimpleVectorStore`, in memory |
| Retrieval | Top-8 chunks by cosine similarity, or hybrid vector + BM25 keyword search (`retrieval.mode`) |

> **Note on temperature:** the spec asked for `temperature=0`, but `claude-haiku-5-5` (like all
> Claude 5.x models) rejects every sampling parameter with a `400` — it only runs at its fixed
> server default. Temperature is therefore left unset; Spring AI 2.x omits the parameter entirely.
> For six fixed questions the answers are stable in practice, but runs are not bit-for-bit
> deterministic the way `temperature=0` would make them.

> **Note on answer extraction:** `claude-haiku-5-5` returns a thinking block first (empty text, as
> `display` defaults to omitted) and the answer in a later text block. Spring AI maps each block to
> its own `Generation`, so `getResult()` alone returns the blank thinking block. The pipeline joins
> the text of every non-blank block instead.

## Corpus

Built from a sparse, shallow clone of **`junit-team/junit5`**
(commit `e0d69dd52e8053c4e220f60713c6b2207cbc9ffa`), using only:

- `README.md`
- `CONTRIBUTING.md`
- everything under `documentation/modules/ROOT/pages/**`

`nav.adoc` and the release-notes partials are excluded. The selected files live under `corpus/`
with their original paths preserved so citations are meaningful. 66 files total.

## Chunking & indexing

- Handles `.md` (`#` headings) and `.adoc` (`=` headings).
- ~800-token chunks (~3200 characters, 300 overlap).
- Every chunk records its source file path and the full heading path of its section.
- The document title + heading path is **prepended to the chunk text before embedding** (and kept
  in metadata), so heading-shaped questions retrieve their own section and citations print from
  the stored value.

## Answering

A single `RetrievalPipeline` retrieves the top-8 chunks and sends one prompt instructing the model
to answer only from the retrieved context, cite the source file and heading for every claim, and
say plainly when the context does not support an answer. A citation that resolves to no real file,
and an answer with **no citations at all**, both count as a citation-check failure (not a pass).

## Run it

Embeddings run locally for free. Only the modes that call Claude need a key, and they stop with a clear message if it is missing.

```bash
export ANTHROPIC_API_KEY=sk-ant-...
mvn package -DskipTests

# Ask any question
java -jar target/junit5-rag-evidence-0.1.0.jar --ask="How do I register a custom extension?"

# Full evaluation over evaluation/questions.yaml (writes evidence/ and this README's totals)
java -jar target/junit5-rag-evidence-0.1.0.jar

# One question from the set, printing the raw response blocks and writing no files
java -jar target/junit5-rag-evidence-0.1.0.jar --question=Q1
```

| Option | Needs a key | What it does |
| --- | --- | --- |
| `--ask="..."` | yes | Answers any question with citations, token counts and cost |
| (none) | yes | Runs every question in the question set and writes the evidence files |
| `--question=Q2` | yes | Runs one question from the set and writes nothing |
| `--retrieve-only=Q2` | no | Prints the chunks retrieved for one question |
| `--dump-source=README.md` | no | Prints the exact embedded text of every chunk from one file |
| `--compare-retrieval` | no | Compares vector and hybrid retrieval on the question set |

`mvn spring-boot:run -Dspring-boot.run.arguments=--compare-retrieval` works too, for options without spaces.

For each question the console prints the question, the full answer, the cited files, the number of
chunks used, the prompt/completion token counts, and the citation check. The full run also writes:

- `evidence/answers.md` — full answers and per-question detail
- `evidence/results.md` — a results table (with a column to mark answer correctness by hand) plus
  automatic flags (no citations found, completion tokens hit `max-tokens`, all retrieved chunks from one file)

## Questions and settings

The question set lives in `evaluation/questions.yaml`. Each question has an id, the question text and the answer evidence, which is text that a retrieved chunk must contain to count as finding the answer.

```yaml
questions:
  - id: Q6
    question: How do I register a custom extension so that JUnit uses it?
    answer-evidence:
      - "@ExtendWith"
```

Everything else is set in `src/main/resources/application.yaml`:

| Setting | Purpose |
| --- | --- |
| `corpus.path` | Folder of documentation to index |
| `evaluation.questions` | Question set file |
| `evaluation.output-dir` | Where the evidence files are written |
| `evaluation.readme` | README whose run totals block is updated after a full evaluation |
| `pricing.input-usd-per-million-tokens`, `pricing.output-usd-per-million-tokens` | Model prices used for the cost figures |
| `retrieval.mode`, `retrieval.top-k`, `retrieval.candidates`, `retrieval.rrf-k` | Retrieval settings |

## Structure

The app is layered like a web service, with the command line in place of controllers.

| Package | Contents |
| --- | --- |
| `cli` | `AssistantRunner` picks a service from the options in `RunMode`, and `ConsoleView` prints the result using the text in `messages.properties` |
| `service` | `IndexService`, `AssistantService`, `EvaluationService` and `DiagnosticsService`, which return records rather than printing |
| `answering` | `RetrievalPipeline`, which builds the prompt and calls Claude |
| `retrieval` | `Chunker`, `HybridRetriever`, `KeywordIndex` and `ReciprocalRankFusion` |
| `evaluation` | `QuestionSet`, `Citations`, `RetrievalComparison`, `EvaluationReport` and `EvidenceWriter` |
| `model` | Records passed between the layers, such as `Answer`, `AskResult` and `EvaluationResult` |
| `config` | Immutable, validated settings records |
| `exception` | One exception per failure, such as `MissingApiKeyException` or `NoContextRetrievedException` |

## Retrieval comparison

`HYBRID` mode adds a BM25 keyword index and merges it with the vector results using reciprocal rank fusion. To compare it with plain vector search on the six pilot questions, with no API key needed:

```bash
mvn spring-boot:run -Dspring-boot.run.arguments=--compare-retrieval
```

This writes `evidence/retrieval-comparison.md`. A question counts as a hit only if a retrieved chunk contains the answer text. Keyword search uses Lucene's `EnglishAnalyzer` (standard English stop words and stemming) with BM25 scoring. On the pilot, hybrid found the answer for 5 of 6 questions, the same as vector search, but ranked it lower on average (mean reciprocal rank 0.58 against 0.62). It helped one question and hurt two, so `VECTOR` stays the default until the full evaluation compares both.

## Last run totals

Populated automatically on each full run:

<!--TOTALS-->
```
Total prompt (input) tokens:      31365
Total completion (output) tokens: 4854
Run cost @ Claude Haiku 5.5 ($0.10/M in, $0.50/M out): $0.0056
```
<!--/TOTALS-->

Cost is computed at Claude Haiku 5.5 rates: **$0.10 per million input tokens, $0.50 per million
output tokens**.
