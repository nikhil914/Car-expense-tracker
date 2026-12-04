# Prompt: make info.md (paste into any chat before moving it to a project)

```
TASK: write ONE file `info.md` = complete machine-readable context dump of THIS entire conversation, so a fresh AI session in a new project continues with zero loss. Reader = LLM, not human. Optimise for information per token.

FORMAT RULES
- Dense: key=value, `|` separators, abbreviations, arrows, no prose, no filler, no markdown decoration beyond `##` section heads.
- Keep exact: numbers, units, dates, prices, IDs, names, paths, commands, API/class/package names, URLs, error strings, versions, hex colours, formulas.
- Mark certainty: (v)=verified/tested, (u)=unverified/from search snippet, (est)=my estimate, (?)=unknown.
- Never include secrets (passwords, tokens, keys, private emails). Name where they live instead.
- No guessing: if something was not done or not known, say so.

SECTIONS (all required; write "none" if empty)
## U   user: identity/handles, goals, preferences, constraints, tone/format wishes, decisions they made, things they rejected.
## P   product/task: what is being built or answered, scope in/out, features, naming.
## ARCH structure: repos, folders, modules, files, key classes/functions/contracts, data model, data flow. Only what exists.
## DS  design/UX decisions (tokens, components, layouts) if any.
## CALC algorithms, formulas, business rules.
## RES research: every finding with numbers + source type; competitor notes; tables compressed to one line per row.
## ENV environment: tools, accounts, CI, build/test/release commands, what is BLOCKED and the workaround used.
## AVOID every bug, failed attempt, dead end, wrong assumption, and its fix or reason. One line each: symptom → cause → fix.
## STATE current status: done (with versions/commits/links), in progress, broken, untested, next steps in priority order, open questions for the user.

PROCESS
1. Re-read the WHOLE conversation from the first message, including tool results and agent reports, not just the end.
2. If files/repo exist, inspect them and reflect real current state, not memory.
3. Write info.md. If you can, commit it to the repo root or docs/; otherwise output it in a single code block.
4. Self-check: could a new session rebuild, release and continue without asking anything already answered? Add whatever is missing.
```
