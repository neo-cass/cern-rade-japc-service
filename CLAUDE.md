## How to work in this repository

- Prefer removing code over adding it. Delete unused or unneeded code you come across in the files you touch, after checking it is unused. Add no code, layer or abstraction without a present need.
- Keep loose coupling and high modularity: each feature in its own package, packages depending on narrow interfaces, not on each other's internals.
- Do nothing you are not at least 95% sure about. When a request, the code or the docs leave a real doubt, ask the person who asked before acting.
- Code comments are concise and only add what the code cannot say (why, constraints, non-obvious behaviour). Never restate in prose what the code does.
- Delegate implementation to a less capable, cheaper agent (for example Sonnet) with a precise brief that includes these rules, then review its work yourself and fix what is wrong before reporting it done.

## Jira

Work is tracked in Jira project MTAP (https://its.cern.ch/jira), board https://its.cern.ch/jira/secure/RapidBoard.jspa?rapidView=10407. Use the `atlassian-dc` MCP tools.

- Every change has one Task (or Bug) in MTAP with component `RS-JAPC`. Changes in rade-codec or common get their own Task with component `RS-CODEC` or `RS-COMMON`; legacy JAPC_RDA_BLM work uses `RS-JAPC-RDA-BLM`.
- Before starting a change, find its issue or ask the user to confirm creating one. Move it to In Progress when work starts.
- Put the issue key in the branch name (`MTAP-1234-short-name`), the MR title and every commit message (`MTAP-1234: Subject`). GitLab then links them in Jira.
- Work that spans repos: one Epic for the goal, one Task per repo, linked "is blocked by" when one needs the other released first. Use an Epic only for a goal that can finish; close it when met.
- Releases are the GitLab tags. Do not use Fix Versions, and do not create Tasks that stand for a release. A Task aimed at a specific release has the version as a summary prefix (`[1.1.15] ...`).
- After a release is deployed, close its Tasks (transition "Done/Close", resolution Done or Fixed) with a comment naming the tag. GitLab does not close issues on merge.

## graphify

This project has a knowledge graph at graphify-out/ with god nodes, community structure, and cross-file relationships.

Rules:
- When graphify-out/graph.json exists, run `graphify query "<question>"` before your first grep, search or source-file read for a codebase question, and put this rule in every subagent prompt that explores code. Read raw files only for lines the graph or an earlier read already located. Use `graphify path "<A>" "<B>"` for relationships and `graphify explain "<concept>"` for focused concepts. When the answer is under a Markdown heading, `graphify section "<heading>"` prints that section's text, so the .md need not be opened. These return a scoped subgraph, usually much smaller than GRAPH_REPORT.md or raw grep output.
- If graphify-out/wiki/index.md exists, use it for broad navigation instead of raw source browsing.
- Read graphify-out/GRAPH_REPORT.md only for broad architecture review or when query/path/explain do not surface enough context.
- After modifying code, run `graphify update .` to keep the graph current (AST-only, no API cost).
- A committed graphify-out/graph.json is rewritten whole on every build, so a large diff to it in a pull request is expected. Do not flag it as churn or suggest skipping the graph rebuild or its hooks.
