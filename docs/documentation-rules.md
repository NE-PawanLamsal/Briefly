# AI–Developer Interaction Documentation

Every developer interaction must be documented automatically according to these rules. The script `.claude/hooks/ticket.cjs` does this after each response, so the AI must not write log entries itself.

## 1. Milestone Management
- Every interaction must belong to a Milestone ID.
- Use an explicitly provided ID; otherwise, reuse the last confirmed ID within the current project context.
- If no ID is known, ask the developer before proceeding. Never guess.
- A newly specified ID replaces the previous one.

## 2. File Management
- Store documentation in `docs/milestones/`, one Markdown file per **core** milestone (the leading number of the ID): `M<core>.md`, e.g. `M1.md`, `M2.md`.
- Sub-milestones never get their own file. Log them inside the file of their core milestone and annotate each entry with the full ID. Example: work on 1.2 goes into `M1.md` with `MID: ##1.2##`. Never create a file such as `M1.2.md`.
- Create the file if it does not exist; otherwise, append new entries.
- Never overwrite or delete existing entries.

## 3. Entry Format
Append exactly one entry per developer prompt and AI response:

`[YYYY-MM-DD HH:mm:ss ±HH:MM] MID: ##<ID>##, Prompt: ##<Prompt>##, Output: ##<Output>##`

- Use the actual interaction timestamp and local timezone.
- Preserve the developer's prompt verbatim. The entry holds the full ticket text that was sent to the AI, with the developer's own words quoted inside it. The main prompt version named there is saved in `docs/milestones/main-prompts/`.
- Preserve the AI's complete final response verbatim, without summarizing, paraphrasing, shortening, or omitting any content.
- Do not include generated source code, code snippets, or code contents. Replace each code block or inline code segment with the literal placeholder `##CODE##`.
- Preserve all surrounding text, explanations, formatting, lists, and other content exactly as originally generated.

## 4. Documentation Rules
- Document every interaction, including questions, decisions, explanations, and implementation tasks.
- Write entries in chronological order.
- Never invent timestamps, IDs, decisions, or outcomes.
- If file access or writing is unavailable, inform the developer instead of claiming the entry was saved.

## 5. Execution
After every developer prompt and AI response, the script does the following:
1. Determine the active Milestone ID.
2. Obtain the actual timestamp.
3. Create or append to the core milestone file (`docs/milestones/M<core>.md`).
4. Preserve both messages verbatim, applying only the code-masking rule.
5. Verify that the entry was successfully saved.

These rules apply automatically throughout the project without requiring repeated instructions.