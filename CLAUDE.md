## How to work in this repository

- Prefer removing code over adding it. Delete unused or unneeded code you come across in the files you touch, after checking it is unused. Add no code, layer or abstraction without a present need.
- Keep loose coupling and high modularity: each feature in its own package, packages depending on narrow interfaces, not on each other's internals.
- Do nothing you are not at least 95% sure about. When a request, the code or the docs leave a real doubt, ask the person who asked before acting.
- Code comments are concise and only add what the code cannot say (why, constraints, non-obvious behaviour). Never restate in prose what the code does.
- Delegate implementation to a less capable, cheaper agent (for example Sonnet) with a precise brief that includes these rules, then review its work yourself and fix what is wrong before reporting it done.

## graphify

This project has a knowledge graph at graphify-out/ with god nodes, community structure, and cross-file relationships.

Rules:
- When graphify-out/graph.json exists, run `graphify query "<question>"` before your first grep, search or source-file read for a codebase question, and put this rule in every subagent prompt that explores code. Read raw files only for lines the graph or an earlier read already located. Use `graphify path "<A>" "<B>"` for relationships and `graphify explain "<concept>"` for focused concepts. When the answer is under a Markdown heading, `graphify section "<heading>"` prints that section's text, so the .md need not be opened. These return a scoped subgraph, usually much smaller than GRAPH_REPORT.md or raw grep output.
- If graphify-out/wiki/index.md exists, use it for broad navigation instead of raw source browsing.
- Read graphify-out/GRAPH_REPORT.md only for broad architecture review or when query/path/explain do not surface enough context.
- After modifying code, run `graphify update .` to keep the graph current (AST-only, no API cost).
- A committed graphify-out/graph.json is rewritten whole on every build, so a large diff to it in a pull request is expected. Do not flag it as churn or suggest skipping the graph rebuild or its hooks.
