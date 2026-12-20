# Retrieval comparison

Rank of the first retrieved chunk that contains the answer text. `miss` means none was retrieved.

| # | Question | Vector top-5 (001 pilot) | Vector top-8 | Hybrid top-8 |
|---|---|---|---|---|
| 1 | How do I build the project from source? | 2 | 2 | miss |
| 2 | How do I run the full test suite? | miss | miss | miss |
| 3 | What is the branching and pull request process for contributing? | 1 | 1 | 1 |
| 4 | How do I write a custom extension in JUnit Jupiter? | 1 | 1 | 1 |
| 5 | Which extension points (callback interfaces) can a custom extension implement? | 5 | 5 | 2 |
| 6 | How do I register a custom extension so that JUnit uses it? | 1 | 1 | 1 |
| | **Hit rate** | 5/6 | 5/6 | 4/6 |
| | **Mean reciprocal rank** | 0.62 | 0.62 | 0.58 |
